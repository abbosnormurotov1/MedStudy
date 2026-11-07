package com.medstudy.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w411dp-h891dp-mdpi", application = MedStudyTestApplication::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class GuestFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before fun resetGuestSession() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("medstudy_settings", Context.MODE_PRIVATE).edit().clear().putBoolean("onboarding_complete",true).commit()
        context.getSharedPreferences("medstudy_reading_guest", Context.MODE_PRIVATE).edit().clear().commit()
        com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
        compose.activityRule.scenario.recreate()
    }

    @Test fun guestCanReadSaveAndCompleteAResource() {
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Mehmon sifatida davom etish").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Mehmon sifatida davom etish").performScrollTo().performClick()
        try {
            compose.waitUntil(15_000) { compose.onAllNodesWithText("Bugun nimani o‘rganamiz?").fetchSemanticsNodes().isNotEmpty() }
        } catch (error: Throwable) {
                throw error
        }
        compose.onNodeWithTag("resource_list").performScrollToNode(hasTestTag("home_subjects"))
        compose.onNodeWithTag("home_subjects").performClick()
        compose.onNodeWithText("Biokimyo").performClick()
        compose.waitUntil(15_000) { compose.onAllNodes(hasText("Fermentlar va kataliz") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Fermentlar va kataliz") and hasClickAction()).performClick()
        compose.onNodeWithTag("resource_list").performScrollToNode(hasText("Fermentlar va kataliz") and hasClickAction())
        compose.onNode(hasText("Fermentlar va kataliz") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("Saqlash").performClick()
        compose.onNodeWithText("O‘qib bo‘ldim").performScrollTo().performClick()
        compose.onNodeWithText("O‘qilgan").assertExists()
        compose.runOnIdle {
            val store = StudyStore(ApplicationProvider.getApplicationContext<Context>(), null)
            assertTrue(store.saved().isNotEmpty())
            assertTrue(store.completed().isNotEmpty())
        }
    }
    @Test fun quizzesOpenFromHomeAndFromTheirTopicOffline() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        QuizCatalog.cacheFile(context).apply { parentFile?.mkdirs() }.writeText(java.io.File("../hosting/quizzes/catalog.json").readText())
        DeckCatalog.cacheFile(context).apply { parentFile?.mkdirs() }.writeText(java.io.File("../hosting/flashcards/decks.json").readText())
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Mehmon sifatida davom etish").performScrollTo().performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Bugun nimani o‘rganamiz?").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("resource_list").performScrollToNode(hasText("Testlar"))
        compose.onNodeWithText("Testlar").performClick()
        compose.onNodeWithText("Odam organizmi — test").performClick()
        compose.onNodeWithText("Mashq rejimi").performClick()
        compose.onNodeWithTag("nav_home").assertDoesNotExist()
        compose.onNodeWithContentDescription("Orqaga").performClick()
        compose.onNodeWithText("Testdan chiqasizmi?").assertExists()
        compose.onNodeWithText("Chiqish").performClick()
        compose.onNodeWithText("Mashq rejimi").assertDoesNotExist()
        compose.onNodeWithContentDescription("Orqaga").performClick()
        compose.onNodeWithTag("resource_list").performScrollToNode(hasTestTag("home_subjects"))
        compose.onNodeWithTag("home_subjects").performClick()
        compose.onNodeWithTag("resource_list").performScrollToNode(hasText("Anatomiya"))
        compose.onNodeWithText("Anatomiya").performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Osteologiya").fetchSemanticsNodes().isNotEmpty() }
        val sections = listOf("Anatomiyaga kirish", "Osteologiya").map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top }
        assertTrue(sections[0] < sections[1])
        compose.onNodeWithText("Anatomiyaga kirish").performClick()
        val pdf = compose.onNodeWithText("Odam organizmi — PDF").fetchSemanticsNode().boundsInRoot.top
        val quiz = compose.onNodeWithText("Odam organizmi — test", substring = true).fetchSemanticsNode().boundsInRoot.top
        assertTrue("Quiz must follow the PDF", pdf < quiz)
        val deck = compose.onNodeWithText("Odam organizmi — atamalar").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Flashcards come after the quiz", quiz < deck)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Osteologiya").performClick()
        compose.onNodeWithText("Umurtqa pog‘onasi anatomiyasi").performClick()
        compose.onNodeWithText("Umumiy tushunchalar").performClick()
        val osteologyPdf = compose.onNodeWithText("Osteologiya — PDF").fetchSemanticsNode().boundsInRoot.top
        val osteologyQuiz = compose.onNodeWithText("Osteologiya — test", substring = true).fetchSemanticsNode().boundsInRoot.top
        assertTrue("Osteology quiz must follow its PDF", osteologyPdf < osteologyQuiz)
        compose.onNodeWithTag("resource_list").performScrollToNode(hasText("Osteologiya — atamalar"))
        compose.onNodeWithText("Osteologiya — atamalar").performClick()
        compose.onNodeWithText("Osteologiya — atamalar").assertExists()
        compose.onNodeWithTag("flash_today").assertTextEquals("Bugun: 0 ta takrorlash, 10 ta yangi")
        compose.onNodeWithTag("flash_start").performClick()
        capturePreview("flash-front")
        compose.onNodeWithTag("flash_flip").performClick()
        compose.waitForIdle()
        capturePreview("flash-back")
        compose.onNodeWithContentDescription("Orqaga").performClick()
        compose.onNodeWithContentDescription("Profil").performClick()
        compose.onNodeWithContentDescription("Bosh sahifa").performClick()
        compose.onNodeWithTag("resource_list").performScrollToNode(hasTestTag("home_flashcards"))
        compose.onNodeWithTag("home_flashcards").performClick()
        compose.onNodeWithTag("flash_streak").assertExists()
        capturePreview("flash-list")
        compose.onNodeWithText("Butun lug‘at").assertExists()
        compose.onNodeWithContentDescription("Bosh sahifa").performClick()
        compose.onNodeWithTag("resource_list").performScrollToNode(hasTestTag("home_games"))
        compose.onNodeWithTag("home_games").performClick()
        listOf("Juftlik", "Imlo", "Tezlik raundi").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("Osteologiya — atamalar").performClick()
        compose.onNodeWithTag("game_match").performClick()
        compose.onNodeWithTag("match_game").assertExists()
        compose.onNodeWithTag("nav_home").assertDoesNotExist()
        capturePreview("game-match")
        compose.onNodeWithContentDescription("Orqaga").performClick()
        compose.onNodeWithTag("games_menu").assertExists()
        QuizCatalog.cacheFile(context).delete()
        DeckCatalog.cacheFile(context).delete()
    }
    @Test fun spineSectionsFollowTheSelectedLanguageAndBackNavigation() {
        compose.onNodeWithText("Mehmon sifatida davom etish").performScrollTo().performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Bugun nimani o‘rganamiz?").fetchSemanticsNodes().isNotEmpty() }
        data class Labels(val profile: String, val settings: String, val home: String, val all: String, val anatomy: String,
            val osteology: String, val spine: String, val first: String, val last: String, val empty: String)
        val uz = Labels("Profil", "Sozlamalar", "Bosh sahifa", "Barcha fanlar", "Anatomiya", "Osteologiya", "Umurtqa pog‘onasi anatomiyasi", "Umumiy tushunchalar", "Dumg‘aza-dum umurtqasi", "Manba hali joylanmagan")
        val ru = Labels("Профиль", "Настройки", "Главная", "Все предметы", "Анатомия", "Остеология", "Анатомия позвоночного столба", "Общие сведения", "Крестец и копчик", "Материал ещё не добавлен")
        val en = Labels("Profile", "Settings", "Home", "All subjects", "Anatomy", "Osteology", "Anatomy of the vertebral column", "General concepts", "Sacrum and coccyx", "Resource not added yet")
        var previous = uz
        listOf(uz to "O‘zbekcha", ru to "Русский", en to "English").forEachIndexed { index, (labels, languageName) ->
            if (index > 0) {
                compose.onNodeWithContentDescription(previous.settings).performClick()
                compose.onNodeWithText(languageName).performScrollTo().performClick()
                compose.onNodeWithContentDescription(labels.home).performClick()
            }
            compose.onNodeWithTag("resource_list").performScrollToNode(hasTestTag("home_subjects"))
            compose.onNodeWithTag("home_subjects").performClick()
            compose.onNodeWithText(labels.all).assertDoesNotExist()
            compose.onNodeWithTag("resource_list").performScrollToNode(hasText(labels.anatomy))
            compose.onNodeWithText(labels.anatomy).performClick()
            compose.waitUntil(15_000) { compose.onAllNodesWithText(labels.osteology).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(labels.osteology).performClick()
            compose.onNodeWithText(labels.spine).performClick()
            compose.onNodeWithText(labels.first).assertExists()
            compose.onNodeWithTag("resource_list").performScrollToNode(hasText(labels.last))
            compose.onNodeWithText(labels.last).performClick()
            compose.onNodeWithText(labels.empty).assertExists()
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithText(labels.first).assertExists()
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithText(labels.spine).assertExists()
            previous = labels
        }
    }

    @Test fun bookLibraryContainsSubjectsAndNoLessonOrSampleCards() {
        compose.onNodeWithText("Mehmon sifatida davom etish").performScrollTo().performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Bugun nimani o‘rganamiz?").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Kutubxona").performClick()
        compose.onNodeWithText("Fan qidirish").assertExists()
        compose.onNodeWithText("Fanlar").assertDoesNotExist()
        compose.onNodeWithText("Fermentlar va kataliz").assertDoesNotExist()
        capturePreview("library")
        compose.onNodeWithText("Anatomiya").performClick()
        listOf("O‘zbek tilidagi kitoblar", "Rus tilidagi kitoblar", "Ingliz tilidagi kitoblar").forEach { category ->
            compose.onNodeWithText(category).assertExists().performClick()
            compose.onNodeWithText("Kitoblar hali joylanmagan").assertExists()
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        }
        capturePreview("library-languages")
        compose.onNodeWithText("Osteologiya").assertDoesNotExist()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("resource_list").performScrollToNode(hasText("Operativ jarrohlik va topografik anatomiya"))
        compose.onNodeWithText("Operativ jarrohlik va topografik anatomiya").performClick()
        compose.onNodeWithText("O‘zbek tilidagi kitoblar").assertExists()
        compose.onNodeWithText("Rus tilidagi kitoblar").assertExists()
        compose.onNodeWithText("Ingliz tilidagi kitoblar").assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Fan qidirish").assertExists()
    }

    @Test fun firstLaunchIntroducesThreePagesBeforeLoginAndRemembersLanguage() {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val prefs=context.getSharedPreferences("medstudy_settings",Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("onboarding").assertExists()
        capturePreview("onboarding")
        compose.onNodeWithText("RU").performClick()
        compose.onNodeWithText("Первый шаг в медицину").assertExists()
        compose.onNodeWithText("Далее").performClick()
        compose.onNodeWithText("Знания всегда с вами").assertExists()
        compose.onNodeWithText("Далее").performClick()
        compose.onNodeWithText("Понимайте медицинские термины").assertExists()
        compose.onNodeWithText("Начать").performClick()
        compose.onNodeWithText("Войдите в аккаунт").assertExists()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("onboarding").assertDoesNotExist()
        compose.onNodeWithText("Войдите в аккаунт").assertExists()
        org.junit.Assert.assertTrue(prefs.getBoolean("onboarding_complete",false))
    }

    @Test fun homeIsInitiallySelectedInCenterAndSettingsIsSeparateFromProfile() {
        compose.onNodeWithText("Mehmon sifatida davom etish").performScrollTo().performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Bugun nimani o‘rganamiz?").fetchSemanticsNodes().isNotEmpty() }
        capturePreview("home")
        compose.onNodeWithTag("nav_home").assertIsSelected()
        compose.onNodeWithTag("nav_home").assertTextEquals("Bosh sahifa")
        // One way into subjects (the "Fanlar" metric) and a featured dictionary card.
        compose.onNodeWithTag("resource_list").performScrollToNode(hasTestTag("home_dictionary"))
        compose.onNodeWithTag("home_dictionary").assertExists()
        compose.onNodeWithText("Lug‘atni ochish").assertExists()
        compose.onNodeWithText("Barcha fanlar").assertDoesNotExist()
        capturePreview("home-study-space")
        compose.onNodeWithTag("resource_list").performScrollToIndex(0)
        compose.onNodeWithTag("resource_list").performScrollToIndex(5)
        compose.onNodeWithText("O‘quv materiallari").assertDoesNotExist()
        compose.onNodeWithText("Odam organizmi — PDF").assertDoesNotExist()
        val order=listOf("Profil","Kutubxona","Bosh sahifa","Yuklanganlar","Sozlamalar").map { compose.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot.center.x }
        assertTrue(order.zipWithNext().all { (a,b)->a<b })
        compose.onNodeWithContentDescription("Profil").performClick()
        compose.onNodeWithText("Til, mavzu va eslatmalar").assertDoesNotExist()
        compose.onNodeWithContentDescription("Sozlamalar").performClick()
        compose.onNodeWithText("O‘zingizga moslang").assertExists()
        capturePreview("settings")
        compose.onNodeWithText("English").performScrollTo().performClick()
        compose.onNodeWithText("Dark").performScrollTo().performClick()
        capturePreview("settings-dark")
        val prefs=ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("medstudy_settings",Context.MODE_PRIVATE)
        org.junit.Assert.assertEquals("DARK",prefs.getString("theme",null))
        compose.onNodeWithContentDescription("Home").performClick()
        compose.onNodeWithText("What will you learn today?").assertExists()
    }

    @Test fun savedLessonsCanBeReopenedFromProfileAndRemovedFromTheCollection() {
        compose.onNodeWithText("Mehmon sifatida davom etish").performScrollTo().performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Bugun nimani o‘rganamiz?").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("resource_list").performScrollToNode(hasTestTag("home_subjects"))
        compose.onNodeWithTag("home_subjects").performClick()
        compose.onNodeWithText("Biokimyo").performClick()
        compose.waitUntil(15_000) { compose.onAllNodes(hasText("Fermentlar va kataliz") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Fermentlar va kataliz") and hasClickAction()).performClick()
        compose.onNode(hasText("Fermentlar va kataliz") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("Saqlash").performClick()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithContentDescription("Profil").performClick()
        compose.onNodeWithTag("profile_saved").performClick()   // the bookmark icon in the header's top-right corner
        compose.onNodeWithContentDescription("Saqlanganlardan olish").performClick()
        compose.onNodeWithText("Material topilmadi").assertExists()
        compose.runOnIdle { org.junit.Assert.assertTrue(StudyStore(ApplicationProvider.getApplicationContext<Context>(), null).saved().isEmpty()) }
    }

    private fun capturePreview(name: String) {
        compose.waitForIdle()
        compose.runOnUiThread {
            val view=compose.activity.window.decorView
            val image=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(image))
            val folder=java.io.File("/tmp/medstudy10-preview").apply { mkdirs() }
            java.io.File(folder,"$name.png").outputStream().use { stream ->
                image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream)
            }
            image.recycle()
        }
    }

    @Test fun loginLanguageSwitchesBeforeAuthenticationAndPersistsIntoGuestSession() {
        compose.onNodeWithText("RU").performScrollTo().performClick()
        compose.onNodeWithText("Войдите в аккаунт").assertExists()
        compose.onNodeWithText("EN").performScrollTo().performClick()
        compose.onNodeWithText("Sign in to your account").assertExists()
        compose.onNodeWithText("Continue as guest").performScrollTo().performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("What will you learn today?").fetchSemanticsNodes().isNotEmpty() }
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("medstudy_settings", Context.MODE_PRIVATE)
        org.junit.Assert.assertEquals("EN", prefs.getString("language", null))
    }
}

class MedStudyTestApplication : android.app.Application() {
    override fun onCreate() {
        super.onCreate()
        // Robolectric does not run FirebaseInitProvider automatically.
        com.google.firebase.FirebaseApp.initializeApp(this)
        // Robolectric keeps statics between tests but closes the previous app's SQLite connections.
        com.medstudy.app.data.MedStudyDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }.set(null, null)
        try { androidx.work.WorkManager.getInstance(this) }
        catch (_: IllegalStateException) {
            androidx.work.WorkManager.initialize(this, androidx.work.Configuration.Builder().setMinimumLoggingLevel(android.util.Log.ERROR).build())
        }
    }
}
