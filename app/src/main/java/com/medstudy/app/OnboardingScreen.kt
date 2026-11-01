package com.medstudy.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingScreen(language: String, changeLanguage: (String) -> Unit, finish: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    BackHandler(page > 0) { page-- }
    val titles = listOf(
        tr("Tibbiyot sari birinchi qadam", "Первый шаг в медицину", "Your next step in medicine"),
        tr("Bilimingiz doim yoningizda", "Знания всегда с вами", "Your learning, wherever you are"),
        tr("Atamalarni tushunib o‘rganing", "Понимайте медицинские термины", "Make medical language yours"))
    val descriptions = listOf(
        tr("MedStudy — tibbiyot talabalari uchun fanlar, darslar va kitoblarni birlashtirgan o‘quv makoni.", "MedStudy объединяет предметы, уроки и книги для студентов-медиков.", "MedStudy brings subjects, lessons and books together for medical students."),
        tr("PDFlarni asl ko‘rinishida o‘qing, videodarslarni tomosha qiling. Kerakli darsni yuklab olib, internetsiz ham davom eting.", "Читайте PDF в исходном виде и смотрите видеоуроки. Скачивайте нужные уроки для занятий без интернета.", "Read original PDFs and watch video lessons. Download lessons to keep learning offline."),
        tr("Onlayn lotincha lug‘atda so‘z va birikmalarni qidiring. O‘qish tarixingizni saqlang va o‘zingizga qulay ko‘rinishni tanlang.", "Ищите слова и словосочетания в онлайн-словаре латыни. Сохраняйте прогресс и настраивайте оформление.", "Find words and phrases in the online Latin dictionary. Keep your progress and choose your preferred appearance."))
    val icons = listOf(Icons.Outlined.School, Icons.AutoMirrored.Outlined.MenuBook, Icons.Outlined.Translate)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 560.dp).fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp).testTag("onboarding")) {
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("MedStudy", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("UZ", "RU", "EN").forEach { code -> FilterChip(language == code, onClick = { changeLanguage(code) },
                label = { Text(code) }, modifier = Modifier.weight(1f), leadingIcon = if(language == code) ({ Icon(Icons.Outlined.Check, null, Modifier.size(16.dp)) }) else null) }
        }
        Column(Modifier.weight(1f).animateContentSize().verticalScroll(rememberScrollState()).padding(vertical = 20.dp), verticalArrangement = Arrangement.Center) {
            Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .5f), modifier = Modifier.size(208.dp)) {}
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primary, shadowElevation = 10.dp, modifier = Modifier.size(136.dp)) {
                    Box(Modifier.background(Brush.linearGradient(listOf(Color(0xFF123B43), Color(0xFF0D9C8D)))), contentAlignment = Alignment.Center) {
                        Icon(icons[page], null, Modifier.size(68.dp), tint = Color.White)
                    }
                }
                Surface(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 18.dp), shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer, shadowElevation = 3.dp) {
                    Icon(if(page == 1) Icons.Outlined.DownloadDone else Icons.Outlined.AutoAwesome, null, Modifier.padding(16.dp).size(24.dp))
                }
            }
            Spacer(Modifier.height(28.dp))
            Text("0${page + 1} / 03", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(10.dp))
            Text(titles[page], style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(14.dp))
            Text(descriptions[page], style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { index ->
                val indicatorWidth by animateDpAsState(if(index == page) 28.dp else 8.dp, label = "onboarding step")
                Surface(color = if(index == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape, modifier = Modifier.width(indicatorWidth).height(8.dp)) {} }
            Spacer(Modifier.weight(1f))
            if(page > 0) TextButton(onClick = { page-- }) { Text(tr("Orqaga", "Назад", "Back")) }
        }
        Button(onClick = { if(page < 2) page++ else finish() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(bottom = 8.dp)) {
            Text(if(page == 2) tr("Boshlash", "Начать", "Get started") else tr("Keyingi", "Далее", "Next"))
        }
    }
    }
}
