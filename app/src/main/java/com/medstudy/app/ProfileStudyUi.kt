package com.medstudy.app

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val borderColor @Composable get() = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f)

/** Today's goal as a ring with the two counters; used on the profile and on the home page. */
@Composable
internal fun DailyGoalCard(language: String, goal: DailyGoal, modifier: Modifier = Modifier, action: String? = null, onClick: () -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth().testTag("daily_goal").semantics { stateDescription = if (goal.done) "done" else "open" },
        shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { 1f }, modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceVariant, strokeWidth = 7.dp)
                CircularProgressIndicator(progress = { goal.fraction }, modifier = Modifier.fillMaxSize(), strokeWidth = 7.dp, strokeCap = StrokeCap.Round,
                    color = if (goal.done) Color(0xFF2FA36B) else MaterialTheme.colorScheme.primary, trackColor = Color.Transparent)
                if (goal.done) Icon(Icons.Outlined.Check, null, tint = Color(0xFF2FA36B))
                else Text("${(goal.fraction * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(if (goal.done) tr("Bugungi maqsad bajarildi! 🎉", "Цель на сегодня выполнена! 🎉", "Today's goal is done! 🎉") else tr("Bugungi maqsad", "Цель на сегодня", "Today's goal"),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (!goal.active) Text(tr("Maqsad o‘chirilgan · bosib sozlang", "Цель выключена · нажмите, чтобы настроить", "Goal is off · tap to set one"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (goal.cardTarget > 0) Text("🃏 " + tr("${goal.cards.coerceAtMost(goal.cardTarget)} / ${goal.cardTarget} karta", "Карточки: ${goal.cards.coerceAtMost(goal.cardTarget)} / ${goal.cardTarget}",
                    "${goal.cards.coerceAtMost(goal.cardTarget)} / ${goal.cardTarget} cards"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("goal_cards"))
                if (goal.quizTarget > 0) Text("📝 " + tr("${goal.quizzes.coerceAtMost(goal.quizTarget)} / ${goal.quizTarget} test", "Тесты: ${goal.quizzes.coerceAtMost(goal.quizTarget)} / ${goal.quizTarget}",
                    "${goal.quizzes.coerceAtMost(goal.quizTarget)} / ${goal.quizTarget} quizzes"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("goal_quizzes"))
            }
            if (action != null) Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Sets the daily targets with steppers; 0 turns a part off. */
