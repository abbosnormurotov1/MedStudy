package com.medstudy.app

import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w411dp-h891dp-mdpi")
class LeaderboardTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    // 2025-11-08 is a Saturday; its week runs Mon 2025-11-03 .. Sun 2025-11-09.
    private val saturday = 20_400L
    private val noon = saturday * 86_400_000L + 12 * 3_600_000L

    private class FakeBoard : LeaderboardRemote {
        val cards = mutableMapOf<String, LeaderEntry>()
        var removed = mutableListOf<String>()
        override suspend fun publish(entry: LeaderEntry) { cards[entry.uid] = entry }
        override suspend fun remove(uid: String) { cards.remove(uid); removed += uid }
        override suspend fun fetch(week: Long, group: String?) = cards.values.filter { it.week == week && (group == null || it.group == group) }
    }

    private fun entry(uid: String, name: String, group: String, days: Int, quizzes: Int, cards: Int, streak: Int = 0) =
        LeaderEntry(uid, name, "portrait_2", group, "TTA · 2", studyWeek(saturday), days, quizzes, cards, streak)

    @Test fun groupsScoresAndRanks() {
        assertEquals(leaderGroup("TTA", "2-kurs"), leaderGroup(" t.t.a. ", "2"))
        assertEquals("toshkenttibbiyotakademiyasi|3", leaderGroup("Toshkent tibbiyot akademiyasi", "3-kurs"))
        assertNull(leaderGroup("", "2")); assertNull(leaderGroup("TTA", "kurs"))
        assertEquals(studyWeek(saturday - 5), studyWeek(saturday))          // Monday and Saturday share a week
        assertEquals(studyWeek(saturday) + 1, studyWeek(saturday + 2))      // the next Monday starts a new one
        assertEquals(4 * 20 + 3 * 10 + 500, leaderPoints(4, 3, 900))        // cards are capped
        assertEquals("03.11 – 09.11", weekLabel(studyWeek(saturday)))
        val ranked = rankLeaders(listOf(entry("a", "Bek", "g", 2, 0, 0, streak = 1), entry("b", "Ali", "g", 2, 0, 0, streak = 5), entry("c", "Zuhra", "g", 5, 0, 0)))
        assertEquals(listOf("c", "b", "a"), ranked.map { it.uid })
    }

    @Test fun myCardCountsOnlyThisWeek() {
        val uid = "leader-me"; clearLocalAccountData(context, uid)
        val flash = FlashStore(context, uid)
        listOf(saturday - 9, saturday - 3, saturday - 1, saturday).forEach { flash.markStudied(it) }   // one day last week
        flash.record("d", "old", true, saturday - 7)                         // last week's card does not count
        repeat(4) { flash.record("d", "t$it", true, saturday) }
        val quiz = QuizStore(context, uid)
        quiz.record("q", QuizScore(1, 1), today = saturday - 8)                // last week
        quiz.record("q", QuizScore(1, 1), today = saturday - 1)
        quiz.record("q", QuizScore(1, 1), today = saturday)
        val me = myLeaderEntry(context, uid, saturday, "  Aziz  ", "portrait_3", "TTA", "2-kurs")
        assertEquals("Aziz", me.name); assertEquals("TTA · 2-kurs", me.groupLabel); assertEquals(leaderGroup("TTA", "2"), me.group)
        assertEquals(3, me.days); assertEquals(2, me.quizzes); assertEquals(4, me.cards)
        assertEquals(3 * 20 + 2 * 10 + 4, me.points)
        assertEquals(0, QuizStore(context, uid).finishedThisWeek(saturday + 2))  // Monday: a fresh week
    }

    private fun show(uid: String?, board: FakeBoard, university: String = "TTA", course: String = "2-kurs") {
        compose.setContent { MedStudyTheme("LIGHT") {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) {
                LeaderboardScreen("UZ", uid, "Aziz", "portrait_1", university, course, board) { noon }
            }
        } }
    }

    @Test fun guestIsAskedToSignIn() {
        show(null, FakeBoard())
        compose.onNodeWithText("Reyting hisob bilan ishlaydi").assertExists()
        compose.onNodeWithTag("leader_join").assertDoesNotExist()
    }

    @Test fun joiningPublishesMyCardAndRanksMeAmongClassmates() {
        val uid = "leader-join"; clearLocalAccountData(context, uid)
        FlashStore(context, uid).markStudied(saturday)
        val board = FakeBoard().apply {
            val g = leaderGroup("TTA", "2")!!
            cards["x"] = entry("x", "Malika", g, 6, 4, 50)
            cards["y"] = entry("y", "Javlon", g, 0, 0, 3)
            cards["z"] = entry("z", "Boshqa kurs", "boshqa|1", 7, 9, 400)
        }
        show(uid, board)
        compose.onNodeWithTag("leader_join_card").assertExists()
        assertTrue(board.cards[uid] == null)                                   // nothing is public before joining
        compose.onNodeWithTag("leader_join").performClick()
        compose.waitUntil(3_000) { compose.onAllNodesWithTag("leader_list").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(20, board.cards.getValue(uid).points)
        compose.onNodeWithTag("leader_row_x", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("leader_row_$uid", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("leader_row_z", useUnmergedTree = true).assertDoesNotExist()   // another course
        compose.onNodeWithText("Aziz (siz)").assertExists()
        compose.onNodeWithTag("leader_tab_all").performClick()
        compose.waitUntil(3_000) { compose.onAllNodesWithTag("leader_row_z", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("leader_leave").performScrollTo().performClick()
        compose.waitUntil(3_000) { board.removed == listOf(uid) }
        compose.onNodeWithTag("leader_join_card").assertExists()
        assertFalse(leaderboardJoined(context, uid))
    }

    @Test fun withoutUniversityOnlyTheWholeBoardIsShown() {
        val uid = "leader-nogroup"; clearLocalAccountData(context, uid)
        setLeaderboardJoined(context, uid, true)
        val board = FakeBoard().apply { cards["x"] = entry("x", "Malika", "tta|2", 1, 0, 0) }
        show(uid, board, university = "", course = "")
        compose.onNodeWithText("Universitet va kursni kiriting").assertExists()
        compose.onNodeWithTag("leader_tab_all").performClick()
        compose.waitUntil(3_000) { compose.onAllNodesWithTag("leader_row_x", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }
}
