package com.medstudy.app

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusDirection

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

@Composable
fun ProfileScreen(language: String, completedCount: Int, savedCount: Int, onExit: () -> Unit, onSaved: () -> Unit = {},
    quizzes: List<Quiz> = emptyList(), decks: List<FlashDeck> = emptyList(), models: List<AnatomyModel> = emptyList(),
    clock: () -> Long = System::currentTimeMillis, subjects: List<SubjectRef> = emptyList(),
    resources: List<com.medstudy.app.data.ResourceItem> = emptyList(), completed: Set<String> = emptySet(),
    openQuiz: (id: String, mistakes: Boolean) -> Unit = { _, _ -> }, openNote: (NoteEntry) -> Unit = {}, openSubject: (Int) -> Unit = {},
    accountActions: AccountActions? = null, leaderboardRemote: LeaderboardRemote? = null) {
    val context = LocalContext.current
    val user = FirebaseAuth.getInstance().currentUser
    val profilePrefs = remember(user?.uid) { context.getSharedPreferences("medstudy_profile_${user?.uid ?: "guest"}", Context.MODE_PRIVATE) }
    var profileRevision by remember { mutableIntStateOf(0) }
    DisposableEffect(profilePrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> profileRevision++ }
        profilePrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { profilePrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val localName = remember(profileRevision) { profilePrefs.getString("name", "").orEmpty() }
    val localAvatar = remember(profileRevision) { profilePrefs.getString("avatar", "portrait_1").orEmpty() }
    val localUniversity = remember(profileRevision) { profilePrefs.getString("university", "").orEmpty() }
    val localCourse = remember(profileRevision) { profilePrefs.getString("course", "").orEmpty() }
    val today = studyDay(clock())
    // Signed-in students count from account creation; a guest from the first time this profile was opened.
    val since = remember(user?.uid) {
        user?.metadata?.creationTimestamp ?: profilePrefs.getLong("first_seen", 0L).takeIf { it > 0 }
            ?: clock().also { profilePrefs.edit().putLong("first_seen", it).apply() }
    }
    val kind = when {
        user == null -> AccountKind.GUEST
        user.providerData.any { it.providerId == "google.com" } -> AccountKind.GOOGLE
        else -> AccountKind.EMAIL
    }
    val stats = remember(user?.uid, completedCount, savedCount, quizzes, decks, models, today) {
        collectProfileStats(context, user?.uid, today, completedCount, savedCount, quizzes, decks, models)
    }
    val quizStore = remember(user?.uid) { QuizStore(context, user?.uid) }
    val goalStore = remember(user?.uid) { DailyGoalStore(context, user?.uid) }
    var goalRevision by remember { mutableIntStateOf(0) }
    var editGoal by remember { mutableStateOf(false) }
    val goal = remember(user?.uid, today, goalRevision) { goalStore.today(today) }
    val mistakes = remember(user?.uid, quizzes) { quizMistakes(quizzes, quizStore) }
    val notes = remember(user?.uid, resources) { allNotes(PdfMarkStore(context, user?.uid), resources) }
    val progress = remember(user?.uid, subjects, resources, completed, quizzes, decks) {
        subjectProgress(subjects, resources, completed, quizzes, decks, quizStore, FlashStore(context, user?.uid))
    }
    var section by rememberSaveable { mutableStateOf("main") }
    var confirmExit by remember { mutableStateOf(false) }
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    BackHandler(section != "main") { section = "main" }
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (section != "main") TextButton(onClick = { section = "main" }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null); Spacer(Modifier.width(8.dp)); Text(tr("Profilga qaytish", "К профилю", "Back to profile")) }
        when (section) {
            "main" -> {
                ProfileHeader(language,
                    name = localName.ifBlank { user?.displayName?.takeIf { it.isNotBlank() } ?: if (user == null) tr("Mehmon profili", "Гостевой профиль", "Guest profile") else user.email.orEmpty() },
                    email = user?.email, avatar = localAvatar, university = localUniversity, course = localCourse, kind = kind,
                    memberDays = (today - studyDay(since) + 1).toInt().coerceAtLeast(1), streak = stats.streak,
                    savedCount = savedCount, onSaved = onSaved, onEdit = { section = "edit" })
                if (user == null) {
                    Button(onClick = { confirmExit = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr("Hisobga kirish", "Войти в аккаунт", "Sign in")) }
                    Text(tr("Hisob bilan profilingiz bulutda saqlanadi.", "С аккаунтом профиль сохраняется в облаке.", "Sign in to keep your profile in the cloud."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DailyGoalCard(language, goal, action = tr("Sozlash", "Настроить", "Edit")) { editGoal = true }
                ProfileStatsGrid(language, stats)
                ProfileShortcuts(language, mistakes.sumOf { it.ids.size }, mistakes.size, notes.size, notes.map { it.path }.distinct().size,
                    openMistakes = { section = "mistakes" }, openNotes = { section = "notes" })
                Box(Modifier.testTag("profile_leaderboard")) {
                    ActionCard(tr("Kurs reytingi", "Рейтинг курса", "Course leaderboard"),
                        tr("Haftalik bellashuv kursdoshlar bilan", "Недельное соревнование с однокурсниками", "This week's race with your classmates"), Icons.Outlined.EmojiEvents) { section = "leaderboard" }
                }
                SubjectProgressList(language, progress, openSubject)
                StudyCalendar(language, stats.studyDays, today)
                AchievementsGrid(language, achievements(stats))
                if (user != null) Box(Modifier.testTag("profile_account")) {
                    ActionCard(tr("Hisob sozlamalari", "Настройки аккаунта", "Account settings"),
                        tr("Email tasdiqlash, parol, hisobni o‘chirish", "Подтверждение email, пароль, удаление аккаунта", "Email verification, password, delete account"),
                        Icons.Outlined.ManageAccounts) { section = "account" }
                }
                if (user != null) OutlinedButton(onClick = { confirmExit = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(tr("Tizimdan chiqish", "Выйти", "Sign out")) }
                SupportFooter(language)
            }
            "edit" -> ProfileEditor(language)
            "mistakes" -> MistakesSection(language, mistakes) { openQuiz(it, true) }
            "notes" -> NotesSection(language, notes, openNote)
            "leaderboard" -> LeaderboardScreen(language, user?.uid,
                localName.ifBlank { user?.displayName.orEmpty() }, localAvatar, localUniversity, localCourse,
                leaderboardRemote ?: remember { FirestoreLeaderboard() }, clock)
            "account" -> if (user != null) AccountSettingsScreen(language, accountActions ?: remember(user.uid) { FirebaseAccountActions(context) }, onExit)
        }
    }
    if (editGoal) DailyGoalDialog(language, goalStore) { editGoal = false; goalRevision++ }
    if (confirmExit) AlertDialog(onDismissRequest = { confirmExit = false }, title = { Text(tr("Davom etasizmi?", "Продолжить?", "Continue?")) },
        text = { Text(tr("Saqlangan materiallaringiz shu qurilmada qoladi.", "Сохранённые материалы останутся на устройстве.", "Your saved resources will remain on this device.")) },
        confirmButton = { TextButton(onClick = onExit) { Text(tr("Davom etish", "Продолжить", "Continue")) } },
        dismissButton = { TextButton(onClick = { confirmExit = false }) { Text(tr("Bekor qilish", "Отмена", "Cancel")) } })
}

@Composable
private fun SelectionRow(label: String, selected: Boolean, choose: () -> Unit) {
    Surface(onClick = choose, shape = MaterialTheme.shapes.small) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) { RadioButton(selected, onClick = null); Spacer(Modifier.width(12.dp)); Text(label) }
    }
}

@Composable
private fun ProfileEditor(language: String) {
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val user = FirebaseAuth.getInstance().currentUser
    val local = remember(user?.uid) { context.getSharedPreferences("medstudy_profile_${user?.uid ?: "guest"}", Context.MODE_PRIVATE) }
    val repo = remember { ProfileRepository() }
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(local.getString("name", "").orEmpty()) }
    var university by rememberSaveable { mutableStateOf(local.getString("university", "").orEmpty()) }
    var course by rememberSaveable { mutableStateOf(local.getString("course", "").orEmpty()) }
    var avatar by rememberSaveable { mutableStateOf(MedStudyAvatars.normalize(local.getString("avatar", "portrait_1").orEmpty())) }
    var busy by remember { mutableStateOf(user != null) }
    var message by remember { mutableStateOf("") }
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    fun cache(dirty: Boolean) { local.edit().putString("name", name.trim()).putString("university", university.trim()).putString("course", course.trim()).putString("avatar", avatar).putBoolean("dirty", dirty).apply() }
    fun offlineMessage() = tr("Qurilmadagi profil saqlandi. Bulutga ulanish uchun qayta urining.", "Локальный профиль сохранён. Повторите подключение к облаку.", "Local profile is saved. Retry to connect to the cloud.")
    LaunchedEffect(user?.uid) {
        if (user != null && !local.getBoolean("dirty", false)) {
            try {
                val profile = withTimeout(12_000) { repo.getProfile(user.uid) }
                if (profile != null) { name = profile.fullName; university = profile.university; course = profile.course; avatar = profile.avatarEmoji; cache(false) }
            } catch (_: kotlinx.coroutines.TimeoutCancellationException) { message = tr("Bulut mavjud emas. Mahalliy profilingizni tahrirlang.", "Облако недоступно. Редактируйте локальный профиль.", "Cloud unavailable. You can edit your local profile.") }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = tr("Bulut mavjud emas. Mahalliy profilingizni tahrirlang.", "Облако недоступно. Редактируйте локальный профиль.", "Cloud unavailable. You can edit your local profile.") }
            finally { busy = false }
        } else busy = false
    }
    Text(tr("Shaxsiy ma’lumotlar", "Личные данные", "Personal information"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    Text(tr("Avatarni tanlang · yon tomonga suring", "Выберите аватар · листайте в сторону", "Choose an avatar · swipe to explore"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(MedStudyAvatars.options) { emoji -> FilterChip(avatar == emoji, onClick = { avatar = emoji }, enabled = !busy, label = { androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(MedStudyAvatars.drawable(emoji)), contentDescription = tr("Avatar", "Аватар", "Avatar"), modifier = Modifier.size(64.dp)) }) } }
    OutlinedTextField(name, { name = it.take(100) }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }), label = { Text(tr("Ism va familiya", "Имя и фамилия", "Full name")) })
    OutlinedTextField(university, { university = it.take(180) }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }), label = { Text(tr("Universitet", "Университет", "University")) })
    OutlinedTextField(course, { course = it.take(30) }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }), label = { Text(tr("Kurs", "Курс", "Year")) })
    Button(enabled = !busy && name.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), onClick = {
        focus.clearFocus()
        cache(user != null)
        if (user == null) message = tr("Profil qurilmada saqlandi.", "Профиль сохранён на устройстве.", "Profile saved on this device.")
        else scope.launch {
            busy = true
            try { withTimeout(15_000) { repo.saveProfile(user.uid, UserProfile(name.trim(), university.trim(), course.trim(), avatar)) }
                cache(false); message = tr("Profil qurilmada va bulutda saqlandi.", "Профиль сохранён на устройстве и в облаке.", "Profile saved locally and in the cloud.")
            } catch (_: kotlinx.coroutines.TimeoutCancellationException) { message = offlineMessage() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = offlineMessage() }
            finally { busy = false }
        }
    }) { Text(tr("Profilni saqlash", "Сохранить профиль", "Save profile")) }
    if (message.isNotEmpty()) StudyFeedback(message)
}

