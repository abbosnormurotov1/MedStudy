package com.medstudy.app

import android.os.Bundle
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.auth.FirebaseAuth
import com.medstudy.app.data.*
import kotlinx.coroutines.CancellationException

fun localized(language: String, uz: String, ru: String, en: String): String = when (language) { "RU" -> ru; "EN" -> en; else -> uz }
private fun translated(language: String, uz: String, ru: String, en: String) = localized(language, uz, ru, en).ifBlank { uz }
private fun ResourceItem.isSample() = studyResources.any { it.title == titleUz && it.summary == contentUz }
private fun ResourceItem.title(language: String) = translated(language, titleUz, titleRu, titleEn)
private fun ResourceItem.subject(language: String) = translated(language, subjectUz, subjectRu, subjectEn)
private fun SubjectEntity.title(language: String) = translated(language, titleUz, titleRu, titleEn)
private fun TopicEntity.title(language: String) = translated(language, titleUz, titleRu, titleEn)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MedStudyApp(MedStudyDatabase.getDatabase(applicationContext)) }
    }
}

@Composable
private fun MedStudyApp(database: MedStudyDatabase) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("medstudy_settings", android.content.Context.MODE_PRIVATE) }
    var language by rememberSaveable { mutableStateOf(prefs.getString("language", "UZ") ?: "UZ") }
    var theme by rememberSaveable { mutableStateOf(prefs.getString("theme", "SYSTEM") ?: "SYSTEM") }
    val dark = when (theme) { "DARK" -> true; "LIGHT" -> false; else -> isSystemInDarkTheme() }
    SideEffect {
        val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        (context as? ComponentActivity)?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
    val auth = remember { FirebaseAuth.getInstance() }
    var user by remember { mutableStateOf(auth.currentUser) }
    var guest by remember { mutableStateOf(prefs.getBoolean("continue_as_guest", false)) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { user = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    // Signed-in progress follows the account to the cloud; downloaded data redraws the study screens.
    DisposableEffect(user?.uid) {
        user?.uid?.let { CloudSync.start(context, it) }
        onDispose { CloudSync.stop() }
    }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event -> if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) CloudSync.flush() }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    val syncRevision by CloudSync.revision.collectAsState()
    var introduced by remember { mutableStateOf(prefs.getBoolean("onboarding_complete", user != null || prefs.contains("continue_as_guest"))) }
    MedStudyTheme(theme) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!introduced) OnboardingScreen(language, { language = it; prefs.edit().putString("language", it).apply() }) {
                introduced = true; prefs.edit().putBoolean("onboarding_complete", true).apply()
            }
            else if (user == null && !guest) AuthScreen(
                language = language, changeLanguage = { language = it; prefs.edit().putString("language", it).apply() },
                onAuthenticated = { guest = false; prefs.edit().putBoolean("continue_as_guest", false).apply(); user = auth.currentUser },
                onGuest = { guest = true; prefs.edit().putBoolean("continue_as_guest", true).apply() })
            else key(user?.uid ?: "guest", syncRevision) {
                StudyShell(database, language, { language = it; prefs.edit().putString("language", it).apply() },
                    theme, { theme = it; prefs.edit().putString("theme", it).apply() }, user?.uid) {
                    prefs.edit().putBoolean("continue_as_guest", false).apply(); guest = false; auth.signOut()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun StudyShell(database: MedStudyDatabase, language: String, changeLanguage: (String) -> Unit,
    theme: String, changeTheme: (String) -> Unit, accountId: String?, exit: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val settings = context.getSharedPreferences("medstudy_settings", android.content.Context.MODE_PRIVATE)
        if (settings.getBoolean("study_reminders", false)) StudyReminderScheduler.schedule(context)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { LessonDownloads.pruneRetired(context) }
    }
    val dao = remember(database) { database.medicalDao() }
    val allSubjects by remember(dao) { dao.getAllSubjects() }.collectAsStateWithLifecycle(emptyList())
    val allResources by remember(dao) { dao.observeResources() }.collectAsStateWithLifecycle(emptyList())
    // Lessons not yet made in the interface language (e.g. an Uzbek-only video) are not listed anywhere.
    val resources = remember(allResources, language) { allResources.filter { lessonAvailable(it.assetPath, language) } }
    var initialized by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(database, retry) {
        failure = false
        try { initializeDatabase(database); initialized = true }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { failure = true }
    }
    val store = remember(accountId) { StudyStore(context, accountId) }
    var saved by remember { mutableStateOf(store.saved()) }
    var completed by remember { mutableStateOf(store.completed()) }
    var lastRead by remember { mutableIntStateOf(store.lastRead()) }
    var tab by rememberSaveable { mutableStateOf("home") }
    var section by rememberSaveable { mutableStateOf("") }
    var subjectId by rememberSaveable { mutableIntStateOf(-1) }
    var bookLanguageCode by rememberSaveable(tab, subjectId) { mutableStateOf("") }
    val bookLanguage = BookLanguage.from(bookLanguageCode)
    var topicId by rememberSaveable { mutableIntStateOf(-1) }
    var readerId by rememberSaveable { mutableIntStateOf(-1) }
    var quizId by rememberSaveable { mutableStateOf("") }
    var quizMistakes by rememberSaveable { mutableStateOf(false) }   // opened from the profile's "my mistakes"
    var readerPdfPath by rememberSaveable { mutableStateOf("") }     // a note's PDF edition, when it differs from the interface language
    var quizRunning by remember { mutableStateOf(false) }
    var flashDeckId by rememberSaveable { mutableStateOf("") }
    var flashRunning by remember { mutableStateOf(false) }
    val deckCatalog = rememberHostedList(DeckCatalog)
    val flashStore = remember(accountId) { FlashStore(context, accountId) }
    var gameKey by rememberSaveable { mutableStateOf("") }  // "<game>:<deck id>" while a game is open
    var gameRunning by remember { mutableStateOf(false) }
    val gameStore = remember(accountId) { GameStore(context, accountId) }
    var model3dId by rememberSaveable { mutableStateOf("") }
    val anatomyCatalog = rememberHostedList(AnatomyCatalog)
    LaunchedEffect(anatomyCatalog.items) { if (anatomyCatalog.items.isNotEmpty()) AnatomyKnownHashes.current = anatomyCatalog.items.map { it.sha256 }.toSet() }
    val anatomyStore = remember(accountId) { AnatomyStore(context, accountId) }
    var askQuizExit by remember { mutableStateOf(false) }
    val quizCatalog = rememberQuizCatalog()
    val quizStore = remember(accountId) { QuizStore(context, accountId) }
    val quiz = quizCatalog.quizzes.find { it.id == quizId }
    var query by rememberSaveable(tab, section, subjectId, topicId) { mutableStateOf("") }
    val topics by remember(subjectId) { dao.getTopicsBySubject(subjectId) }.collectAsStateWithLifecycle(emptyList())
    val subject = allSubjects.find { it.id == subjectId }
    val currentTopic = topics.find { it.id == topicId }
    val reader = resources.find { it.id == readerId }
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    fun open(item: ResourceItem, pdfPath: String = "") { readerPdfPath = pdfPath; readerId = item.id; store.open(item.id); lastRead = item.id }
    fun back() { when { readerId != -1 -> readerId = -1; quizId.isNotEmpty() -> if (quizRunning) askQuizExit = true else { quizId = ""; quizMistakes = false }; flashDeckId.isNotEmpty() -> flashDeckId = ""; gameKey.isNotEmpty() -> gameKey = ""; model3dId.isNotEmpty() -> model3dId = ""; topicId != -1 -> topicId = currentTopic?.parentId ?: -1; bookLanguage != null -> bookLanguageCode = ""; subjectId != -1 -> subjectId = -1; section.isNotEmpty() -> section = ""; else -> tab = "home" } }
    val canGoBack = readerId != -1 || quizId.isNotEmpty() || flashDeckId.isNotEmpty() || gameKey.isNotEmpty() || model3dId.isNotEmpty() || subjectId != -1 || section.isNotEmpty() || tab != "home"
    BackHandler(canGoBack) { back() }
    if (askQuizExit) QuizExitDialog(language, { askQuizExit = false }) { askQuizExit = false; quizRunning = false; quizId = ""; quizMistakes = false }
    val title = when {
        readerId != -1 -> when (reader?.materialType) {
            "VIDEO" -> tr("Videodars", "Видеолекция", "Video lesson")
            "PDF" -> tr("PDF qo‘llanma", "PDF-конспект", "PDF notes")
            else -> tr("O‘qish", "Чтение", "Reader")
        }
        quizId.isNotEmpty() -> tr("Test", "Тест", "Quiz")
        flashDeckId.isNotEmpty() || section == "flash" -> tr("Flesh-kartalar", "Карточки", "Flashcards")
        gameKey.isNotEmpty() || section == "games" -> tr("Mini o‘yinlar", "Мини-игры", "Mini games")
        model3dId.isNotEmpty() -> anatomyCatalog.items.find { it.id == model3dId }?.title?.text(language) ?: tr("3D anatomiya", "3D-анатомия", "3D anatomy")
        section == "atlas3d" -> tr("3D anatomiya", "3D-анатомия", "3D anatomy")
        tab == "library" && subject != null && bookLanguage != null -> bookLanguage.title(language)
        currentTopic != null -> currentTopic.title(language)
        subject != null -> subject.title(language)
        section == "subjects" -> tr("Fanlar", "Предметы", "Subjects")
        section == "saved" -> tr("Saqlanganlar", "Закладки", "Saved resources")
        section == "latin" -> tr("Lotin lug‘ati", "Латинский словарь", "Latin dictionary")
        section == "quiz" -> tr("Testlar", "Тесты", "Quizzes")
        tab == "library" -> tr("Kutubxona", "Библиотека", "Library")
        tab == "downloads" -> tr("Yuklanganlar", "Загрузки", "Downloads")
        tab == "settings" -> tr("Sozlamalar", "Настройки", "Settings")
        tab == "profile" -> tr("Mening profilim", "Мой профиль", "My profile")
        else -> "MedStudy"
    }
    Scaffold(containerColor = MaterialTheme.colorScheme.background,
        topBar = { Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) { TopAppBar(modifier = Modifier.widthIn(max = 840.dp), title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
            navigationIcon = { if (readerId != -1 || quizId.isNotEmpty() || flashDeckId.isNotEmpty() || gameKey.isNotEmpty() || model3dId.isNotEmpty() || subjectId != -1 || section.isNotEmpty()) IconButton(onClick = { back() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, tr("Orqaga", "Назад", "Back")) } },
            actions = { if (reader != null) IconButton(onClick = { saved = store.toggleSaved(reader.id) }) {
                Icon(if (reader.id.toString() in saved) Icons.Outlined.BookmarkAdded else Icons.Outlined.BookmarkBorder, tr("Saqlash", "Сохранить", "Save"))
            } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)) } },
        bottomBar = { if (readerId == -1 && model3dId.isEmpty() && !quizRunning && !flashRunning && !gameRunning && !WindowInsets.isImeVisible) Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface), horizontalAlignment = Alignment.CenterHorizontally) { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f)); NavigationBar(modifier = Modifier.widthIn(max = 680.dp),containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            listOf(
                Triple("profile", Icons.Outlined.PersonOutline, tr("Profil", "Профиль", "Profile")),
                Triple("library", Icons.AutoMirrored.Outlined.MenuBook, tr("Kutubxona", "Библиотека", "Library")),
                Triple("home", Icons.Outlined.Home, tr("Bosh sahifa", "Главная", "Home")),
                Triple("downloads", Icons.Outlined.Download, tr("Yuklanganlar", "Загрузки", "Downloads")),
                Triple("settings", Icons.Outlined.Settings, tr("Sozlamalar", "Настройки", "Settings"))).forEach { (id, icon, label) ->
                NavigationBarItem(modifier = Modifier.testTag("nav_$id").semantics { contentDescription = label }, selected = tab == id, onClick = { tab = id; section = ""; subjectId = -1; topicId = -1; quizId = ""; quizMistakes = false; flashDeckId = ""; gameKey = ""; model3dId = "" },
                    icon = { Icon(icon, null, Modifier.size(26.dp)) },
                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall) },
                    alwaysShowLabel = true)
            }
        } } }
    ) { padding ->
        val entrance = remember { Animatable(1f) }
        LaunchedEffect(tab, section, subjectId, topicId) { entrance.snapTo(.55f); entrance.animateTo(1f, tween(180)) }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = if (readerId != -1) 1200.dp else 840.dp).fillMaxSize().graphicsLayer { alpha = entrance.value }) {
        if (!initialized) Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            if (failure) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("Ma’lumotlarni ochib bo‘lmadi", "Не удалось открыть данные", "Could not open library"))
                Button(onClick = { retry++ }) { Text(tr("Qayta urinish", "Повторить", "Retry")) }
            } else CircularProgressIndicator()
        } else if (readerId != -1) {
            if (reader == null) Box(Modifier.padding(padding).padding(24.dp)) { EmptyMessage(tr("Material topilmadi", "Материал не найден", "Resource not found"), tr("Orqaga qayting.", "Вернитесь назад.", "Please go back.")) }
            else key(reader.id) {
                if (reader.materialType == "TEXT") ReaderScreen(reader, language, reader.id.toString() in completed, Modifier.padding(padding)) { completed = store.complete(reader.id) }
                else MediaLessonScreen(reader, language, accountId, reader.id.toString() in completed, Modifier.padding(padding), close = { readerId = -1 }, pdfPath = readerPdfPath.ifEmpty { null }) { completed = store.complete(reader.id); flashStore.markStudied(studyDay(System.currentTimeMillis())) }
            }
        } else if (quizId.isNotEmpty()) {
            if (quiz == null) Box(Modifier.padding(padding).padding(24.dp)) { EmptyMessage(tr("Test topilmadi", "Тест не найден", "Quiz not found"), tr("Orqaga qayting.", "Вернитесь назад.", "Please go back.")) }
            else QuizScreen(quiz, language, quizStore, Modifier.padding(padding), onRunningChange = { quizRunning = it },
                onFinished = { flashStore.markStudied(studyDay(System.currentTimeMillis())) }, startMistakes = quizMistakes) { quizId = ""; quizMistakes = false }
        } else if (section == "quiz") {
            QuizListScreen(quizCatalog, language, quizStore, { uz -> allSubjects.find { it.titleUz == uz }?.title(language) ?: uz }, Modifier.padding(padding)) { quizId = it.id }
        } else if (tab == "downloads") {
            DownloadsScreen(resources, language, Modifier.padding(padding), ::open)
        } else if (flashDeckId.isNotEmpty()) {
            FlashcardDeckScreen(flashDeckId, deckCatalog.items, language, flashStore, Modifier.padding(padding), onRunningChange = { flashRunning = it }) { flashDeckId = "" }
        } else if (gameKey.isNotEmpty()) {
            val game = MiniGame.entries.first { gameKey.startsWith(it.id + ":") }
            key(gameKey) { MiniGameScreen(game, gameKey.substringAfter(':'), deckCatalog.items, language, gameStore, flashStore, Modifier.padding(padding),
                onRunningChange = { gameRunning = it }) { gameKey = "" } }
        } else if (model3dId.isNotEmpty()) {
            val model = anatomyCatalog.items.find { it.id == model3dId }
            if (model == null) Box(Modifier.padding(padding).padding(24.dp)) { EmptyMessage(tr("Model topilmadi", "Модель не найдена", "Model not found"), tr("Orqaga qayting.", "Вернитесь назад.", "Please go back.")) }
            else key(model.id) { Anatomy3DScreen(model, language, anatomyStore, flashStore, Modifier.padding(padding)) }
        } else if (section == "atlas3d") {
            Anatomy3DListScreen(anatomyCatalog, language, anatomyStore, { uz -> allSubjects.find { it.titleUz == uz }?.title(language) ?: uz }, Modifier.padding(padding)) { model3dId = it }
        } else if (section == "games") {
            MiniGamesScreen(deckCatalog, language, gameStore, Modifier.padding(padding)) { game, deck -> gameKey = "${game.id}:$deck" }
        } else if (section == "flash") {
            FlashcardListScreen(deckCatalog, language, flashStore, { uz -> allSubjects.find { it.titleUz == uz }?.title(language) ?: uz }, Modifier.padding(padding)) { flashDeckId = it }
        } else if (section == "latin") {
            OnlineDictionaryScreen(language, Modifier.padding(padding), openFlashcards = { section = "flash" })
        } else if (tab == "settings") {
            SettingsScreen(language, changeLanguage, theme, changeTheme, Modifier.padding(padding))
        } else if (tab == "profile") {
            Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())) {
                ProfileScreen(language,
                    completedCount = resources.count { it.id.toString() in completed }, savedCount = resources.count { it.id.toString() in saved }, onExit = exit, onSaved = { tab = "home"; section = "saved" },
                    quizzes = quizCatalog.quizzes, decks = deckCatalog.items, models = anatomyCatalog.items,
                    subjects = allSubjects.map { SubjectRef(it.id, it.titleUz, it.title(language)) }, resources = resources, completed = completed,
                    openQuiz = { id, mistakes -> quizMistakes = mistakes; quizId = id },
                    openNote = { n -> n.lesson?.let { r ->
                        // Open the PDF edition the note was made in, scrolled to its page.
                        MediaProgressStore(context, accountId).savePdfPosition(n.path, n.mark.page, 0)
                        open(r, n.path)
                    } },
                    openSubject = { id -> tab = "home"; section = "subjects"; topicId = -1; subjectId = id })
            }
        } else key(tab, section, subjectId, topicId) {
            LazyColumn(Modifier.fillMaxSize().padding(padding).testTag("resource_list"), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when {
                    section == "saved" -> {
                        item { SectionHeading(tr("Saqlangan materiallar", "Сохранённые материалы", "Saved materials"), tr("Kerakli darslar bir joyda", "Нужные уроки в одном месте", "Your bookmarked lessons, together")) }
                        item { SearchBox(query, { query = it }, tr("Saqlanganlarni qidirish", "Поиск закладок", "Search saved materials"), language) }
                        val bookmarks = resources.filter { it.id.toString() in saved && normalizedSearch(it.title(language)).contains(normalizedSearch(query)) }
                        if (bookmarks.isEmpty()) item { EmptyMessage(tr("Material topilmadi", "Материалы не найдены", "No materials found"), tr("Darsdagi xatcho‘p belgisini bosing yoki qidiruvni o‘zgartiring.", "Нажмите значок закладки в уроке или измените поиск.", "Bookmark a lesson or try another search.")) }
                        items(bookmarks, key = { it.id }) { r -> ResourceCard(r, language, true, { saved = store.toggleSaved(r.id) }) { open(r) } }
                    }
                    tab == "library" && subject != null -> {
                        if (bookLanguage == null) {
                            item { SectionHeading(subject.title(language), tr("Kitob tilini tanlang", "Выберите язык книг", "Choose a book language")) }
                            items(BookLanguage.entries, key = { it.code }) { choice ->
                                val count = libraryBooks(resources, choice).count { it.subjectId == subject.id }
                                ActionCard(choice.title(language), tr("$count kitob", "Книг: $count", "$count books"), Icons.AutoMirrored.Outlined.MenuBook) { bookLanguageCode = choice.code }
                            }
                        } else {
                            item { SectionHeading(bookLanguage.title(language), subject.title(language)) }
                            val books = libraryBooks(resources, bookLanguage).filter { it.subjectId == subject.id }
                            if (books.isEmpty()) item { EmptyMessage(tr("Kitoblar hali joylanmagan", "Книги ещё не добавлены", "No books added yet"),
                                tr("Bu til bo‘limiga muallif taqdim etgan kitoblar joylanadi.", "Здесь появятся книги на выбранном языке, предоставленные автором.", "Author-supplied books in this language will appear here.")) }
                            items(books, key = { it.id }) { r -> ResourceCard(r, language, r.id.toString() in saved, { saved = store.toggleSaved(r.id) }) { open(r) } }
                        }
                    }
                    subject != null -> {
                        item { SectionHeading(currentTopic?.title(language) ?: subject.title(language), tr("Mavzuni tanlang", "Выберите тему", "Choose a topic")) }
                        val children = topics.filter { it.parentId == if (topicId == -1) null else topicId }
                        val topicResources = resources.filter { it.topicId == topicId }
                        val topicQuizzes = quizCatalog.quizzes.filter { it.subjectUz == subject.titleUz && it.topicUz == (currentTopic?.titleUz ?: "") }
                        val subjectRootModels = anatomyCatalog.items.filter { it.subjectUz == subject.titleUz && it.topicUz == (currentTopic?.titleUz ?: "") }
                        // Whole-body and system models are one tidy entry at the subject root; it opens the grouped 3D list.
                        val systemModels = if (currentTopic == null) subjectRootModels.filter { it.group.isNotEmpty() } else emptyList()
                        val topicModels = subjectRootModels - systemModels.toSet()
                        if (systemModels.isNotEmpty()) item(key = "systems3d") { Box(Modifier.testTag("library_atlas3d")) {
                            ActionCard(tr("3D atlas: tana tizimlari", "3D-атлас: системы тела", "3D atlas: body systems"),
                                tr("${systemModels.size} ta model — butun tana va har bir tizim", "Моделей: ${systemModels.size} — всё тело и каждая система",
                                    "${systemModels.size} models — whole body and each system"), Icons.Outlined.ViewInAr) { section = "atlas3d" } } }
                        if (children.isEmpty() && topicResources.isEmpty() && topicQuizzes.isEmpty() && topicModels.isEmpty() && systemModels.isEmpty()) item {
                            EmptyMessage(tr("Manba hali joylanmagan", "Материал ещё не добавлен", "Resource not added yet"),
                                tr("Bu bo‘lim uchun o‘quv manbasi keyinroq joylanadi.", "Учебный материал для этого раздела будет добавлен позже.", "Learning resources for this section will be added later."))
                        }
                        items(children, key = { "topic_${it.id}" }) { t ->
                            val sectionCount = topics.count { it.parentId == t.id }
                            val resourceCount = resources.count { it.topicId == t.id }
                            val subtitle = when {
                                sectionCount > 0 -> tr("$sectionCount bo‘lim", "Разделов: $sectionCount", "$sectionCount sections")
                                resourceCount > 0 -> tr("$resourceCount material", "Материалов: $resourceCount", "$resourceCount resources")
                                else -> tr("Manbalar kutilmoqda", "Ожидаются материалы", "Resources coming soon")
                            }
                            ActionCard(t.title(language), subtitle, Icons.AutoMirrored.Outlined.MenuBook) { topicId = t.id }
                        }
                        items(topicResources, key = { "resource_${it.id}" }) { r ->
                            ResourceCard(r, language, r.id.toString() in saved, { saved = store.toggleSaved(r.id) }) { open(r) }
                        }
                        // Read first, then test: a topic's quiz follows its materials.
                        items(topicQuizzes, key = { "quiz_${it.id}" }) { q -> QuizCard(q, language, quizStore) { quizId = q.id } }
                        // Then the topic's Latin terms as flashcards.
                        val topicDecks = deckCatalog.items.filter { it.subjectUz == subject.titleUz && it.topicUz == (currentTopic?.titleUz ?: "") }
                        items(topicDecks, key = { "deck_${it.id}" }) { d -> DeckCard(d, d.title.text(language), d.terms.size, language, flashStore, studyDay(System.currentTimeMillis())) { flashDeckId = d.id } }
                        // Last, the topic's interactive 3D models.
                        items(topicModels, key = { "model3d_${it.id}" }) { m -> AnatomyModelCard(m, language, anatomyStore) { model3dId = m.id } }
                    }
                    section == "subjects" || tab == "library" -> {
                        item { SearchBox(query, { query = it }, tr("Fan qidirish", "Поиск предметов", "Search subjects"), language) }
                        val found = allSubjects.filter { normalizedSearch(it.title(language)).contains(normalizedSearch(query)) }
                        if (found.isEmpty()) item { EmptyMessage(tr("Fan topilmadi", "Предмет не найден", "No subjects found"), tr("Qidiruvni o‘zgartiring.", "Измените запрос.", "Try another search.")) }
                        items(found, key = { it.id }) { s ->
                            val count = if (tab == "library") libraryBooks(resources).count { it.subjectId == s.id } else resources.count { it.subjectId == s.id }
                            val subtitle = if (tab == "library") tr("$count kitob", "Книг: $count", "$count books") else tr("$count material", "Материалов: $count", "$count resources")
                            ActionCard(s.title(language), subtitle, Icons.Outlined.School) { subjectId = s.id }
                        }
                    }
                    else -> {
                        item { SectionHeading(tr("Bugun nimani o‘rganamiz?", "Что изучим сегодня?", "What will you learn today?"), tr("Tibbiyot sari har kuni bir qadam", "Каждый день — шаг к знаниям", "A little progress, every day")) }
                        item { Surface(shape = MaterialTheme.shapes.large, color = Color(0xFF07594F), onClick = { section = "subjects" }) {
                            Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF123B43), Color(0xFF087F78)))).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Icon(Icons.Outlined.School, null, tint = Color(0xFFBCEFE0), modifier = Modifier.size(32.dp))
                                Text(tr("Tibbiyotni\nbirga o‘rganamiz", "Изучаем медицину\nвместе", "Learn medicine.\nBuild your future."), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineMedium)
                                Text(tr("Fanlar va o‘quv materiallarini kashf eting", "Откройте предметы и учебные материалы", "Explore subjects and study resources"), color = Color(0xFFD0F2E8))
                                Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(50), color = Color.White) {
                                    Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(tr("O‘rganishni boshlash", "Начать учиться", "Start learning"), color = Color(0xFF07594F), fontWeight = FontWeight.Bold)
                                        Icon(Icons.AutoMirrored.Outlined.NavigateNext, null, tint = Color(0xFF07594F))
                                    }
                                }
                            }
                        } }
                        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Metric(allSubjects.size.toString(), tr("Fanlar", "Предметы", "Subjects"), Modifier.weight(1f).testTag("home_subjects")) { section = "subjects" }
                            Metric(resources.count { it.id.toString() in completed }.toString(), tr("O‘qilgan", "Прочитано", "Read"), Modifier.weight(1f))
                            Metric(resources.count { it.id.toString() in saved }.toString(), tr("Saqlangan", "Сохранено", "Saved"), Modifier.weight(1f)) { section = "saved" }
                        } }
                        item { DailyGoalCard(language, remember(accountId) { DailyGoalStore(context, accountId) }.today(studyDay(System.currentTimeMillis())),
                            action = null) { section = "flash" } }
                        val last = resources.find { it.id == lastRead }
                        if (last != null) item { ActionCard(tr("O‘qishni davom ettirish", "Продолжить чтение", "Continue reading"), last.title(language), Icons.Outlined.History) { open(last) } }
                        // 3D anatomy sits right under "continue reading"; downloads have their own tab at the bottom.
                        item { Box(Modifier.testTag("home_atlas3d")) { ActionCard(tr("3D anatomiya", "3D-анатомия", "3D anatomy"), tr("Butun tana va barcha tizimlar — aylantiring va o‘rganing", "Всё тело и все системы — вращайте и изучайте", "The whole body and every system — rotate and explore"), Icons.Outlined.ViewInAr) { section = "atlas3d" } } }
                        item { Text(tr("O‘quv makoningiz", "Ваше обучение", "Your study space"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                        // Subjects are reached from the banner and the "Fanlar" metric; the dictionary gets the featured card.
                        item { DictionaryFeature(language, openFlashcards = { section = "flash" }) { section = "latin" } }
                        item { Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StudyShortcut(tr("Testlar", "Тесты", "Quizzes"), tr("Mashq va imtihon", "Тренировка и экзамен", "Practice and exam"), Icons.Outlined.Quiz, Modifier.weight(1f).fillMaxHeight()) { section = "quiz" }
                            StudyShortcut(tr("Mini o‘yinlar", "Мини-игры", "Mini games"), tr("Juftlik, imlo, tezlik", "Пары, правописание, скорость", "Match, spell, speed"), Icons.Outlined.SportsEsports, Modifier.weight(1f).fillMaxHeight().testTag("home_games")) { section = "games" }
                        } }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
        }
        }
    }
}

