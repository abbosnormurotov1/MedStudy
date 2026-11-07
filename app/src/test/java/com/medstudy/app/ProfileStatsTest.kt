package com.medstudy.app

import android.content.Context
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w411dp-h891dp-mdpi")
class ProfileStatsTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Before fun firebase() {
        // The profile reads FirebaseAuth (no user here = guest); a fake default app is enough, nothing goes online.
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) com.google.firebase.FirebaseApp.initializeApp(context,
            com.google.firebase.FirebaseOptions.Builder().setApplicationId("1:1:android:1").setApiKey("test-key").setProjectId("medstudy-test").build())
        listOf("flash", "quiz", "games", "atlas3d", "pdfmarks").forEach {
            context.getSharedPreferences("medstudy_${it}_guest", Context.MODE_PRIVATE).edit().clear().commit()
        }
        context.getSharedPreferences("medstudy_profile_guest", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun calendarHasThirteenMondayFirstWeeksEndingToday() {
        val today = 20_400L                         // 2025-11-08, a Saturday
        val weeks = calendarWeeks(today)
        assertEquals(13, weeks.size)
        assertTrue(weeks.all { it.size == 7 })
        assertEquals(0L, Math.floorMod(weeks.first().first()!! + 3, 7L))   // first cell is a Monday
        assertEquals(today, weeks.last()[5])
        assertNull(weeks.last()[6])                  // Sunday has not come yet
        assertEquals(13 * 7 - 1, weeks.flatten().filterNotNull().size)
    }

    @Test fun studyDaysAreRememberedAndOldStreaksAreBackfilled() {
        val old = context.getSharedPreferences("medstudy_flash_old", Context.MODE_PRIVATE)
        old.edit().clear().putLong("streak_last", 100L).putInt("streak_days", 3).putInt("streak_best", 3).commit()
        val store = FlashStore(context, "old")
        assertEquals(setOf(98L, 99L, 100L), store.studyDays())
        store.markStudied(101L); store.markStudied(101L); store.markStudied(105L)
        assertEquals(setOf(98L, 99L, 100L, 101L, 105L), store.studyDays())
        assertEquals(4, store.best())
        assertEquals(1, store.streak(105L))
    }

    @Test fun statsGatherEveryStoreAndBadgesFollowThem() {
        val quiz = parseQuizCatalog(java.io.File("../hosting/quizzes/catalog.json").readText())
        val decks = parseDeckCatalog(java.io.File("../hosting/flashcards/decks.json").readText())
        val models = parseAnatomyCatalog(java.io.File("../hosting/atlas3d/catalog.json").readText())
        val quizStore = QuizStore(context, null)
        quizStore.record(quiz[0].id, QuizScore(30, 30)); quizStore.record(quiz[1].id, QuizScore(15, 30))
        val flash = FlashStore(context, null)
        val day = 20_000L
        (1..7).forEach { flash.markStudied(day - 7 + it) }
        decks[0].terms.take(4).forEach { t -> repeat(3) { flash.record(decks[0].id, t.id, true, day) } }
        AnatomyStore(context, null).record(models[1].id, 90)
        GameStore(context, null).recordScore(MiniGame.SPEED, "d", 5)
        PdfMarkStore(context, null).upsert("lessons/a.pdf", PdfMark("m", 0, 0, 1, markColours[0], "izoh", 1))

        val s = collectProfileStats(context, null, day, read = 3, saved = 2, quiz, decks, models)
        assertEquals(7, s.streak); assertEquals(7, s.bestStreak)
        assertEquals(2, s.quizzesTaken); assertEquals(75, s.quizAverage); assertEquals(100, s.quizBest)
        assertEquals(4, s.cardsLearned)
        assertEquals(90, s.atlasBest); assertEquals(1, s.atlasModelsPlayed); assertEquals(models.size, s.atlasModels)
        assertEquals(1, s.highlights); assertEquals(1, s.notes); assertEquals(1, s.gameRecords)

        val earned = achievements(s).filter { it.earned }.map { it.id }.toSet()
        assertEquals(setOf("first_day", "week_streak", "first_quiz", "perfect_quiz", "reader", "anatomist"), earned)
        assertEquals(10, achievements(s).size)
    }

    @Test fun profileShowsHeaderStatsCalendarAndBadges() {
        val now = 1_762_560_000_000L                  // a fixed instant, so the calendar is stable
        val today = studyDay(now)
        FlashStore(context, null).markStudied(today)
        compose.setContent { MedStudyTheme("LIGHT") {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                ProfileScreen("UZ", completedCount = 1, savedCount = 0, onExit = {}, clock = { now })
            }
        } }
        compose.onNodeWithTag("profile_name").assertTextEquals("Mehmon profili")
        compose.onNodeWithTag("profile_kind").assertTextEquals("Mehmon")
        compose.onNodeWithTag("stat_streak").assertTextContains("1", substring = true)
        compose.onNodeWithTag("stat_read").assertTextContains("dars o‘qildi", substring = true)
        compose.onNodeWithTag("day_$today", useUnmergedTree = true).assertContentDescriptionEquals("studied")
        compose.onNodeWithTag("day_${today - 1}", useUnmergedTree = true).assertContentDescriptionEquals("free")
        compose.onNodeWithTag("badge_first_day").performScrollTo().assertContentDescriptionEquals("earned")
        compose.onNodeWithTag("badge_week_streak").performScrollTo().assertContentDescriptionEquals("locked").performClick()
        compose.onNodeWithTag("badge_dialog").assertExists()
        compose.onNodeWithText("1 / 7").assertExists()
    }
}
