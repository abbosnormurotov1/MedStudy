package com.medstudy.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Monday–Sunday of a week as "10.11 – 16.11". */
internal fun weekLabel(week: Long): String {
    val monday = week * 7 - 3
    val f = java.text.SimpleDateFormat("dd.MM", java.util.Locale.ROOT).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
    return f.format(java.util.Date(monday * 86_400_000L)) + " – " + f.format(java.util.Date((monday + 6) * 86_400_000L))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LeaderboardScreen(language: String, uid: String?, name: String, avatar: String, university: String, course: String,
    remote: LeaderboardRemote, clock: () -> Long = System::currentTimeMillis) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = studyDay(clock())
    val week = studyWeek(today)
    var joined by remember(uid) { mutableStateOf(uid != null && leaderboardJoined(context, uid)) }
    var tab by remember { mutableStateOf("course") }
    var entries by remember { mutableStateOf<List<LeaderEntry>?>(null) }
    var error by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    val me = remember(uid, name, avatar, university, course, today, reload) { uid?.let { myLeaderEntry(context, it, today, name, avatar, university, course) } }
    val group = me?.group?.ifEmpty { null }

    // Publish my card, then read the board; failures leave a retry button.
    LaunchedEffect(joined, tab, reload, uid) {
        if (!joined || me == null) return@LaunchedEffect
        entries = null; error = false
        if (tab == "course" && group == null) { entries = emptyList(); return@LaunchedEffect }
        try {
            remote.publish(me)
            val list = remote.fetch(week, if (tab == "course") group else null).filter { it.uid != me.uid } + me
            entries = rankLeaders(list)
        } catch (e: CancellationException) { throw e } catch (_: Exception) { error = true }
    }

    Text(tr("Kurs reytingi", "Рейтинг курса", "Course leaderboard"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Text(tr("Haftalik · ${weekLabel(week)}", "За неделю · ${weekLabel(week)}", "This week · ${weekLabel(week)}"),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

    if (uid == null) {
        StudyEmptyState(Icons.Outlined.EmojiEvents, tr("Reyting hisob bilan ishlaydi", "Рейтинг доступен с аккаунтом", "The leaderboard needs an account"),
            tr("Hisobga kiring — kursdoshlaringiz bilan haftalik natijalarni solishtirasiz.", "Войдите, чтобы сравнивать недельные результаты с однокурсниками.", "Sign in to compare this week's progress with your classmates."))
        return
    }
    if (!joined) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().testTag("leader_join_card")) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.EmojiEvents, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                Text(tr("Kursdoshlar bilan bellashing", "Соревнуйтесь с однокурсниками", "Compete with your classmates"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(tr("Reytingda boshqalar ko‘radi: ismingiz, avataringiz, universitet va kurs, shu haftadagi o‘qish kunlari, testlar va kartalar soni. Email va boshqa ma’lumotlar ko‘rinmaydi. Istalgan vaqtda chiqib ketishingiz mumkin.",
                    "Другие увидят: имя, аватар, университет и курс, дни занятий, тесты и карточки за эту неделю. Email и остальное не показываются. Выйти можно в любой момент.",
                    "Others will see your name, avatar, university and year, and this week's study days, quizzes and cards. Your email and anything else stay private. You can leave any time."),
                    style = MaterialTheme.typography.bodySmall)
                Button(onClick = { setLeaderboardJoined(context, uid, true); joined = true }, modifier = Modifier.fillMaxWidth().testTag("leader_join")) {
                    Text(tr("Reytingga qo‘shilish", "Присоединиться", "Join the leaderboard"))
                }
            }
        }
        ScoringNote(language)
        return
    }

    me?.let { MyWeekCard(language, it) }
    SecondaryTabRow(selectedTabIndex = if (tab == "course") 0 else 1, containerColor = MaterialTheme.colorScheme.background) {
        Tab(tab == "course", { tab = "course" }, Modifier.testTag("leader_tab_course"), text = { Text(tr("Kursdoshlar", "Однокурсники", "Classmates")) })
        Tab(tab == "all", { tab = "all" }, Modifier.testTag("leader_tab_all"), text = { Text(tr("Hammasi", "Все", "Everyone")) })
    }
    when {
        tab == "course" && group == null -> StudyEmptyState(Icons.Outlined.School, tr("Universitet va kursni kiriting", "Укажите университет и курс", "Add your university and year"),
            tr("Profilni tahrirlashda universitet va kursni yozing — shunda kursdoshlaringiz bilan bir ro‘yxatda bo‘lasiz.", "В профиле укажите университет и курс, чтобы попасть в список однокурсников.", "Add them in Edit profile to join your classmates' list."))
        error -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(tr("Reytingni yuklab bo‘lmadi. Internetni tekshiring.", "Не удалось загрузить рейтинг. Проверьте интернет.", "Could not load the leaderboard. Check your connection."), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { reload++ }) { Text(tr("Qayta urinish", "Повторить", "Retry")) }
        }
        entries == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        else -> Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().testTag("leader_list"),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))) {
            Column(Modifier.padding(vertical = 4.dp)) {
                entries!!.take(50).forEachIndexed { i, e -> LeaderRow(language, i + 1, e, e.uid == uid, showGroup = tab == "all") }
                val myRank = entries!!.indexOfFirst { it.uid == uid }
                if (myRank >= 50) { HorizontalDivider(); LeaderRow(language, myRank + 1, entries!![myRank], true, tab == "all") }
            }
        }
    }
    ScoringNote(language)
    TextButton(onClick = {
        scope.launch { try { remote.remove(uid) } catch (e: CancellationException) { throw e } catch (_: Exception) { } }
        setLeaderboardJoined(context, uid, false); joined = false; entries = null
    }, modifier = Modifier.testTag("leader_leave"), colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
        Text(tr("Reytingdan chiqish", "Выйти из рейтинга", "Leave the leaderboard"))
    }
}

