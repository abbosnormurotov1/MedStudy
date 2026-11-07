package com.medstudy.app

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** What the 3D view should show; replaced as a whole from the UI thread and read on the GL thread. */
data class AnatomyScene(
    val yaw: Float = 0f, val pitch: Float = 0f, val zoom: Float = 1f, val panX: Float = 0f, val panY: Float = 0f,
    /** Part and pin indices (pins follow parts) drawn in the highlight colour. */
    val highlight: Map<Int, Int> = emptyMap(),
    val hidden: Set<Int> = emptySet(),
    /** When true, parts that are not highlighted are drawn see-through so inner structures show. */
    val xray: Boolean = false,
    val showPins: Boolean = true,
    val background: Int = 0xFF101820.toInt(),
)

/**
 * OpenGL ES 2.0 renderer for one [AnatomyMesh]: lit, two-sided shading per part, see-through mode,
 * surface pins drawn as round dots, and colour-ID picking so a tap reports exactly which part or pin
 * is under the finger.
 */
class AnatomyRenderer(private val mesh: AnatomyMesh, private val colors: IntArray, private val pins: List<FloatArray>) : GLSurfaceView.Renderer {
    @Volatile var scene = AnatomyScene()
    private class Pick(val x: Int, val y: Int, val done: (Int?) -> Unit)
    @Volatile private var pick: Pick? = null
    private val main = Handler(Looper.getMainLooper())

    private var width = 1; private var height = 1
    /** Camera distance at which the whole model (unit radius) fits the narrower side of the view. */
    private var fitDistance = 3.2f
    private var program = 0; private var pinProgram = 0
    private class GpuChunk(val vbo: Int, val ibo: Int, val count: Int)
    private lateinit var gpuParts: List<List<GpuChunk>>
    private var pinVbo = 0
    private val proj = FloatArray(16); private val view = FloatArray(16); private val model = FloatArray(16)
    private val mv = FloatArray(16); private val mvp = FloatArray(16); private val normal = FloatArray(9)

