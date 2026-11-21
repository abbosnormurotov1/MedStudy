package com.medstudy.app

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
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

/** Shading of one material: light wrap (soft tissue glow), specular strength, shininess, rim light, red scattering. */
internal class MaterialLook(val wrap: Float, val specular: Float, val shininess: Float, val rim: Float, val scatter: Float)

internal fun lookOf(m: AnatomyMaterial): MaterialLook = when (m) {
    AnatomyMaterial.BONE -> MaterialLook(0.15f, 0.16f, 22f, 0.10f, 0.00f)
    AnatomyMaterial.CARTILAGE -> MaterialLook(0.30f, 0.40f, 44f, 0.18f, 0.10f)
    AnatomyMaterial.TOOTH -> MaterialLook(0.10f, 0.55f, 70f, 0.15f, 0.00f)
    AnatomyMaterial.LIGAMENT, AnatomyMaterial.TENDON -> MaterialLook(0.25f, 0.45f, 50f, 0.16f, 0.04f)
    AnatomyMaterial.MUSCLE -> MaterialLook(0.35f, 0.24f, 20f, 0.20f, 0.30f)
    AnatomyMaterial.ARTERY, AnatomyMaterial.VEIN -> MaterialLook(0.30f, 0.55f, 64f, 0.24f, 0.18f)
    AnatomyMaterial.NERVE -> MaterialLook(0.30f, 0.35f, 36f, 0.18f, 0.08f)
    AnatomyMaterial.BRAIN -> MaterialLook(0.40f, 0.22f, 24f, 0.18f, 0.22f)
    AnatomyMaterial.ORGAN -> MaterialLook(0.35f, 0.45f, 48f, 0.22f, 0.25f)
    AnatomyMaterial.GLAND, AnatomyMaterial.LYMPH -> MaterialLook(0.35f, 0.38f, 36f, 0.20f, 0.22f)
    AnatomyMaterial.MUCOSA -> MaterialLook(0.40f, 0.60f, 64f, 0.26f, 0.28f)
    AnatomyMaterial.FAT -> MaterialLook(0.45f, 0.30f, 22f, 0.18f, 0.30f)
    AnatomyMaterial.SKIN -> MaterialLook(0.45f, 0.20f, 16f, 0.18f, 0.35f)
    AnatomyMaterial.EYE -> MaterialLook(0.20f, 0.85f, 96f, 0.28f, 0.05f)
}

/**
 * Asks for 4× multisampling with a 24-bit depth buffer, then steps down (16-bit depth, no MSAA) so every
 * device still gets a working surface.
 */
class AnatomyConfigChooser : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val attempts = listOf(intArrayOf(24, 4), intArrayOf(16, 4), intArrayOf(24, 0), intArrayOf(16, 0))
        for ((depth, samples) in attempts) {
            val spec = intArrayOf(EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, depth, EGL10.EGL_RENDERABLE_TYPE, 4 /* EGL_OPENGL_ES2_BIT */,
                EGL10.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL10.EGL_SAMPLES, samples, EGL10.EGL_NONE)
            val count = IntArray(1)
            if (!egl.eglChooseConfig(display, spec, null, 0, count) || count[0] <= 0) continue
            val configs = arrayOfNulls<EGLConfig>(count[0])
            if (egl.eglChooseConfig(display, spec, configs, count[0], count)) configs.firstOrNull()?.let { return it }
        }
        throw IllegalStateException("No OpenGL ES 2 configuration")
    }
}

/**
 * OpenGL ES 2.0 renderer for one [AnatomyMesh]: studio lighting with per-material shading (soft tissue light wrap
 * and red scattering, wet speculars, rim light), baked ambient occlusion, a soft vignette background, see-through
 * mode, surface pins, and colour-ID picking in an off-screen buffer so a tap reports exactly which part or pin
 * is under the finger even with multisampling on.
 */