@Composable
private fun MyWeekCard(language: String, me: LeaderEntry) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().testTag("leader_me")) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf(
                "${me.points}" to tr("ball", "баллов", "points"),
                "${me.days}/7" to tr("kun", "дней", "days"),
                "${me.quizzes}" to tr("test", "тестов", "quizzes"),
                "${me.cards}" to tr("karta", "карточек", "cards"),
            ).forEach { (value, label) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun LeaderRow(language: String, rank: Int, e: LeaderEntry, mine: Boolean, showGroup: Boolean) {
    val medal = when (rank) { 1 -> Color(0xFFFFC94D); 2 -> Color(0xFFC9D1D6); 3 -> Color(0xFFE0A26A); else -> null }
    Row(Modifier.fillMaxWidth().background(if (mine) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .5f) else Color.Transparent)
        .padding(horizontal = 14.dp, vertical = 10.dp).testTag("leader_row_${e.uid}").semantics { stateDescription = "rank $rank" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(medal ?: Color.Transparent), contentAlignment = Alignment.Center) {
            Text("$rank", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (medal != null) Color(0xFF3A2A00) else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Image(painterResource(MedStudyAvatars.drawable(e.avatar)), null, Modifier.size(38.dp).clip(CircleShape))
        Column(Modifier.weight(1f)) {
            Text(e.name + if (mine) localized(language, " (siz)", " (вы)", " (you)") else "", style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text((if (showGroup && e.groupLabel.isNotBlank()) e.groupLabel + " · " else "") + "🔥 ${e.streak}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("${e.points}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun ScoringNote(language: String) {
    Text(localized(language, "Ball: o‘qish kuni × 20, test × 10, karta × 1 (haftasiga ko‘pi bilan $MAX_LEADER_CARDS). Har dushanba yangidan boshlanadi.",
        "Баллы: день занятий × 20, тест × 10, карточка × 1 (до $MAX_LEADER_CARDS в неделю). Каждый понедельник всё начинается заново.",
        "Points: study day × 20, quiz × 10, card × 1 (up to $MAX_LEADER_CARDS a week). Starts fresh every Monday."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