    /** Requests a pick at view pixel ([x], [y]); [done] runs on the main thread with the index or null. */
    fun requestPick(x: Int, y: Int, done: (Int?) -> Unit) { pick = Pick(x, y, done) }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = link(VERTEX, FRAGMENT); pinProgram = link(PIN_VERTEX, PIN_FRAGMENT)
        gpuParts = mesh.parts.map { part -> part.chunks.map { c ->
            val ids = IntArray(2); GLES20.glGenBuffers(2, ids, 0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, c.vertices.size * 4, floats(c.vertices), GLES20.GL_STATIC_DRAW)
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ids[1])
            val ib = ByteBuffer.allocateDirect(c.indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().put(c.indices).also { it.position(0) }
            GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, c.indices.size * 2, ib, GLES20.GL_STATIC_DRAW)
            GpuChunk(ids[0], ids[1], c.indices.size)
        } }
        if (pins.isNotEmpty()) {
            val ids = IntArray(1); GLES20.glGenBuffers(1, ids, 0); pinVbo = ids[0]
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, pinVbo)
            val data = FloatArray(pins.size * 3).also { a -> pins.forEachIndexed { i, p -> p.copyInto(a, i * 3, 0, 3) } }
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, floats(data), GLES20.GL_STATIC_DRAW)
        }
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_DITHER)
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = maxOf(w, 1); height = maxOf(h, 1)
        GLES20.glViewport(0, 0, width, height)
        Matrix.perspectiveM(proj, 0, FOV_Y, width.toFloat() / height, 0.05f, 50f)
        val halfY = Math.toRadians(FOV_Y / 2.0)
        val halfX = kotlin.math.atan(kotlin.math.tan(halfY) * width / height)
        // Fit the front view of the bounding box (model scaled to unit radius), with a small margin.
        val e = mesh.halfExtent.map { it / mesh.radius }
        fitDistance = (maxOf(e[0] / kotlin.math.tan(halfX), e[1] / kotlin.math.tan(halfY)) * 1.12 + e[2]).toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val s = scene
        setupMatrices(s)
        pick?.let { p -> pick = null; val hit = drawPick(s, p.x, p.y); main.post { p.done(hit) } }
        val bg = s.background
        GLES20.glClearColor(r(bg), g(bg), b(bg), 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)
        uniforms(program, lit = true)
        val ghost = s.xray && s.highlight.keys.any { it < gpuParts.size }
        // Solid parts first; see-through parts afterwards without writing depth, so they never hide each other.
        for (i in gpuParts.indices) if (i !in s.hidden && (!ghost || i in s.highlight)) drawPart(i, colourOf(s, i), 1f)
        if (ghost) {
            GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            for (i in gpuParts.indices) if (i !in s.hidden && i !in s.highlight) drawPart(i, colors[i], 0.16f)
            GLES20.glDepthMask(true); GLES20.glDisable(GLES20.GL_BLEND)
        }
        if (s.showPins && pins.isNotEmpty()) drawPins(s, picking = false)
    }

    private fun colourOf(s: AnatomyScene, i: Int) = s.highlight[i] ?: colors[i]

    private fun setupMatrices(s: AnatomyScene) {
        Matrix.setIdentityM(model, 0)
        val k = 1f / mesh.radius
        Matrix.scaleM(model, 0, k, k, k)
        Matrix.translateM(model, 0, -mesh.center[0], -mesh.center[1], -mesh.center[2])
        Matrix.setIdentityM(view, 0)
        Matrix.translateM(view, 0, s.panX, s.panY, -fitDistance / s.zoom)
        Matrix.rotateM(view, 0, s.pitch, 1f, 0f, 0f)
        Matrix.rotateM(view, 0, s.yaw, 0f, 1f, 0f)
        Matrix.multiplyMM(mv, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, proj, 0, mv, 0)
        // Rotation part of the view (the model scale is uniform), used to turn normals into eye space.
        for (c in 0 until 3) for (r in 0 until 3) normal[c * 3 + r] = view[c * 4 + r]
    }

    private fun uniforms(p: Int, lit: Boolean) {
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(p, "uMvp"), 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(p, "uMv"), 1, false, mv, 0)
        GLES20.glUniformMatrix3fv(GLES20.glGetUniformLocation(p, "uNormal"), 1, false, normal, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(p, "uLit"), if (lit) 1f else 0f)
    }

    private fun drawPart(i: Int, color: Int, alpha: Float) {
        GLES20.glUniform4f(GLES20.glGetUniformLocation(program, "uColor"), r(color), g(color), b(color), alpha)
        val pos = GLES20.glGetAttribLocation(program, "aPos"); val nor = GLES20.glGetAttribLocation(program, "aNormal")
        for (c in gpuParts[i]) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, c.vbo)
            GLES20.glEnableVertexAttribArray(pos); GLES20.glVertexAttribPointer(pos, 3, GLES20.GL_FLOAT, false, 24, 0)
            GLES20.glEnableVertexAttribArray(nor); GLES20.glVertexAttribPointer(nor, 3, GLES20.GL_FLOAT, false, 24, 12)
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, c.ibo)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, c.count, GLES20.GL_UNSIGNED_SHORT, 0)
        }
    }

    private fun drawPins(s: AnatomyScene, picking: Boolean) {
        GLES20.glUseProgram(pinProgram)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(pinProgram, "uMvp"), 1, false, mvp, 0)
        val density = height / 800f
        GLES20.glUniform1f(GLES20.glGetUniformLocation(pinProgram, "uSize"), (if (picking) 46f else 26f) * density.coerceAtLeast(0.75f))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(pinProgram, "uRing"), if (picking) 0f else 1f)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, pinVbo)
        val pos = GLES20.glGetAttribLocation(pinProgram, "aPos")
        GLES20.glEnableVertexAttribArray(pos); GLES20.glVertexAttribPointer(pos, 3, GLES20.GL_FLOAT, false, 12, 0)
        val colorLoc = GLES20.glGetUniformLocation(pinProgram, "uColor")
        for (j in pins.indices) {
            val index = gpuParts.size + j
            val c = if (picking) idColour(index) else s.highlight[index] ?: PIN_COLOUR
            GLES20.glUniform4f(colorLoc, r(c), g(c), b(c), 1f)
            GLES20.glDrawArrays(GLES20.GL_POINTS, j, 1)
        }
    }

    /** Draws every visible part and pin in a unique flat colour and reads the colours around the tap. */
    private fun drawPick(s: AnatomyScene, x: Int, y: Int): Int? {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)
        uniforms(program, lit = false)
        val ghost = s.xray && s.highlight.keys.any { it < gpuParts.size }
        for (i in gpuParts.indices) if (i !in s.hidden && (!ghost || i in s.highlight)) drawPart(i, idColour(i), 1f)
        if (ghost) for (i in gpuParts.indices) if (i !in s.hidden && i !in s.highlight) drawPart(i, idColour(i), 1f)
        if (s.showPins && pins.isNotEmpty()) drawPins(s, picking = true)
        val radius = 12
        val left = (x - radius).coerceIn(0, width - 1); val bottom = (height - 1 - y - radius).coerceIn(0, height - 1)
        val w = minOf(radius * 2 + 1, width - left); val h = minOf(radius * 2 + 1, height - bottom)
        val buffer = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
        GLES20.glReadPixels(left, bottom, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
        // The hit nearest to the finger wins, so thin vessels and small pins are easy to tap.
        var best: Int? = null; var bestDistance = Int.MAX_VALUE
        val cx = x - left; val cy = (height - 1 - y) - bottom
        for (py in 0 until h) for (px in 0 until w) {
            val o = (py * w + px) * 4
            val id = (buffer.get(o).toInt() and 0xFF) or ((buffer.get(o + 1).toInt() and 0xFF) shl 8)
            if (id == 0) continue
            val d = (px - cx) * (px - cx) + (py - cy) * (py - cy)
            if (d < bestDistance) { bestDistance = d; best = id - 1 }
        }
        return best?.takeIf { it < gpuParts.size + pins.size }
    }

    private fun idColour(index: Int): Int { val id = index + 1; return (0xFF shl 24) or ((id and 0xFF) shl 16) or (((id shr 8) and 0xFF) shl 8) }

    companion object {
        const val PIN_COLOUR = 0xFFFFD54F.toInt()
        private const val FOV_Y = 35f
        private fun r(c: Int) = ((c shr 16) and 0xFF) / 255f
        private fun g(c: Int) = ((c shr 8) and 0xFF) / 255f
        private fun b(c: Int) = (c and 0xFF) / 255f
        private fun floats(a: FloatArray) = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(a).also { it.position(0) }
        private fun compile(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source); GLES20.glCompileShader(shader)
            val ok = IntArray(1); GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { GLES20.glGetShaderInfoLog(shader) }
            return shader
        }
        private fun link(vs: String, fs: String): Int {
            val p = GLES20.glCreateProgram()
            GLES20.glAttachShader(p, compile(GLES20.GL_VERTEX_SHADER, vs)); GLES20.glAttachShader(p, compile(GLES20.GL_FRAGMENT_SHADER, fs))
            GLES20.glLinkProgram(p)
            val ok = IntArray(1); GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
            check(ok[0] != 0) { GLES20.glGetProgramInfoLog(p) }
            return p
        }
        private const val VERTEX = """
            uniform mat4 uMvp; uniform mat4 uMv; uniform mat3 uNormal;
            attribute vec3 aPos; attribute vec3 aNormal;
            varying vec3 vN; varying vec3 vV;
            void main() { gl_Position = uMvp * vec4(aPos, 1.0); vN = uNormal * aNormal; vV = (uMv * vec4(aPos, 1.0)).xyz; }"""
        private const val FRAGMENT = """
            precision mediump float;
            uniform vec4 uColor; uniform float uLit;
            varying vec3 vN; varying vec3 vV;
            void main() {
                if (uLit < 0.5) { gl_FragColor = uColor; return; }
                vec3 n = normalize(vN); vec3 v = normalize(-vV);
                if (dot(n, v) < 0.0) n = -n;
                vec3 l1 = normalize(vec3(0.45, 0.65, 1.0)); vec3 l2 = normalize(vec3(-0.7, -0.25, 0.55));
                float d = 0.62 * max(dot(n, l1), 0.0) + 0.22 * max(dot(n, l2), 0.0) + 0.28;
                float s = pow(max(dot(n, normalize(l1 + v)), 0.0), 28.0) * 0.22;
                gl_FragColor = vec4(uColor.rgb * d + vec3(s), uColor.a);
            }"""
        private const val PIN_VERTEX = """
            uniform mat4 uMvp; uniform float uSize; attribute vec3 aPos;
            void main() { gl_Position = uMvp * vec4(aPos, 1.0); gl_Position.z -= 0.002 * gl_Position.w; gl_PointSize = uSize; }"""
        private const val PIN_FRAGMENT = """
            precision mediump float;
            uniform vec4 uColor; uniform float uRing;
            void main() {
                vec2 c = gl_PointCoord - vec2(0.5); float r = dot(c, c);
                if (r > 0.25) discard;
                if (uRing > 0.5 && r > 0.15) { gl_FragColor = vec4(0.08, 0.1, 0.12, 1.0); return; }
                gl_FragColor = uColor;
            }"""
    }
}