@Composable
private fun QuizExitDialog(language: String, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss,
        title = { Text(localized(language, "Testdan chiqasizmi?", "Выйти из теста?", "Leave the quiz?")) },
        text = { Text(localized(language, "Joriy urinish saqlanmaydi.", "Текущая попытка не сохранится.", "This attempt will not be saved.")) },
        confirmButton = { TextButton(onClick = confirm) { Text(localized(language, "Chiqish", "Выйти", "Leave")) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(localized(language, "Davom etish", "Продолжить", "Continue")) } })
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable
private fun Metric(value: String, label: String, modifier: Modifier, onClick: (() -> Unit)? = null) {
    Surface(onClick = { onClick?.invoke() }, enabled = onClick != null, modifier = modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(vertical = 18.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
@Composable
fun ActionCard(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) { Icon(icon, null, Modifier.padding(13.dp).size(24.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.NavigateNext, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable
private fun SearchBox(query: String, change: (String) -> Unit, label: String, language: String) {
    OutlinedTextField(query, change, Modifier.fillMaxWidth(), placeholder = { Text(label) }, singleLine = true, shape = MaterialTheme.shapes.medium,
        leadingIcon = { Icon(Icons.Outlined.Search, null) }, trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { change("") }) { Icon(Icons.Outlined.Close, localized(language, "Tozalash", "Очистить", "Clear search")) } })
}
@Composable
private fun ResourceCard(item: ResourceItem, language: String, saved: Boolean, toggleSave: () -> Unit, open: () -> Unit) {
    Card(onClick = open, modifier = Modifier.fillMaxWidth(), border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f)), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) { Icon(when (item.materialType) { "PDF" -> Icons.Outlined.PictureAsPdf; "VIDEO" -> Icons.Outlined.PlayCircleOutline; else -> Icons.Outlined.Description }, null, Modifier.padding(12.dp).size(24.dp), tint = MaterialTheme.colorScheme.primary) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(item.subject(language), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                Text(item.title(language), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                Text(when (item.materialType) {
                    "PDF" -> localized(language, "PDF · Onlayn / Yuklab olish", "PDF · Онлайн / Скачать", "PDF · Online / Download")
                    "VIDEO" -> localized(language, "Videodars · Onlayn / Yuklab olish", "Видеолекция · Онлайн / Скачать", "Video lesson · Online / Download")
                    else -> if (item.isSample()) localized(language, "Namuna · Internetsiz mavjud", "Пример · Доступен офлайн", "Sample · Available offline") else localized(language, "Matn · Internetsiz mavjud", "Текст · Доступен офлайн", "Text · Available offline")
                }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = toggleSave, modifier = Modifier.size(48.dp)) { Icon(if (saved) Icons.Outlined.BookmarkAdded else Icons.Outlined.BookmarkBorder,
                localized(language, if (saved) "Saqlanganlardan olish" else "Saqlash", "Закладка", "Bookmark"), tint = MaterialTheme.colorScheme.primary) }
        }
    }
}
@Composable
internal fun EmptyMessage(title: String, subtitle: String) {
    StudyEmptyState(Icons.Outlined.AutoStories, title, subtitle)
}
@Composable
private fun ReaderScreen(resource: ResourceItem, language: String, completed: Boolean, modifier: Modifier, finish: () -> Unit) {
    var fontSize by rememberSaveable { mutableFloatStateOf(18f) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        Text(resource.subject(language), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        Text(resource.title(language), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(localized(language, "Matn hajmi", "Размер текста", "Text size"), style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { fontSize = (fontSize - 2).coerceAtLeast(14f) }, enabled = fontSize > 14) { Text("A−") }
                Text("${fontSize.toInt()}", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(onClick = { fontSize = (fontSize + 2).coerceAtMost(30f) }, enabled = fontSize < 30) { Text("A+") }
            }
        }
        if (resource.isSample()) Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
            Text(localized(language, "Namuna material. Bu qisqa tanishtiruv matni; to‘liq darslik yoki taqdimot fayli emas.", "Демонстрационный материал: краткий текст, полный файл не добавлен.", "Sample resource: a short introduction. A full file has not been added."), Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
        }
        if (language != "UZ" && localized(language, resource.contentUz, resource.contentRu, resource.contentEn).isBlank())
            Text(localized(language, "", "Перевод ещё не добавлен. Показан узбекский оригинал.", "Translation has not been added. Showing the Uzbek original."), style = MaterialTheme.typography.bodySmall)
        SelectionContainer { Text(translated(language, resource.contentUz, resource.contentRu, resource.contentEn), fontSize = fontSize.sp, lineHeight = (fontSize * 1.65f).sp) }
        HorizontalDivider()
        Button(onClick = finish, enabled = !completed, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Icon(Icons.Outlined.CheckCircleOutline, null); Spacer(Modifier.width(8.dp))
            Text(localized(language, if (completed) "O‘qilgan" else "O‘qib bo‘ldim", if (completed) "Прочитано" else "Отметить прочитанным", if (completed) "Completed" else "Mark as read"))
        }
    }
}

/** The Latin dictionary as the home page's featured, full-width card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DictionaryFeature(language: String, openFlashcards: () -> Unit, open: () -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val size = dictionarySizeLabel(OnlineDictionary.CATALOG_SIZE)
    Surface(onClick = open, modifier = Modifier.fillMaxWidth().testTag("home_dictionary"), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Column(Modifier.padding(22.dp).heightIn(min = 168.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primary) {
                    Icon(Icons.Outlined.Translate, null, Modifier.padding(14.dp).size(36.dp), tint = MaterialTheme.colorScheme.onPrimary)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr("Lotin tili lug‘ati", "Латинский словарь", "Latin dictionary"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(tr("$size so‘z va iboralar", "$size слов и словосочетаний", "$size words and phrases"), style = MaterialTheme.typography.titleMedium)
                }
            }
            Text(tr("Anatomik atamalarni ikki tomonga qidiring: lotincha ↔ o‘zbekcha, ruscha, inglizcha",
                "Ищите анатомические термины в обе стороны: латынь ↔ узбекский, русский, английский",
                "Search anatomical terms both ways: Latin ↔ Uzbek, Russian, English"), style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                    Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr("Lug‘atni ochish", "Открыть словарь", "Open dictionary"), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                        Icon(Icons.AutoMirrored.Outlined.NavigateNext, null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
                Surface(onClick = openFlashcards, shape = androidx.compose.foundation.shape.RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("home_flashcards")) {
                    Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Style, null, Modifier.size(20.dp))
                        Text(tr("Flesh-kartalar", "Карточки", "Flashcards"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyShortcut(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, open: () -> Unit) {
    Surface(onClick = open, modifier = modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))) {
        Column(Modifier.padding(18.dp).heightIn(min = 132.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = MaterialTheme.shapes.small,color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(icon,null,Modifier.padding(10.dp).size(25.dp),tint = MaterialTheme.colorScheme.primary)
            }
            Text(title,style = MaterialTheme.typography.titleMedium)
            Text(subtitle,style = MaterialTheme.typography.bodySmall,color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
