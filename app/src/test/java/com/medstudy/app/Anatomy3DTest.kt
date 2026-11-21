package com.medstudy.app

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.DeflaterOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w411dp-h891dp-mdpi")
class Anatomy3DTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val hosted = java.io.File("../hosting/atlas3d/catalog.json").readText()

    /** A model with two triangle parts and a left/right pin pair sharing one Latin name. */
    private fun catalog(sha: String = "0".repeat(64), bytes: Long = 100) = """{"schema":1,"models":[{"id":"demo","subject":"Anatomiya","topic":"Umumiy tushunchalar",
        "title":{"uz":"Demo","ru":"Демо","en":"Demo"},"file":"atlas3d/demo.msm","bytes":$bytes,"sha256":"$sha","credit":"BodyParts3D, CC BY 4.0",
        "parts":[{"id":"a","latin":"Femur","name":{"uz":"Son suyagi","ru":"Бедренная кость","en":"Femur"},"color":"#E9DFC9"},
                 {"id":"b","latin":"Tibia","name":{"uz":"Katta boldir suyagi","ru":"Большеберцовая кость","en":"Tibia"}}],
        "pins":[{"id":"t_l","latin":"Processus transversus","name":{"uz":"Ko‘ndalang o‘siq","ru":"Поперечный отросток","en":"Transverse process"},"x":1,"y":0,"z":0},
                {"id":"t_r","latin":"Processus transversus","name":{"uz":"Ko‘ndalang o‘siq","ru":"Поперечный отросток","en":"Transverse process"},"x":-1,"y":0,"z":0}]}]}"""

    private fun meshBytes(parts: Int = 2): ByteArray {
        val body = ByteBuffer.allocate(4 + parts * (4 + 4 + 4 + 24 + 9 * 2 + 9 + 1 + 6)).order(ByteOrder.LITTLE_ENDIAN)
        body.putInt(parts)
        repeat(parts) { p ->
            body.putInt(1); body.putInt(3); body.putInt(1)
            floatArrayOf(p.toFloat(), 0f, 0f, 1f / 65535, 1f / 65535, 1f / 65535).forEach { body.putFloat(it) }
            shortArrayOf(0, 0, 0, -1, 0, 0, 0, -1, 0).forEach { body.putShort(it) }
            byteArrayOf(0, 0, 127, 0, 0, 127, 0, 0, 127).forEach { body.put(it) }
            body.put(0)  // nine normal bytes are padded to an even length
            shortArrayOf(0, 1, 2).forEach { body.putShort(it) }
        }
        val out = ByteArrayOutputStream().apply { write("MSZ1".toByteArray()) }
        DeflaterOutputStream(out).use { it.write(body.array(), 0, body.position()) }
        return out.toByteArray()
    }

    @Test fun hostedCatalogIsTrilingualAndAttachedToExistingTopics() {
        val models = parseAnatomyCatalog(hosted)
        assertEquals(listOf("spine-column", "vertebra-cervical", "vertebra-thoracic", "vertebra-lumbar", "heart-coronary", "skeleton", "digestive-system",
            "abdominal-wall-hernias", "peritoneum-bursae"), models.map { it.id })
        // "" places a model at the top of its subject (the digestive system under Operative surgery).
        val topics = spineSections.map { it.uz } + ischemicHeartTitle.uz + ""
        models.forEach { m ->
            assertTrue(m.subjectUz in subjects.map { it.uz })
            assertTrue("${m.id}: ${m.topicUz}", m.topicUz in topics)
            assertTrue(m.credit.contains("BodyParts3D") && (m.credit.contains("CC BY 4.0") || m.credit.contains("CC BY-SA 4.0")))
            assertTrue(m.bytes in 1..12_000_000)
        }
        // Z-Anatomy models: hernias and abscesses are pathology parts, canals and bursae are schematic.
        val wall = models.single { it.id == "abdominal-wall-hernias" }
        assertTrue(wall.credit.contains("Z-Anatomy"))
        assertEquals(setOf("hernia_obl", "hernia_dir", "hernia_fem", "hernia_umb", "hernia_epig", "corona_mortis"), wall.pathologyIds)
        assertTrue(wall.parts.single { it.id == "canalis_ing" }.let { it.schematic && !it.pathology })
        assertTrue(wall.parts.single { it.id == "lig_ing" }.let { !it.schematic && it.latin.startsWith("Ligamentum inguinale") })
        val bursae = models.single { it.id == "peritoneum-bursae" }
        assertTrue(bursae.parts.any { it.latin == "Bursa omentalis (cum vestibulo)" && it.schematic })
        assertTrue(bursae.parts.any { it.latin == "Omentum majus" && !it.schematic })
        assertEquals(3, bursae.pathologyIds.size)
        val lumbar = models.single { it.id == "vertebra-lumbar" }
        assertEquals("Bel umurtqasi", lumbar.topicUz)
        assertEquals(7, lumbar.pins.distinctBy { it.latin }.size)
        val heart = models.single { it.id == "heart-coronary" }
        assertTrue(heart.parts.any { it.latin == "Ramus interventricularis anterior" && it.name.uz == "Oldingi qorinchalararo tarmoq" })
        assertTrue(heart.parts.any { it.latin == "Ramus circumflexus" })
        val gut = models.single { it.id == "digestive-system" }
        assertEquals("Operativ jarrohlik va topografik anatomiya", gut.subjectUz)
        assertEquals(36, gut.parts.size)
        assertEquals(8, gut.parts.count { it.id.startsWith("seg") })                  // Couinaud segments I–VIII
        assertTrue(gut.parts.any { it.latin == "Vena portae hepatis" && it.name.uz.startsWith("Darvoza venasi") })
    }

    @Test fun layersAndGroupsAreParsedAndChecked() {
        val layered = catalog().replace("\"credit\":", "\"group\":\"body\",\"layers\":[{\"id\":\"bones\",\"name\":{\"uz\":\"Skelet\",\"ru\":\"Скелет\",\"en\":\"Skeleton\"}}],\"credit\":")
            .replace("\"color\":\"#E9DFC9\"}", "\"color\":\"#E9DFC9\",\"layer\":\"bones\"}")
        val m = parseAnatomyCatalog(layered).single()
        assertEquals("body", m.group)
        assertEquals(listOf("bones"), m.layers.map { it.id })
        assertEquals(setOf("a"), m.layerIds("bones"))
        assertEquals("", m.parts.single { it.id == "b" }.layer)
        // A part pointing at a layer the model does not declare is refused.
        assertThrows(Exception::class.java) { parseAnatomyCatalog(layered.replace("\"layer\":\"bones\"", "\"layer\":\"nerves\"")) }
        // Old catalogs without the new fields still parse.
        assertEquals("", parseAnatomyCatalog(catalog()).single().group)
    }

    @Test fun invalidCatalogsAreRejected() {
        assertEquals(1, parseAnatomyCatalog(catalog()).size)
        listOf(
            catalog().replace("\"atlas3d/demo.msm\"", "\"lessons/../demo.msm\""),
            catalog().replace("\"ru\":\"Демо\"", "\"ru\":\" \""),
            catalog(sha = "xyz"),
            catalog(bytes = 50_000_000),
            catalog().replace("\"id\":\"b\"", "\"id\":\"a\""),
            catalog().replace("#E9DFC9", "red"),
        ).forEach { bad -> try { parseAnatomyCatalog(bad); fail("Accepted: $bad") } catch (_: Exception) { } }
    }

    @Test fun meshFileDecodesPartsAndRejectsDamage() {
        val mesh = parseAnatomyMesh(meshBytes(), 2)
        assertEquals(2, mesh.parts.size)
        val v = mesh.parts[1].chunks.single().vertices
        assertEquals(1f, v[0], 1e-4f); assertEquals(1f, v[3 * 0 + 5], 1e-2f)   // origin x and the normal's z
        assertEquals(2f, v[MESH_STRIDE], 1e-3f)                                   // 1 + 65535 * (1 / 65535)
        assertEquals(1f, v[6], 0f)                                                // MSZ1 has no occlusion: fully open
        assertTrue(mesh.radius > 0f)
        assertThrows(Exception::class.java) { parseAnatomyMesh(meshBytes(), 3) }
        assertThrows(Exception::class.java) { parseAnatomyMesh(byteArrayOf(1, 2, 3, 4, 5), 2) }
    }

    /** MSZ2: planar delta-coded positions, planar normals, occlusion bytes, delta-coded indices. */
    private fun msz2Bytes(): ByteArray {
        val body = ByteBuffer.allocate(256).order(ByteOrder.LITTLE_ENDIAN)
        body.putInt(1); body.putInt(1); body.putInt(4); body.putInt(2)
        floatArrayOf(10f, 0f, 0f, 1f, 1f, 1f).forEach { body.putFloat(it) }
        // x = 0, 5, 3, 65535 (the last delta wraps), y = 0, 0, 1, 1, z = 7 each
        shortArrayOf(0, 5, -2, -4).forEach { body.putShort(it) }
        shortArrayOf(0, 0, 1, 0).forEach { body.putShort(it) }
        shortArrayOf(7, 0, 0, 0).forEach { body.putShort(it) }
        byteArrayOf(0, 0, 0, 0, 127, 127, 127, 127, 0, 0, 0, 0).forEach { body.put(it) }   // nx, ny, nz planes
        byteArrayOf(-1, 0, -128, 64).forEach { body.put(it) }                                  // occlusion 255, 0, 128, 64
        shortArrayOf(0, 1, 1, 1, -1, -1).forEach { body.putShort(it) }                         // triangles 0 1 2, 3 2 1
        val out = ByteArrayOutputStream().apply { write("MSZ2".toByteArray()) }
        DeflaterOutputStream(out).use { it.write(body.array(), 0, body.position()) }
        return out.toByteArray()
    }

    @Test fun msz2DecodesDeltasNormalsAndOcclusion() {
        val chunk = parseAnatomyMesh(msz2Bytes(), 1).parts.single().chunks.single()
        val v = chunk.vertices
        assertEquals(4 * MESH_STRIDE, v.size)
        assertEquals(listOf(10f, 15f, 13f, 10f + 65535f), (0 until 4).map { v[it * MESH_STRIDE] })
        assertEquals(listOf(0f, 0f, 1f, 1f), (0 until 4).map { v[it * MESH_STRIDE + 1] })
        assertEquals(7f, v[3 * MESH_STRIDE + 2], 0f)
        assertEquals(1f, v[MESH_STRIDE + 4], 1e-6f)                        // normal y
        assertEquals(listOf(1f, 0f, 128 / 255f, 64 / 255f), (0 until 4).map { v[it * MESH_STRIDE + 6] })
        assertEquals(listOf<Short>(0, 1, 2, 3, 2, 1), chunk.indices.toList())
        assertThrows(Exception::class.java) { parseAnatomyMesh(msz2Bytes(), 2) }
    }

    /** catalog2 (read by 1.18+) keeps every MSZ1 model and adds the Z-Anatomy whole-system models. */
    @Test fun catalog2ListsAllBodySystems() {
        val models = parseAnatomyCatalog(java.io.File("../hosting/atlas3d/catalog2.json").readText())
        val old = parseAnatomyCatalog(hosted).map { it.id }
        assertTrue(models.map { it.id }.containsAll(old))
        val systems = listOf("skeleton", "joints-ligaments", "muscles-head-neck", "muscles-trunk", "muscles-upper-limb", "muscles-lower-limb", "heart-anatomy",
            "arteries", "veins", "lymphoid-system", "brain-spinal-cord", "peripheral-nerves", "eye-ear", "respiratory-system", "digestive-anatomy",
            "urogenital-male", "endocrine-glands")
        assertTrue(models.map { it.id }.containsAll(systems))
        systems.forEach { id ->
            val m = models.single { it.id == id }
            assertEquals("Anatomiya", m.subjectUz)
            assertTrue(id, m.file.startsWith("atlas3d/sys/") && m.credit.contains("Z-Anatomy") && m.credit.contains("CC BY-SA 4.0"))
            assertTrue(id, m.bytes in 1..40_000_000)
            assertTrue(id, m.parts.size >= 8)
            // Context parts (the pale skeleton) never come up in "Find it".
            repeat(5) { seed -> assertTrue(findRound(m, seed.toLong()).none { it in m.contextIds }) }
        }
        // The skeleton keeps its id, so its best score carries over; now from Z-Anatomy with every bone named.
        val skeleton = models.single { it.id == "skeleton" }
        assertTrue(skeleton.parts.size > 60 && skeleton.parts.all { it.material == AnatomyMaterial.BONE || it.material == AnatomyMaterial.CARTILAGE || it.material == AnatomyMaterial.TOOTH })
        assertEquals("Atlas (vertebra cervicalis I)", skeleton.parts.single { it.id == "atlas" }.latin)
        val arteries = models.single { it.id == "arteries" }
        assertTrue(arteries.contextIds.isNotEmpty() && arteries.parts.filter { !it.context }.all { it.material == AnatomyMaterial.ARTERY })
        // Every system sits in a section of the 3D list; the whole body comes first and has one layer per system.
        systems.forEach { id -> assertTrue(id, models.single { it.id == id }.group in anatomyGroups.map { it.first }) }
        val body = models.first()
        assertEquals("whole-body", body.id)
        assertEquals("body", body.group)
        assertTrue(body.layers.size >= 12 && body.parts.size > 300)
        assertTrue(body.parts.all { p -> body.layers.any { it.id == p.layer } } && body.contextIds.isEmpty())
        assertEquals(body.parts.size, body.parts.map { it.latin }.toSet().size)
        // Switching the muscles off removes them from "Find it".
        val muscles = body.layerIds("muscles")
        assertTrue(muscles.isNotEmpty())
        repeat(5) { seed -> assertTrue(findRound(body, seed.toLong(), exclude = muscles).none { it in muscles }) }
        // catalog.json (read by older versions) still lists only MSZ1 files.
        assertTrue(parseAnatomyCatalog(hosted).none { it.file.startsWith("atlas3d/sys/") })
    }

    @Test fun findRoundAsksEachNameOnceAndAcceptsEitherSideOfAPair() {
        val model = parseAnatomyCatalog(catalog()).single()
        repeat(10) { seed ->
            val round = findRound(model, seed.toLong())
            assertEquals(3, round.size)
            assertEquals(3, round.map { model.latinOf(it) }.toSet().size)
        }
        assertTrue(findCorrect(model, "t_l", "t_r"))
        assertFalse(findCorrect(model, "a", "b"))
        assertFalse(findCorrect(model, "a", null))
    }

    @Test fun bestScoresArePerAccountAndOnlyImprove() {
        val store = AnatomyStore(context, "atlas-a")
        store.record("demo", 60); store.record("demo", 40); store.record("demo", 90)
        assertEquals(90, store.best("demo"))
        assertNull(AnatomyStore(context, "atlas-b").best("demo"))
    }

    @Test fun modelIsDownloadedOnceVerifiedAndThenOpensOffline() = runBlocking {
        val bytes = meshBytes()
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val model = parseAnatomyCatalog(catalog(sha, bytes.size.toLong())).single()
        AnatomyFiles.target(context, model).delete()
        var calls = 0
        fun server(payload: ByteArray): (URL) -> HttpURLConnection = { url ->
            calls++
            object : HttpURLConnection(url) {
                override fun getResponseCode() = 200
                override fun getInputStream() = payload.inputStream()
                override fun connect() {}; override fun disconnect() {}; override fun usingProxy() = false
            }
        }
        // A damaged download is refused and nothing is kept.
        try { AnatomyFiles.load(context, model, "https://media.example", server(bytes.copyOf().also { it[10] = (it[10] + 1).toByte() })); fail() } catch (_: IOException) { }
        assertNull(AnatomyFiles.available(context, model))
        val progress = mutableListOf<Float>()
        assertEquals(2, AnatomyFiles.load(context, model, "https://media.example", server(bytes)) { progress += it }.parts.size)
        assertEquals(1f, progress.last(), 1e-6f)
        assertNotNull(AnatomyFiles.available(context, model))
        val before = calls
        AnatomyFiles.load(context, model, "https://media.example", { error("offline") })
        assertEquals(before, calls)
    }

    /** Stands in for the OpenGL view: one button per part or pin, plus "empty space". */
    private val fakeViewport: AnatomyViewport = { _, model, scene, _, onPick, _ ->
        Column {
            (model.parts.map { it.id } + model.pins.map { it.id }).forEachIndexed { i, id ->
                Button(onClick = { onPick(i) }, modifier = Modifier.testTag("pick_$id")) { Text("$id:${scene.highlight[i] ?: 0}") }
            }
            Button(onClick = { onPick(null) }, modifier = Modifier.testTag("pick_none")) { Text("none") }
        }
    }

    @Test fun learnModeNamesTheTappedPartAndCanHideIt() {
        val model = parseAnatomyCatalog(catalog()).single()
        val mesh = parseAnatomyMesh(meshBytes(), 2)
        compose.setContent { MedStudyTheme("LIGHT") { Anatomy3DScreen(model, "RU", AnatomyStore(context, "learn"), FlashStore(context, "learn"),
            load = { mesh }, viewport = fakeViewport) } }
        compose.onNodeWithTag("atlas3d_hint").assertExists()
        compose.onNodeWithTag("pick_b").performClick()
        compose.onNodeWithTag("atlas3d_latin").assertTextEquals("Tibia")
        compose.onNodeWithTag("atlas3d_name").assertTextEquals("Большеберцовая кость")
        compose.onNodeWithTag("atlas3d_hide").performClick()
        compose.onNodeWithTag("atlas3d_show_all").assertExists()
        // Tapping one side of a pair highlights both pins.
        compose.onNodeWithTag("pick_t_l").performClick()
        compose.onNodeWithTag("atlas3d_latin").assertTextEquals("Processus transversus")
        compose.onNodeWithTag("pick_t_r").assertTextContains("t_r:${0xFF2EC4B6.toInt()}")
        compose.onNodeWithTag("pick_none").performClick()
        compose.onNodeWithTag("atlas3d_hint").assertExists()
    }

    @Test fun findModeScoresTapsAndRecordsTheBest() {
        val model = parseAnatomyCatalog(catalog()).single()
        val mesh = parseAnatomyMesh(meshBytes(), 2)
        val store = AnatomyStore(context, "find"); val flash = FlashStore(context, "find")
        compose.mainClock.autoAdvance = true
        compose.setContent { MedStudyTheme("LIGHT") { Anatomy3DScreen(model, "UZ", store, flash, clock = { 5L }, load = { mesh }, viewport = fakeViewport) } }
        compose.onNodeWithTag("atlas3d_find").performClick()
        val round = findRound(model, 5L)
        round.forEachIndexed { i, target ->
            compose.onNode(hasText(model.nameOf(target)!!.uz, substring = true) and hasAnyAncestor(hasTestTag("atlas3d_prompt")), useUnmergedTree = true).assertExists()
            // The first answer is wrong on purpose; the rest are right.
            val tap = if (i == 0) model.parts.first { model.latinOf(it.id) != model.latinOf(target) }.id else target
            compose.onNodeWithTag("pick_$tap").performClick()
            compose.mainClock.advanceTimeBy(2_000)
            compose.waitForIdle()
        }
        compose.onNodeWithTag("atlas3d_result").assertTextEquals("Natija: 2 / 3")
        compose.runOnIdle { assertEquals(66, store.best(model.id)); assertEquals(1, flash.streak(studyDay(5L))) }
    }

    private fun pathologyCatalog() = catalog().replace("\"color\":\"#E9DFC9\"}", "\"color\":\"#E9DFC9\",\"schematic\":true}")
        .replace("\"en\":\"Tibia\"}}", "\"en\":\"Tibia\"},\"pathology\":true,\"schematic\":true}")

    @Test fun pathologyPartsAppearOnlyInThePathologyView() {
        val model = parseAnatomyCatalog(pathologyCatalog()).single()
        assertTrue(model.parts[0].schematic && !model.parts[0].pathology)
        assertTrue(model.parts[1].pathology); assertEquals(setOf("b"), model.pathologyIds)
        repeat(20) { seed -> assertFalse("b" in findRound(model, seed.toLong())) }
        assertTrue((0 until 20).any { seed -> "b" in findRound(model, seed.toLong(), withPathology = true) })
        val mesh = parseAnatomyMesh(meshBytes(), 2)
        val hiddenViewport: AnatomyViewport = { _, m, scene, _, onPick, _ ->
            Column { (m.parts.map { it.id } + m.pins.map { it.id }).forEachIndexed { i, id ->
                Button(onClick = { onPick(i) }, modifier = Modifier.testTag("pick_$id")) { Text("$id:" + if (i in scene.hidden) "hidden" else "shown") } } }
        }
        compose.setContent { MedStudyTheme("LIGHT") { Anatomy3DScreen(model, "UZ", AnatomyStore(context, "patho"), FlashStore(context, "patho"),
            load = { mesh }, viewport = hiddenViewport) } }
        compose.onNodeWithTag("atlas3d_mode").assertExists()
        compose.onNodeWithTag("pick_b").assertTextContains("b:hidden")
        compose.onNodeWithTag("pick_a").assertTextContains("a:shown")
        compose.onNodeWithTag("pick_a").performClick()
        compose.onNodeWithTag("atlas3d_tag_schematic", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("atlas3d_pathology").performClick()
        compose.onNodeWithTag("pick_b").assertTextContains("b:shown")
        compose.onNodeWithTag("pick_b").performClick()
        compose.onNodeWithTag("atlas3d_tag_pathology", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("atlas3d_normal").performClick()
        compose.onNodeWithTag("pick_b").assertTextContains("b:hidden")
        compose.onNodeWithTag("atlas3d_hint").assertExists()        // the hidden pathology part is no longer selected
    }

    @Test fun modelsWithoutPathologyHaveNoModeSwitch() {
        val model = parseAnatomyCatalog(catalog()).single()
        val mesh = parseAnatomyMesh(meshBytes(), 2)
        compose.setContent { MedStudyTheme("LIGHT") { Anatomy3DScreen(model, "UZ", AnatomyStore(context, "plain"), FlashStore(context, "plain"),
            load = { mesh }, viewport = fakeViewport) } }
        compose.onNodeWithTag("atlas3d_hint").assertExists()
        compose.onNodeWithTag("atlas3d_mode").assertDoesNotExist()
    }

    @Test fun listScreenGroupsModelsAndOpensOne() {
        var opened = ""
        val models = parseAnatomyCatalog(hosted)
        compose.setContent { MedStudyTheme("LIGHT") { Anatomy3DListScreen(HostedListState(models, false, false) {}, "UZ", AnatomyStore(context, "list"), { it }) { opened = it } } }
        compose.onNodeWithTag("atlas3d_list").performScrollToNode(hasTestTag("atlas3d_heart-coronary"))
        compose.onNodeWithTag("atlas3d_heart-coronary").performClick()
        compose.runOnIdle { assertEquals("heart-coronary", opened) }
    }
}
