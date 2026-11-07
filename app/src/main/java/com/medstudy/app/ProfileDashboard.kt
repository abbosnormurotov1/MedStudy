package com.medstudy.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** How the student signed in, shown as a small badge in the header. */
enum class AccountKind { GOOGLE, EMAIL, GUEST }

@Composable
internal fun ProfileHeader(language: String, name: String, email: String?, avatar: String, university: String, course: String,
    kind: AccountKind, memberDays: Int, streak: Int, savedCount: Int = 0, onSaved: () -> Unit = {}, onEdit: () -> Unit = {}) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.fillMaxWidth().clip(shape)
        .background(Brush.linearGradient(listOf(Color(0xFF123E48), Color(0xFF0E7C72), Color(0xFF16A394))))
        .padding(20.dp).testTag("profile_header")) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Image(painterResource(MedStudyAvatars.drawable(avatar)), tr("Profil avatari", "Аватар профиля", "Profile avatar"),
                    Modifier.size(76.dp).clip(CircleShape).border(3.dp, Color.White.copy(alpha = .85f), CircleShape))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(name, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("profile_name"))
                    if (!email.isNullOrBlank()) Text(email, color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    HeaderPill(when (kind) {
                        AccountKind.GOOGLE -> tr("Google hisobi", "Аккаунт Google", "Google account")
                        AccountKind.EMAIL -> tr("Email hisobi", "Аккаунт email", "Email account")
                        AccountKind.GUEST -> tr("Mehmon", "Гость", "Guest")
                    }, Modifier.testTag("profile_kind"))
                }
                // Top-right corner: saved materials and profile editing as small round buttons.
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderIcon(Icons.Outlined.BookmarkBorder, tr("Saqlangan materiallar", "Сохранённые материалы", "Saved materials"), "profile_saved", onSaved,
                        badge = savedCount.takeIf { it > 0 })
                    HeaderIcon(Icons.Outlined.Edit, tr("Profilni tahrirlash", "Редактировать профиль", "Edit profile"), "profile_edit", onEdit)
                }
            }
            if (university.isNotBlank() || course.isNotBlank()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (university.isNotBlank()) HeaderPill("🎓 $university", Modifier.weight(1f, fill = false))
                if (course.isNotBlank()) HeaderPill("📚 $course")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("🔥 " + tr("$streak kun ketma-ket", "$streak дн. подряд", "$streak-day streak"), color = Color.White, style = MaterialTheme.typography.labelLarge)
                Text("📅 " + tr("MedStudy’da $memberDays kun", "В MedStudy $memberDays дн.", "$memberDays days on MedStudy"), color = Color.White.copy(alpha = .9f), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun HeaderIcon(icon: ImageVector, label: String, tag: String, onClick: () -> Unit, badge: Int? = null) {
    Box {
        Surface(onClick = onClick, shape = CircleShape, color = Color.White.copy(alpha = .2f), contentColor = Color.White,
            modifier = Modifier.size(40.dp).testTag(tag).semantics { contentDescription = label }) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(20.dp)) }
        }
        if (badge != null) Text(if (badge > 99) "99+" else "$badge", Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp)
            .clip(RoundedCornerShape(50)).background(Color(0xFFFFC94D)).padding(horizontal = 5.dp),
            color = Color(0xFF4A3000), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HeaderPill(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .18f)).padding(horizontal = 10.dp, vertical = 4.dp),
        color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun ProfileStatsGrid(language: String, s: ProfileStats) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val tiles = listOf(
        StatTileData("streak", Icons.Outlined.LocalFireDepartment, Color(0xFFFF7A45), "${s.streak}", tr("kun ketma-ket", "дней подряд", "day streak"),
            tr("Eng uzun: ${s.bestStreak}", "Рекорд: ${s.bestStreak}", "Best: ${s.bestStreak}")),
        StatTileData("quiz", Icons.Outlined.Quiz, Color(0xFF5B7FD6), "${s.quizzesTaken}", tr("test yechildi", "тестов пройдено", "quizzes taken"),
            s.quizAverage?.let { tr("O‘rtacha $it% · eng yaxshi ${s.quizBest}%", "В среднем $it% · лучший ${s.quizBest}%", "Avg $it% · best ${s.quizBest}%") }
                ?: tr("Hali test yechilmagan", "Тестов пока нет", "No quizzes yet")),
        StatTileData("cards", Icons.Outlined.Style, Color(0xFF8E6BD8), "${s.cardsLearned}", tr("atama o‘rganildi", "терминов выучено", "terms learned"),
            tr("Bugun takrorlash: ${s.cardsDue}", "К повторению сегодня: ${s.cardsDue}", "Due today: ${s.cardsDue}")),
        StatTileData("read", Icons.AutoMirrored.Outlined.MenuBook, Color(0xFF0E8A7E), "${s.read}", tr("dars o‘qildi", "уроков прочитано", "lessons read"),
            tr("Saqlangan: ${s.saved}", "Сохранено: ${s.saved}", "Saved: ${s.saved}")),
        StatTileData("atlas", Icons.Outlined.ViewInAr, Color(0xFF2EA3C7), s.atlasBest?.let { "$it%" } ?: "—", tr("3D «Topib ber»", "3D «Найди»", "3D Find it"),
            tr("${s.atlasModelsPlayed}/${s.atlasModels} model", "Моделей: ${s.atlasModelsPlayed}/${s.atlasModels}", "${s.atlasModelsPlayed}/${s.atlasModels} models")),
        StatTileData("marks", Icons.Outlined.BorderColor, Color(0xFFE0A21B), "${s.highlights}", tr("PDF belgisi", "выделений в PDF", "PDF highlights"),
            tr("Izohlar: ${s.notes}", "Заметок: ${s.notes}", "Notes: ${s.notes}")),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(tr("Statistika", "Статистика", "Statistics"))
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { StatTile(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

private data class StatTileData(val id: String, val icon: ImageVector, val tint: Color, val value: String, val label: String, val sub: String)

@Composable
private fun StatTile(t: StatTileData, modifier: Modifier) {
    Surface(modifier.testTag("stat_${t.id}").semantics(mergeDescendants = true) {}, shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(t.tint.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                Icon(t.icon, null, tint = t.tint, modifier = Modifier.size(20.dp))
            }
            Text(t.value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(t.label, style = MaterialTheme.typography.labelLarge)
            Text(t.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionTitle(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

/** A GitHub-style grid of the last 13 weeks: filled squares are study days, today has a ring. */
@Composable
internal fun StudyCalendar(language: String, studyDays: Set<Long>, today: Long) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val weeks = remember(today) { calendarWeeks(today) }
    val shown = weeks.flatten().filterNotNull()
    val count = shown.count { it in studyDays }
    val days = when (language) { "RU" -> listOf("Пн", "", "Ср", "", "Пт", "", ""); "EN" -> listOf("Mon", "", "Wed", "", "Fri", "", ""); else -> listOf("Du", "", "Ch", "", "Ju", "", "") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(tr("O‘qish taqvimi", "Календарь занятий", "Study calendar"), tr("3 oyda $count kun", "$count дн. за 3 мес.", "$count days in 3 months"))
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().testTag("study_calendar"),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val labelWidth = 30.dp
                    val gap = 3.dp
                    val cell = ((maxWidth - labelWidth - gap * (weeks.size - 1)) / weeks.size).coerceAtMost(22.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        Column(Modifier.width(labelWidth), verticalArrangement = Arrangement.spacedBy(gap)) {
                            days.forEach { Box(Modifier.height(cell), contentAlignment = Alignment.CenterStart) { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                        }
                        weeks.forEach { week ->
                            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                                week.forEach { day ->
                                    val studied = day != null && day in studyDays
                                    Box(Modifier.size(cell).clip(RoundedCornerShape(4.dp))
                                        .background(when { day == null -> Color.Transparent; studied -> MaterialTheme.colorScheme.primary; else -> MaterialTheme.colorScheme.surfaceVariant })
                                        .then(if (day == today) Modifier.border(2.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(4.dp)) else Modifier)
                                        .then(if (day != null) Modifier.testTag("day_$day").semantics { contentDescription = if (studied) "studied" else "free" } else Modifier))
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
                    Text(tr("o‘qilmagan", "без занятий", "no study"), style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primary))
                    Text(tr("o‘qilgan kun", "день занятий", "study day"), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
internal fun AchievementsGrid(language: String, list: List<Achievement>) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    var open by remember { mutableStateOf<Achievement?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(tr("Yutuqlar", "Достижения", "Achievements"), "${list.count { it.earned }} / ${list.size}")
        list.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { a ->
                    Surface(onClick = { open = a }, shape = MaterialTheme.shapes.large, modifier = Modifier.weight(1f).testTag("badge_${a.id}")
                        .semantics { contentDescription = if (a.earned) "earned" else "locked" },
                        color = if (a.earned) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))) {
                        Column(Modifier.padding(vertical = 14.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(if (a.earned) Color(0xFFFFC94D) else MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                                Icon(if (a.earned) Icons.Outlined.EmojiEvents else Icons.Outlined.Lock, null,
                                    tint = if (a.earned) Color(0xFF7A4B00) else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                            }
                            Text(a.title.text(language), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                fontWeight = if (a.earned) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    open?.let { a ->
        AlertDialog(onDismissRequest = { open = null }, confirmButton = { TextButton(onClick = { open = null }) { Text(tr("Yopish", "Закрыть", "Close")) } },
            icon = { Icon(if (a.earned) Icons.Outlined.EmojiEvents else Icons.Outlined.Lock, null) },
            title = { Text(a.title.text(language)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("badge_dialog")) {
                    Text(a.how.text(language))
                    LinearProgressIndicator(progress = { (a.progress.toFloat() / a.target).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text(if (a.earned) tr("Qo‘lga kiritildi ✓", "Получено ✓", "Earned ✓") else "${a.progress.coerceAtMost(a.target)} / ${a.target}",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            })
    }
}