class AnatomyRenderer(private val mesh: AnatomyMesh, private val colors: IntArray, private val pins: List<FloatArray>,
    materials: List<AnatomyMaterial> = emptyList()) : GLSurfaceView.Renderer {
    @Volatile var scene = AnatomyScene()
    private class Pick(val x: Int, val y: Int, val done: (Int?) -> Unit)
    @Volatile private var pick: Pick? = null
    private val main = Handler(Looper.getMainLooper())
    private val looks = List(mesh.parts.size) { lookOf(materials.getOrElse(it) { AnatomyMaterial.ORGAN }) }

    private var width = 1; private var height = 1
    /** Camera distance at which the whole model (unit radius) fits the narrower side of the view. */
    private var fitDistance = 3.2f
    private var program = 0; private var pinProgram = 0; private var backProgram = 0
    private class GpuChunk(val vbo: Int, val ibo: Int, val count: Int)
    private lateinit var gpuParts: List<List<GpuChunk>>
    private var pinVbo = 0; private var quadVbo = 0
    private var pickFbo = 0; private var pickTex = 0; private var pickDepth = 0
    private val proj = FloatArray(16); private val view = FloatArray(16); private val model = FloatArray(16)
    private val mv = FloatArray(16); private val mvp = FloatArray(16); private val normal = FloatArray(9)
    // Cached shader locations.
    private var uMvp = 0; private var uMv = 0; private var uNormal = 0; private var uLit = 0; private var uColor = 0
    private var uMat = 0; private var uScatter = 0; private var aPos = 0; private var aNormal = 0; private var aAo = 0

    /** Requests a pick at view pixel ([x], [y]); [done] runs on the main thread with the index or null. */
    fun requestPick(x: Int, y: Int, done: (Int?) -> Unit) { pick = Pick(x, y, done) }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = link(VERTEX, FRAGMENT); pinProgram = link(PIN_VERTEX, PIN_FRAGMENT); backProgram = link(BACK_VERTEX, BACK_FRAGMENT)
        uMvp = GLES20.glGetUniformLocation(program, "uMvp"); uMv = GLES20.glGetUniformLocation(program, "uMv")
        uNormal = GLES20.glGetUniformLocation(program, "uNormal"); uLit = GLES20.glGetUniformLocation(program, "uLit")
        uColor = GLES20.glGetUniformLocation(program, "uColor"); uMat = GLES20.glGetUniformLocation(program, "uMat")
        uScatter = GLES20.glGetUniformLocation(program, "uScatter")
        aPos = GLES20.glGetAttribLocation(program, "aPos"); aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        aAo = GLES20.glGetAttribLocation(program, "aAo")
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
        val q = IntArray(1); GLES20.glGenBuffers(1, q, 0); quadVbo = q[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quadVbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, 6 * 4, floats(floatArrayOf(-1f, -1f, 3f, -1f, -1f, 3f)), GLES20.GL_STATIC_DRAW)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_DITHER)
        pickFbo = 0
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = maxOf(w, 1); height = maxOf(h, 1)
        GLES20.glViewport(0, 0, width, height)
        Matrix.perspectiveM(proj, 0, FOV_Y, width.toFloat() / height, 0.02f, 50f)
        val halfY = Math.toRadians(FOV_Y / 2.0)
        val halfX = kotlin.math.atan(kotlin.math.tan(halfY) * width / height)
        // Fit the front view of the bounding box (model scaled to unit radius), with a small margin.
        val e = mesh.halfExtent.map { it / mesh.radius }
        fitDistance = (maxOf(e[0] / kotlin.math.tan(halfX), e[1] / kotlin.math.tan(halfY)) * 1.12 + e[2]).toFloat()
        createPickBuffer()
    }

    /** A plain (not multisampled) colour + depth target for ID picking, sized like the view. */
    private fun createPickBuffer() {
        if (pickFbo != 0) {
            GLES20.glDeleteFramebuffers(1, intArrayOf(pickFbo), 0); GLES20.glDeleteTextures(1, intArrayOf(pickTex), 0)
            GLES20.glDeleteRenderbuffers(1, intArrayOf(pickDepth), 0)
        }
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0); pickTex = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pickTex)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glGenRenderbuffers(1, ids, 0); pickDepth = ids[0]
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, pickDepth)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, width, height)
        GLES20.glGenFramebuffers(1, ids, 0); pickFbo = ids[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, pickFbo)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, pickTex, 0)
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, pickDepth)
        // If the off-screen target is unsupported, picking falls back to the screen.
        if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) != GLES20.GL_FRAMEBUFFER_COMPLETE) pickFbo = 0
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        val s = scene
        setupMatrices(s)
        pick?.let { p -> pick = null; val hit = drawPick(s, p.x, p.y); main.post { p.done(hit) } }
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        drawBackground(s.background)
        GLES20.glUseProgram(program)
        matrices()
        GLES20.glUniform1f(uLit, 1f)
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

    /** A soft radial gradient: lighter behind the model, darker towards the corners. */
    private fun drawBackground(bg: Int) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDepthMask(false)
        GLES20.glUseProgram(backProgram)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(backProgram, "uColor"), r(bg), g(bg), b(bg))
        GLES20.glUniform2f(GLES20.glGetUniformLocation(backProgram, "uAspect"), width.toFloat() / height, 1f)
        val pos = GLES20.glGetAttribLocation(backProgram, "aPos")
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quadVbo)
        GLES20.glEnableVertexAttribArray(pos); GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 8, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
        GLES20.glDisableVertexAttribArray(pos)
        GLES20.glDepthMask(true); GLES20.glEnable(GLES20.GL_DEPTH_TEST)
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

    private fun matrices() {
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(uMv, 1, false, mv, 0)
        GLES20.glUniformMatrix3fv(uNormal, 1, false, normal, 0)
    }

    private fun drawPart(i: Int, color: Int, alpha: Float) {
        GLES20.glUniform4f(uColor, r(color), g(color), b(color), alpha)
        val look = looks[i]
        GLES20.glUniform4f(uMat, look.wrap, look.specular, look.shininess, look.rim)
        GLES20.glUniform1f(uScatter, look.scatter)
        for (c in gpuParts[i]) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, c.vbo)
            GLES20.glEnableVertexAttribArray(aPos); GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 0)
            GLES20.glEnableVertexAttribArray(aNormal); GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, 12)
            if (aAo >= 0) { GLES20.glEnableVertexAttribArray(aAo); GLES20.glVertexAttribPointer(aAo, 1, GLES20.GL_FLOAT, false, STRIDE_BYTES, 24) }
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
        if (pickFbo != 0) GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, pickFbo)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)
        matrices()
        GLES20.glUniform1f(uLit, 0f)
        val ghost = s.xray && s.highlight.keys.any { it < gpuParts.size }
        for (i in gpuParts.indices) if (i !in s.hidden && (!ghost || i in s.highlight)) drawPart(i, idColour(i), 1f)
        if (ghost) for (i in gpuParts.indices) if (i !in s.hidden && i !in s.highlight) drawPart(i, idColour(i), 1f)
        if (s.showPins && pins.isNotEmpty()) drawPins(s, picking = true)
        val radius = 12
        val left = (x - radius).coerceIn(0, width - 1); val bottom = (height - 1 - y - radius).coerceIn(0, height - 1)
        val w = minOf(radius * 2 + 1, width - left); val h = minOf(radius * 2 + 1, height - bottom)
        val buffer = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
        GLES20.glReadPixels(left, bottom, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
        if (pickFbo != 0) GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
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
        private const val STRIDE_BYTES = MESH_STRIDE * 4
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
            attribute vec3 aPos; attribute vec3 aNormal; attribute float aAo;
            varying vec3 vN; varying vec3 vV; varying float vAo;
            void main() { gl_Position = uMvp * vec4(aPos, 1.0); vN = uNormal * aNormal; vV = (uMv * vec4(aPos, 1.0)).xyz; vAo = aAo; }"""
        /**
         * Colours are sRGB; lighting runs in (approximately) linear space and is tone-mapped back:
         * hemisphere ambient, a warm key light with wrap and red scattering for soft tissue, a cool fill,
         * Blinn specular, and a Fresnel rim plus back light. Baked occlusion darkens crevices and contacts.
         */
        private const val FRAGMENT = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform vec4 uColor; uniform float uLit; uniform vec4 uMat; uniform float uScatter;
            varying vec3 vN; varying vec3 vV; varying float vAo;
            void main() {
                if (uLit < 0.5) { gl_FragColor = uColor; return; }
                vec3 n = normalize(vN); vec3 v = normalize(-vV);
                if (dot(n, v) < 0.0) n = -n;
                vec3 base = uColor.rgb * uColor.rgb;
                float ao = clamp(vAo, 0.0, 1.0);
                float aoAmb = mix(0.18, 1.0, ao * ao); float aoDir = mix(0.45, 1.0, ao);
                vec3 amb = mix(vec3(0.10, 0.09, 0.09), vec3(0.30, 0.32, 0.36), n.y * 0.5 + 0.5);
                vec3 l1 = normalize(vec3(0.45, 0.70, 0.85)); vec3 l2 = normalize(vec3(-0.80, 0.05, 0.45)); vec3 l3 = normalize(vec3(-0.2, 0.4, -1.0));
                float w = uMat.x;
                float lam1 = max(dot(n, l1), 0.0);
                float d1 = max((dot(n, l1) + w) / (1.0 + w), 0.0);
                float d2 = max((dot(n, l2) + w) / (1.0 + w), 0.0);
                vec3 diffuse = vec3(1.0, 0.96, 0.90) * d1 * 1.15 + vec3(0.55, 0.62, 0.76) * d2 * 0.32;
                vec3 col = base * (amb * aoAmb + diffuse * aoDir);
                col += base * vec3(0.9, 0.18, 0.10) * (d1 - lam1) * uScatter;
                float sh = uMat.z;
                float spec = pow(max(dot(n, normalize(l1 + v)), 0.0), sh) * uMat.y * (sh + 8.0) / 48.0;
                float spec2 = pow(max(dot(n, normalize(l2 + v)), 0.0), sh) * uMat.y * (sh + 8.0) / 160.0;
                float fres = pow(1.0 - max(dot(n, v), 0.0), 4.0);
                float back = max(dot(n, l3), 0.0) * fres;
                col += vec3(spec + spec2) * aoDir + vec3(0.80, 0.88, 1.0) * (fres * uMat.w + back * 0.45) * aoAmb;
                col = col * 1.6 / (col + vec3(0.85));
                gl_FragColor = vec4(sqrt(col), uColor.a);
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
        private const val BACK_VERTEX = """
            attribute vec2 aPos; varying vec2 vUv;
            void main() { vUv = aPos; gl_Position = vec4(aPos, 0.999, 1.0); }"""
        private const val BACK_FRAGMENT = """
            precision mediump float;
            uniform vec3 uColor; uniform vec2 uAspect; varying vec2 vUv;
            void main() {
                vec2 p = vUv * uAspect; p.y -= 0.15;
                float d = clamp(length(p) / 1.5, 0.0, 1.0);
                vec3 c = mix(uColor * 1.10 + vec3(0.03), uColor * 0.78, d * d);
                gl_FragColor = vec4(min(c, vec3(1.0)), 1.0);
            }"""
    }
}
