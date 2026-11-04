package com.medstudy.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun OnlineDictionaryScreen(language: String, modifier: Modifier = Modifier, onlineOverride: Boolean? = null,
    load: (suspend () -> List<OnlineTerm>)? = null, openFlashcards: (() -> Unit)? = null) {
    val focus = LocalFocusManager.current
    val context=LocalContext.current
    val prefs=remember { context.getSharedPreferences("medstudy_settings", android.content.Context.MODE_PRIVATE) }
    var selectedCode by rememberSaveable { mutableStateOf(prefs.getString("dictionary_language", language) ?: language) }
    val selectedLanguage=DictionaryLanguage.from(selectedCode)
    var reverse by rememberSaveable { mutableStateOf(false) }
    var languageMenu by remember { mutableStateOf(false) }
    val connected=onlineOverride ?: rememberInternetConnection(context)
    var terms by remember { mutableStateOf<List<OnlineTerm>>(emptyList()) }
    var found by remember { mutableStateOf<List<OnlineTerm>>(emptyList()) }
    var query by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var completedSearch by remember { mutableStateOf<Triple<String,String,Boolean>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var limit by remember(query, selectedCode, reverse) { mutableIntStateOf(50) }
    fun tr(uz: String, ru: String, en: String)=localized(language,uz,ru,en)
    LaunchedEffect(connected,retry) {
        terms=emptyList();found=emptyList();failed=false;loading=false
        if(connected) {
            loading=true
            try { terms=load?.invoke() ?: OnlineDictionary.load(context) }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { failed=true }
            finally { loading=false }
        }
    }
    LaunchedEffect(terms,query,selectedCode,reverse) {
        val request=Triple(query,selectedCode,reverse)
        searching=true;delay(220)
        found=withContext(Dispatchers.Default) { searchDictionary(terms,query,selectedLanguage,reverse) }
        completedSearch=request
        searching=false
    }
    LazyColumn(modifier.fillMaxSize().imePadding().testTag("online_dictionary"),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=MaterialTheme.shapes.large) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.Translate,null,tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(28.dp))
                    Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(tr("Tibbiy lotin tili", "Медицинская латынь", "Medical Latin"),style=MaterialTheme.typography.titleLarge)
                        Text(tr("${dictionarySizeLabel(OnlineDictionary.CATALOG_SIZE)} so‘z va iboralar · Onlayn", "${dictionarySizeLabel(OnlineDictionary.CATALOG_SIZE)} слов и словосочетаний · Онлайн", "${dictionarySizeLabel(OnlineDictionary.CATALOG_SIZE)} words and phrases · Online"),style=MaterialTheme.typography.bodySmall)
                    }
                    if(openFlashcards!=null) FilledTonalButton(onClick=openFlashcards,modifier=Modifier.testTag("dictionary_flashcards")) {
                        Icon(Icons.Outlined.Style,null,Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text(tr("Kartalar","Карточки","Cards"))
                    }
                }
            }
        }
        stickyHeader {
            Surface(color=MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxWidth().padding(bottom=12.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                val chooseLanguage: @Composable (Modifier) -> Unit = { tileModifier ->
                    BoxWithConstraints(tileModifier) {
                        val compact = maxWidth < (110 * LocalDensity.current.fontScale).dp
                        OutlinedButton(onClick={languageMenu=true},contentPadding=PaddingValues(horizontal=10.dp),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).semantics { stateDescription=selectedLanguage.title }.testTag("dictionary_language")) {
                            Text(if(compact) selectedLanguage.code else selectedLanguage.title, maxLines=1);Icon(Icons.Outlined.ExpandMore,null,Modifier.size(18.dp))
                        }
                        DropdownMenu(languageMenu,onDismissRequest={languageMenu=false}) {
                            DictionaryLanguage.entries.forEach { option -> DropdownMenuItem(text={Text(option.title)},onClick={
                                if(reverse && selectedCode != option.code) query=""
                                selectedCode=option.code;prefs.edit().putString("dictionary_language",option.code).apply();languageMenu=false
                            }) }
                        }
                    }
                }
                val latin: @Composable (Modifier) -> Unit = { tileModifier ->
                    BoxWithConstraints(tileModifier) {
                        val compact = maxWidth < (110 * LocalDensity.current.fontScale).dp
                        Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.primaryContainer) {
                            Box(Modifier.fillMaxWidth().heightIn(min=48.dp),contentAlignment=Alignment.Center) {Text(if(compact) "LAT" else tr("Lotincha", "Латынь", "Latin"),fontWeight=FontWeight.Medium,maxLines=1)}
                        }
                    }
                }
                if(reverse) chooseLanguage(Modifier.weight(1f)) else latin(Modifier.weight(1f))
                IconButton(onClick={
                    focus.clearFocus()
                    val exact=terms.filter { dictionaryQuery(if(reverse) it.translation(selectedLanguage) else it.latin)==dictionaryQuery(query) }.singleOrNull()
                    query=exact?.let { if(reverse) it.latin else it.translation(selectedLanguage) }.orEmpty()
                    reverse=!reverse
                },modifier=Modifier.testTag("dictionary_reverse")) {Icon(Icons.Outlined.SwapHoriz,tr("Yo‘nalishni almashtirish", "Изменить направление", "Reverse direction"))}
                if(reverse) latin(Modifier.weight(1f)) else chooseLanguage(Modifier.weight(1f))
            }
            Text((if(reverse) selectedLanguage.title else tr("Lotincha", "Латынь", "Latin"))+" → "+(if(reverse) tr("Lotincha", "Латынь", "Latin") else selectedLanguage.title),
                modifier=Modifier.padding(top=8.dp).testTag("dictionary_direction"),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(query,{query=it.take(200)},Modifier.fillMaxWidth().testTag("dictionary_query"),singleLine=true,
                shape=MaterialTheme.shapes.medium,label={Text(tr("So‘z yoki birikma", "Слово или словосочетание", "Word or phrase"))},
                placeholder={Text(if(!reverse) "columna vertebralis" else when(selectedLanguage) {DictionaryLanguage.UZ->"umurtqa pog‘onasi";DictionaryLanguage.RU->"позвоночный столб";DictionaryLanguage.EN->"vertebral column"})},leadingIcon={Icon(Icons.Outlined.Search,null)},
                trailingIcon={if(query.isNotEmpty()) IconButton(onClick={query=""}) {Icon(Icons.Outlined.Close,tr("Tozalash","Очистить","Clear"))}})
        }
        }
        }
        when {
            !connected -> item { DictionaryStatus(Icons.Outlined.WifiOff,tr("Tarmoqqa ulanishni tekshiring", "Проверьте подключение к сети", "Check your network connection"),
                tr("Lug‘at internet bilan ishlaydi. Wi-Fi yoki mobil internetni yoqing.", "Словарь работает онлайн. Включите Wi-Fi или мобильный интернет.", "The dictionary works online. Turn on Wi-Fi or mobile data.")) }
            loading -> item { Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator();Text(tr("Lug‘at yuklanmoqda…", "Загрузка словаря…", "Loading dictionary…"))
            } }
            failed -> item { DictionaryStatus(Icons.Outlined.CloudOff,tr("Lug‘atni yuklab bo‘lmadi", "Не удалось загрузить словарь", "Could not load dictionary"),
                tr("Tarmoqqa ulanishni tekshiring va qayta urining.", "Проверьте подключение к сети и повторите попытку.", "Check your network connection and try again."))
                OutlinedButton(onClick={retry++},modifier=Modifier.fillMaxWidth()) { Text(tr("Qayta urinish","Повторить","Retry")) }
            }
            else -> {
                item { Text(if(query.isBlank()) tr("So‘z va iboralar", "Слова и словосочетания", "Words and phrases")
                    else if(searching || completedSearch!=Triple(query,selectedCode,reverse)) tr("Qidirilmoqda…", "Поиск…", "Searching…")
                    else tr("${found.size} natija", "Результатов: ${found.size}", "${found.size} results"),
                    modifier=Modifier.testTag("dictionary_results_label"),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary) }
                if(searching) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if(found.isEmpty() && !searching) item { Text(tr("Atama topilmadi. So‘z yoki birikmani boshqa ko‘rinishda qidiring.", "Ничего не найдено. Попробуйте другое слово или словосочетание.", "No matches. Try another word or phrase.")) }
                items(found.take(limit),key={it.latin}) { term ->
                    Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surface, border=androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha=.5f))) {
                        SelectionContainer {
                        Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                            Text(if(reverse) term.translation(selectedLanguage) else term.latin,style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
                            Text(if(reverse) term.latin else term.translation(selectedLanguage),style=MaterialTheme.typography.bodyLarge)
                            if(term.english.isNotBlank() && selectedLanguage!=DictionaryLanguage.EN) Text("EN · ${term.english}",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)

                        }
                        }
                    }
                }
                if(found.size > limit) item { OutlinedButton(onClick={limit+=50},modifier=Modifier.fillMaxWidth()) {Text(tr("Yana 50 ta", "Ещё 50", "Show 50 more"))} }
            }
        }
    }
}
@Composable
private fun DictionaryStatus(icon: androidx.compose.ui.graphics.vector.ImageVector,title: String,description: String) {
    StudyEmptyState(icon, title, description)
}