@Composable
internal fun DailyGoalDialog(language: String, store: DailyGoalStore, dismiss: () -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    var cards by remember { mutableIntStateOf(store.cardTarget) }
    var quizzes by remember { mutableIntStateOf(store.quizTarget) }
    AlertDialog(onDismissRequest = dismiss, icon = { Icon(Icons.Outlined.Flag, null) },
        title = { Text(tr("Kunlik maqsad", "Цель на день", "Daily goal")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.testTag("goal_dialog")) {
                Text(tr("Har kuni nechta karta va test? 0 — shu qismni o‘chiradi.", "Сколько карточек и тестов в день? 0 — отключить.", "How many cards and quizzes a day? 0 turns a part off."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                GoalStepper(tr("Lotin kartalari", "Латинские карточки", "Latin cards"), cards, 5, DailyGoalStore.MAX_CARD_GOAL, "goal_cards_value") { cards = it }
                GoalStepper(tr("Testlar", "Тесты", "Quizzes"), quizzes, 1, DailyGoalStore.MAX_QUIZ_GOAL, "goal_quizzes_value") { quizzes = it }
            }
        },
        confirmButton = { TextButton(onClick = { store.setTargets(cards, quizzes); dismiss() }, modifier = Modifier.testTag("goal_save")) { Text(tr("Saqlash", "Сохранить", "Save")) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(tr("Bekor qilish", "Отмена", "Cancel")) } })
}

@Composable
private fun GoalStepper(label: String, value: Int, step: Int, max: Int, tag: String, change: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        FilledTonalIconButton(onClick = { change((value - step).coerceAtLeast(0)) }, enabled = value > 0) { Icon(Icons.Outlined.Remove, "−") }
        Text("$value", Modifier.widthIn(min = 40.dp).testTag(tag), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        FilledTonalIconButton(onClick = { change((value + step).coerceAtMost(max)) }, enabled = value < max) { Icon(Icons.Outlined.Add, "+") }
    }
}

/** Two tiles under the stats: "my mistakes" and "my notes". */
@Composable
internal fun ProfileShortcuts(language: String, mistakes: Int, mistakeQuizzes: Int, notes: Int, notedLessons: Int, openMistakes: () -> Unit, openNotes: () -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ShortcutTile(Icons.Outlined.Replay, Color(0xFFE5534B), tr("Xatolarim", "Мои ошибки", "My mistakes"),
            if (mistakes == 0) tr("Xato yo‘q 👏", "Ошибок нет 👏", "No mistakes 👏") else tr("$mistakes savol · $mistakeQuizzes test", "$mistakes вопр. · тестов: $mistakeQuizzes", "$mistakes questions · $mistakeQuizzes quizzes"),
            Modifier.weight(1f).fillMaxHeight().testTag("profile_mistakes"), openMistakes)
        ShortcutTile(Icons.Outlined.EditNote, Color(0xFFE0A21B), tr("Izohlarim", "Мои заметки", "My notes"),
            if (notes == 0) tr("Hali belgi yo‘q", "Выделений пока нет", "No highlights yet") else tr("$notes belgi · $notedLessons dars", "$notes выдел. · уроков: $notedLessons", "$notes highlights · $notedLessons lessons"),
            Modifier.weight(1f).fillMaxHeight().testTag("profile_notes"), openNotes)
    }
}

@Composable
private fun ShortcutTile(icon: ImageVector, tint: Color, title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One bar per subject; tapping a subject opens it. */
@Composable
internal fun SubjectProgressList(language: String, list: List<SubjectProgress>, open: (Int) -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    if (list.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr("Fanlar bo‘yicha", "По предметам", "By subject"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)) {
            Column(Modifier.padding(vertical = 6.dp)) {
                list.forEachIndexed { i, p ->
                    if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = borderColor)
                    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickableRow { open(p.subject.id) }.padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("subject_progress_${p.subject.id}"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(p.subject.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${p.percent}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(progress = { p.percent / 100f }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)), strokeCap = StrokeCap.Round)
                        Text(listOfNotNull(
                            if (p.lessons > 0) tr("📖 ${p.read}/${p.lessons} dars", "📖 уроки ${p.read}/${p.lessons}", "📖 ${p.read}/${p.lessons} lessons") else null,
                            if (p.quizzes > 0) tr("📝 test ${p.quizScore}%", "📝 тесты ${p.quizScore}%", "📝 quizzes ${p.quizScore}%") else null,
                            if (p.cards > 0) tr("🃏 ${p.cardsLearned}/${p.cards} atama", "🃏 термины ${p.cardsLearned}/${p.cards}", "🃏 ${p.cardsLearned}/${p.cards} terms") else null,
                        ).joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private fun Modifier.clickableRow(onClick: () -> Unit) = this.clickable(onClick = onClick)

/** "My mistakes": every quiz with wrong answers, each opening straight into a mistakes review. */
@Composable
internal fun MistakesSection(language: String, list: List<QuizMistakes>, open: (String) -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    Text(tr("Xatolarim ustida ishlash", "Работа над моими ошибками", "Work on my mistakes"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Text(tr("Testlarda xato javob bergan savollaringiz. To‘g‘ri javob bersangiz, savol ro‘yxatdan chiqadi. Bu mashq eng yaxshi natijaga ta’sir qilmaydi.",
        "Вопросы, на которые вы ответили неверно. После верного ответа вопрос уходит из списка. Это не влияет на лучший результат.",
        "Questions you got wrong. Answer one correctly and it leaves the list. This practice does not change your best score."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (list.isEmpty()) StudyEmptyState(Icons.Outlined.TaskAlt, tr("Xatolar yo‘q", "Ошибок нет", "No mistakes"),
        tr("Test yechganingizda xato qilingan savollar shu yerga yig‘iladi.", "Здесь соберутся вопросы, в которых вы ошиблись.", "Questions you miss in quizzes will collect here."))
    list.forEach { m ->
        Box(Modifier.testTag("mistakes_${m.quiz.id}")) {
            ActionCard(m.quiz.title.text(language), tr("${m.ids.size} ta savol · takrorlash", "Вопросов: ${m.ids.size} · повторить", "${m.ids.size} questions · practise"), Icons.Outlined.Replay) { open(m.quiz.id) }
        }
    }
}

/** "My notes": every highlight across PDFs, grouped by lesson; tapping one opens the PDF at that page. */
@Composable
internal fun NotesSection(language: String, notes: List<NoteEntry>, open: (NoteEntry) -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val context = LocalContext.current
    // Excerpts come from text layers already on the phone; nothing is downloaded here.
    val excerpts = remember(notes) {
        notes.map { it.path }.distinct().associateWith { PdfTextLayers.cached(context, it) }
    }
    Text(tr("Mening izohlarim", "Мои заметки", "My notes"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    if (notes.isEmpty()) StudyEmptyState(Icons.Outlined.EditNote, tr("Hali belgi yo‘q", "Выделений пока нет", "No highlights yet"),
        tr("PDF’da so‘zni bosib turing va belgilang yoki izoh yozing — hammasi shu yerda to‘planadi.", "Нажмите и удерживайте слово в PDF, чтобы выделить или добавить заметку — всё соберётся здесь.",
            "Long-press a word in a PDF to highlight it or add a note — they all collect here."))
    notes.groupBy { it.path }.forEach { (path, group) ->
        val first = group.first()
        val lessonTitle = first.lesson?.let { localized(language, it.titleUz, it.titleRu, it.titleEn).ifBlank { it.titleUz } } ?: path.substringAfterLast('/')
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Text(lessonTitle, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            first.language?.let { Text(it, Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall) }
        }
        group.forEach { n ->
            val excerpt = excerpts[path]?.getOrNull(n.mark.page)?.let { pageText(it, n.mark.start, n.mark.end) }
            Surface(onClick = { open(n) }, enabled = n.lesson != null, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, borderColor), modifier = Modifier.fillMaxWidth().testTag("note_${n.mark.id}")) {
                Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(Modifier.width(6.dp).fillMaxHeight().background(Color(n.mark.color)))
                    Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr("${n.mark.page + 1}-bet", "Стр. ${n.mark.page + 1}", "Page ${n.mark.page + 1}"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (excerpt != null) Text("“$excerpt”", style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        if (n.mark.note.isNotBlank()) Text("✎ " + n.mark.note, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        if (excerpt == null && n.mark.note.isBlank()) Text(tr("Belgilangan joy", "Выделенный фрагмент", "Highlighted passage"), style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(Icons.AutoMirrored.Outlined.NavigateNext, null, Modifier.align(Alignment.CenterVertically).padding(end = 8.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** A single small line at the bottom of the profile; the help text and contact live in a dialog. */
@Composable
internal fun SupportFooter(language: String) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        TextButton(onClick = { open = true }, modifier = Modifier.testTag("profile_support")) {
            Icon(Icons.AutoMirrored.Outlined.HelpOutline, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
            Text(tr("Yordam", "Помощь", "Help") + " · MedStudy ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelLarge)
        }
    }
    if (open) AlertDialog(onDismissRequest = { open = false }, icon = { Icon(Icons.AutoMirrored.Outlined.HelpOutline, null) },
        title = { Text("MedStudy ${BuildConfig.VERSION_NAME}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("support_dialog")) {
                Text(tr("Tibbiyot talabalari uchun fanlar, testlar, lotin kartalari va 3D anatomiya.", "Предметы, тесты, латинские карточки и 3D-анатомия для студентов-медиков.",
                    "Subjects, quizzes, Latin cards and 3D anatomy for medical students."))
                Text(tr("Progressingiz har bir hisob uchun alohida saqlanadi va telefon zaxirasi bilan yangi telefonga o‘tadi.", "Прогресс хранится отдельно для каждого аккаунта и переносится на новый телефон через резервную копию.",
                    "Progress is kept per account and moves to a new phone with the phone backup."), style = MaterialTheme.typography.bodySmall)
                Text("abbos.normurodov967@gmail.com", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        },
        confirmButton = { TextButton(onClick = {
            try { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:abbos.normurodov967@gmail.com")).putExtra(Intent.EXTRA_SUBJECT, "MedStudy ${BuildConfig.VERSION_NAME} — yordam")) }
            catch (_: android.content.ActivityNotFoundException) { Toast.makeText(context, "abbos.normurodov967@gmail.com", Toast.LENGTH_LONG).show() }
        }) { Icon(Icons.Outlined.MailOutline, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Email yozish", "Написать", "Email us")) } },
        dismissButton = { TextButton(onClick = { open = false }) { Text(tr("Yopish", "Закрыть", "Close")) } })
}
