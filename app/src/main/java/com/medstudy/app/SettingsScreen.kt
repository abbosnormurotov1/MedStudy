package com.medstudy.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

@Composable
fun SettingsScreen(language: String, changeLanguage: (String) -> Unit, theme: String, changeTheme: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("medstudy_settings", Context.MODE_PRIVATE) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("study_reminders", false)) }
    var hour by remember { mutableIntStateOf(prefs.getInt("reminder_hour", 19).coerceIn(0,23)) }
    var minute by remember { mutableIntStateOf(prefs.getInt("reminder_minute", 0).coerceIn(0,59)) }
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        enabled = granted; prefs.edit().putBoolean("study_reminders", granted).apply(); StudyReminderScheduler.schedule(context)
        if(!granted) Toast.makeText(context, tr("Eslatma uchun bildirishnomaga ruxsat bering.", "Разрешите уведомления для напоминаний.", "Allow notifications to enable reminders."), Toast.LENGTH_LONG).show()
    }
    fun toggle(value: Boolean) {
        if(value && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else { enabled = value; prefs.edit().putBoolean("study_reminders", value).apply(); StudyReminderScheduler.schedule(context) }
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(tr("O‘zingizga moslang", "Настройте под себя", "Make it yours"), style = MaterialTheme.typography.headlineMedium)
        Text(tr("Qulay o‘qish kichik tanlovlardan boshlanadi.", "Комфортное обучение начинается с деталей.", "A better study space starts with the details."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        SettingGroup(tr("Ilova tili", "Язык приложения", "App language"), Icons.Outlined.Language) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Triple("UZ","O‘zbekcha","Aa"), Triple("RU","Русский","Яя"), Triple("EN","English","Aa")).forEach { (code,label,glyph) ->
                    ChoiceTile(language == code, { changeLanguage(code) }, Modifier.weight(1f).fillMaxHeight()) {
                        Text(glyph, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
        SettingGroup(tr("Tashqi ko‘rinish", "Внешний вид", "Appearance"), Icons.Outlined.Palette) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("LIGHT" to tr("Yorug‘", "Светлая", "Light"), "DARK" to tr("Qorong‘i", "Тёмная", "Dark"), "SYSTEM" to tr("Tizim", "Система", "System")).forEach { (mode,label) ->
                    ChoiceTile(theme == mode, { changeTheme(mode) }, Modifier.weight(1f).fillMaxHeight()) {
                        ThemePreview(mode)
                        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
            Text(tr("Tizim rejimi telefoningiz sozlamasiga moslashadi.", "Системный режим следует настройкам телефона.", "System mode follows your phone’s appearance."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SettingGroup(tr("O‘qish ritmi", "Ритм обучения", "Study rhythm"), Icons.Outlined.NotificationsNone) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Kunlik eslatma", "Ежедневное напоминание", "Daily reminder"), fontWeight = FontWeight.Medium)
                    Text(tr("Har kuni bilimga bir qadam", "Шаг к знаниям каждый день", "A little progress, every day"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(enabled, { toggle(it) })
            }
            OutlinedButton(onClick = { android.app.TimePickerDialog(context, { _,h,m -> hour=h; minute=m
                prefs.edit().putInt("reminder_hour",h).putInt("reminder_minute",m).apply(); StudyReminderScheduler.schedule(context,replace=true)
            },hour,minute,true).show() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled) {
                Icon(Icons.Outlined.Schedule,null,Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                Text(tr("Eslatma vaqti", "Время напоминания", "Reminder time") + " · %02d:%02d".format(hour,minute))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("MedStudy", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingGroup(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant.copy(alpha=.5f))) {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Icon(icon,null,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.primary)
                Text(title,style=MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}
@Composable
private fun ChoiceTile(active: Boolean, choose: () -> Unit, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val background by animateColorAsState(if(active) MaterialTheme.colorScheme.primaryContainer.copy(alpha=.65f) else MaterialTheme.colorScheme.background, label="choice background")
    val outline by animateColorAsState(if(active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label="choice outline")
    Surface(onClick=choose, modifier=modifier.semantics { selected=active; role=Role.RadioButton }, shape=MaterialTheme.shapes.medium,
        color=background,
        border=BorderStroke(1.dp,outline)) {
        Column(Modifier.padding(horizontal=2.dp,vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
            content()
            Icon(if(active) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,null,Modifier.size(16.dp),tint=if(active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        }
    }
}
@Composable
private fun ThemePreview(mode: String) {
    val light=Color(0xFFEEF5F3);val dark=Color(0xFF17313D)
    val brush=when(mode) { "LIGHT"->Brush.linearGradient(listOf(light,light));"DARK"->Brush.linearGradient(listOf(dark,dark));else->Brush.horizontalGradient(listOf(light,dark)) }
    Surface(shape=MaterialTheme.shapes.small,border=BorderStroke(1.dp,Color(0xFF91A9A7))) {
        Column(Modifier.size(60.dp,48.dp).background(brush).padding(8.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Surface(color=Color(0xFF20B8A3),shape=MaterialTheme.shapes.small,modifier=Modifier.fillMaxWidth(.55f).height(8.dp)) {}
            Surface(color=Color(0xFF8DA9AA),shape=MaterialTheme.shapes.small,modifier=Modifier.fillMaxWidth().height(4.dp)) {}
            Surface(color=Color(0xFF8DA9AA),shape=MaterialTheme.shapes.small,modifier=Modifier.fillMaxWidth(.7f).height(4.dp)) {}
        }
    }
}
