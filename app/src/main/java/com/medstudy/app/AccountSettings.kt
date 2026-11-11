package com.medstudy.app

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** What the account screen can do; Firebase in the app, a fake in tests. */
interface AccountActions {
    val email: String
    val usesPassword: Boolean          // signed up with email + password (Google-only accounts have no password here)
    val usesGoogle: Boolean
    fun isVerified(): Boolean
    suspend fun sendVerification()
    /** Re-reads the account from Firebase, so a link tapped in the email shows as verified. */
    suspend fun refresh(): Boolean
    suspend fun changePassword(current: String, new: String)
    suspend fun sendPasswordReset()
    /** Confirms who is deleting ([password] for email accounts, the Google sheet otherwise), then removes everything. */
    suspend fun deleteAccount(password: String?)
}

class FirebaseAccountActions(private val activity: Context, private val auth: FirebaseAuth = FirebaseAuth.getInstance()) : AccountActions {
    private val user get() = requireNotNull(auth.currentUser) { "Not signed in" }
    override val email get() = user.email.orEmpty()
    override val usesPassword get() = user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
    override val usesGoogle get() = user.providerData.any { it.providerId == "google.com" }
    override fun isVerified() = user.isEmailVerified
    override suspend fun sendVerification() { user.sendEmailVerification().await() }
    override suspend fun refresh(): Boolean { user.reload().await(); return user.isEmailVerified }
    override suspend fun changePassword(current: String, new: String) {
        require(passwordMeetsPolicy(new)) { PASSWORD_POLICY_MESSAGE }
        user.reauthenticate(EmailAuthProvider.getCredential(email, current)).await()
        user.updatePassword(new).await()
    }
    override suspend fun sendPasswordReset() { auth.sendPasswordResetEmail(email).await() }
    override suspend fun deleteAccount(password: String?) {
        val account = user
        val credential = if (usesPassword && password != null) EmailAuthProvider.getCredential(email, password)
            else AuthRepository(auth).googleCredential(activity)
        // A fresh sign-in first, so the final delete cannot fail half-way with "recent login required".
        account.reauthenticate(credential).await()
        val uid = account.uid
        // Stop syncing first, so nothing is uploaded again while the cloud copy is being removed.
        CloudSync.stop()
        FirestoreSyncRemote().deleteAll(uid)
        FirestoreLeaderboard().remove(uid)
        FirebaseFirestore.getInstance().collection("users").document(uid).delete().await()
        account.delete().await()
        clearLocalAccountData(activity, uid)
    }
}

/** Every per-account store on the phone; deleting an account removes its progress, notes and settings here too. */
internal val accountStores = listOf("atlas3d", "flash", "games", "goal", "media", "pdfmarks", "profile", "quiz", "reading", "sync")

fun clearLocalAccountData(context: Context, uid: String) {
    accountStores.forEach { name ->
        val file = "medstudy_${name}_$uid"
        context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear().commit()
        context.deleteSharedPreferences(file)
    }
}

/** One readable sentence for each way an account action can fail. */
internal fun accountError(language: String, error: Throwable): String {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    return when {
        error is IllegalArgumentException && error.message == PASSWORD_POLICY_MESSAGE -> authText(language, PASSWORD_POLICY_MESSAGE)
        error is FirebaseAuthInvalidCredentialsException -> tr("Joriy parol noto‘g‘ri.", "Неверный текущий пароль.", "The current password is wrong.")
        error is FirebaseNetworkException -> tr("Internetga ulanib qayta urining.", "Подключитесь к интернету и повторите.", "Connect to the internet and try again.")
        error is GoogleSignInUnavailableException -> tr("Google orqali tasdiqlash hozir mavjud emas.", "Подтверждение через Google сейчас недоступно.", "Google confirmation is not available right now.")
        error is androidx.credentials.exceptions.GetCredentialCancellationException -> tr("Tasdiqlash bekor qilindi.", "Подтверждение отменено.", "Confirmation was cancelled.")
        error is androidx.credentials.exceptions.GetCredentialException -> tr("Google hisobini tasdiqlab bo‘lmadi.", "Не удалось подтвердить аккаунт Google.", "Could not confirm the Google account.")
        error is FirebaseAuthException && error.errorCode in setOf("ERROR_WEAK_PASSWORD", "ERROR_PASSWORD_DOES_NOT_MEET_REQUIREMENTS") -> authText(language, PASSWORD_POLICY_MESSAGE)
        error is FirebaseAuthException && error.errorCode == "ERROR_TOO_MANY_REQUESTS" -> tr("Juda ko‘p urinish. Birozdan keyin qayta urining.", "Слишком много попыток. Повторите позже.", "Too many attempts. Try again later.")
        error is FirebaseAuthException && error.errorCode == "ERROR_USER_MISMATCH" -> tr("Boshqa Google hisobi tanlandi. O‘zingiznikini tanlang.", "Выбран другой аккаунт Google.", "A different Google account was chosen.")
        else -> tr("Amal bajarilmadi. Qayta urining.", "Не удалось выполнить. Повторите.", "That didn't work. Please try again.")
    }
}

@Composable
internal fun AccountSettingsScreen(language: String, actions: AccountActions, onDeleted: () -> Unit) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val scope = rememberCoroutineScope()
    var verified by remember { mutableStateOf(actions.isVerified() || (!actions.usesPassword && actions.usesGoogle)) }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<Pair<String, Boolean>?>(null) }   // text, isError
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var askDelete by remember { mutableStateOf(false) }
    var deletePassword by remember { mutableStateOf("") }
    var deleteError by remember { mutableStateOf<String?>(null) }
    fun run(key: String, ok: String? = null, block: suspend () -> Unit) {
        busy = key; notice = null
        scope.launch {
            try { block(); if (ok != null) notice = ok to false }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { notice = accountError(language, e) to true }
            finally { busy = null }
        }
    }

    Text(tr("Hisob sozlamalari", "Настройки аккаунта", "Account settings"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    notice?.let { (text, error) -> StudyFeedback(text, error) }

    AccountCard(Icons.Outlined.MailOutline, tr("Email", "Email", "Email"), "account_email") {
        Text(actions.email, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill(if (verified) tr("Tasdiqlangan", "Подтверждён", "Verified") else tr("Tasdiqlanmagan", "Не подтверждён", "Not verified"), verified,
                Modifier.testTag("account_verified").semantics { stateDescription = if (verified) "verified" else "unverified" })
            Text(listOfNotNull(if (actions.usesGoogle) "Google" else null, if (actions.usesPassword) tr("parol", "пароль", "password") else null)
                .joinToString(" + "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!verified) {
            Text(tr("Pochtangizga tasdiqlash havolasi yuboramiz. Uni bosgach, «Tekshirish»ni bosing.",
                "Мы отправим ссылку на почту. После перехода по ней нажмите «Проверить».",
                "We'll email you a link. After opening it, tap Check."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { run("verify", tr("Xat yuborildi: ${actions.email}", "Письмо отправлено: ${actions.email}", "Email sent to ${actions.email}")) { actions.sendVerification() } },
                    enabled = busy == null, modifier = Modifier.testTag("account_send_verification")) { Text(tr("Xat yuborish", "Отправить", "Send link")) }
                OutlinedButton(onClick = { run("check") {
                    verified = actions.refresh()
                    notice = if (verified) tr("Email tasdiqlandi ✓", "Email подтверждён ✓", "Email verified ✓") to false
                        else tr("Hali tasdiqlanmagan. Xatdagi havolani bosing.", "Ещё не подтверждён. Откройте ссылку из письма.", "Not verified yet. Open the link in the email.") to true
                } }, enabled = busy == null, modifier = Modifier.testTag("account_check_verification")) { Text(tr("Tekshirish", "Проверить", "Check")) }
            }
        }
    }

    CloudSyncCard(language)

    AccountCard(Icons.Outlined.Lock, tr("Parolni o‘zgartirish", "Сменить пароль", "Change password"), "account_password") {
        if (!actions.usesPassword) Text(tr("Siz Google orqali kirgansiz. Parolingiz Google hisobida boshqariladi.",
            "Вы вошли через Google. Пароль управляется в аккаунте Google.", "You sign in with Google. Your password is managed in your Google account."),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            PasswordField(current, { current = it; notice = null }, tr("Joriy parol", "Текущий пароль", "Current password"), "account_current")
            PasswordField(new, { new = it; notice = null }, tr("Yangi parol", "Новый пароль", "New password"), "account_new")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                passwordRules.forEachIndexed { i, (label, ok) ->
                    val met = ok(new)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("account_rule_$i").semantics { stateDescription = if (met) "ok" else "missing" }) {
                        Icon(if (met) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, Modifier.size(16.dp),
                            tint = if (met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        Text(authText(language, label), style = MaterialTheme.typography.bodySmall,
                            color = if (met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            PasswordField(repeat, { repeat = it; notice = null }, tr("Yangi parolni takrorlang", "Повторите новый пароль", "Repeat new password"), "account_repeat")
            Button(onClick = {
                when {
                    current.isBlank() -> notice = tr("Joriy parolni kiriting.", "Введите текущий пароль.", "Enter your current password.") to true
                    !passwordMeetsPolicy(new) -> notice = authText(language, PASSWORD_POLICY_MESSAGE) to true
                    new != repeat -> notice = tr("Yangi parollar mos emas.", "Новые пароли не совпадают.", "The new passwords don't match.") to true
                    new == current -> notice = tr("Yangi parol eskisidan farq qilsin.", "Новый пароль должен отличаться.", "Choose a password different from the current one.") to true
                    else -> run("password", tr("Parol o‘zgartirildi ✓", "Пароль изменён ✓", "Password changed ✓")) {
                        actions.changePassword(current, new); current = ""; new = ""; repeat = ""
                    }
                }
            }, enabled = busy == null, modifier = Modifier.fillMaxWidth().testTag("account_change_password")) {
                if (busy == "password") CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(tr("Parolni saqlash", "Сохранить пароль", "Save password"))
            }
            TextButton(onClick = { run("reset", tr("Parolni tiklash xati yuborildi: ${actions.email}", "Письмо для сброса отправлено: ${actions.email}", "Reset email sent to ${actions.email}")) { actions.sendPasswordReset() } },
                enabled = busy == null, modifier = Modifier.testTag("account_reset")) { Text(tr("Joriy parolni unutdingizmi? Tiklash xatini yuborish", "Забыли пароль? Отправить письмо для сброса", "Forgot it? Send a reset email")) }
        }
    }

    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.errorContainer.copy(alpha = .35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = .4f)), modifier = Modifier.fillMaxWidth().testTag("account_delete_card")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.DeleteForever, null, tint = MaterialTheme.colorScheme.error)
                Text(tr("Hisobni o‘chirish", "Удалить аккаунт", "Delete account"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
            }
            Text(tr("Hisobingiz, bulutdagi profilingiz va shu telefondagi progressingiz (testlar, kartalar, izohlar, maqsad) butunlay o‘chiriladi. Buni qaytarib bo‘lmaydi.",
                "Аккаунт, профиль в облаке и прогресс на этом телефоне (тесты, карточки, заметки, цель) будут удалены навсегда. Это нельзя отменить.",
                "Your account, cloud profile and the progress on this phone (quizzes, cards, notes, goal) are removed for good. This can't be undone."),
                style = MaterialTheme.typography.bodySmall)
            if (!askDelete) OutlinedButton(onClick = { askDelete = true; notice = null }, enabled = busy == null, modifier = Modifier.fillMaxWidth().testTag("account_delete"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error), border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)) {
                Text(tr("Hisobni o‘chirish", "Удалить аккаунт", "Delete account"))
            }
            // A second, explicit step right here in the card: confirm who you are, then delete for good.
            else Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("account_delete_dialog")) {
                Text(if (actions.usesPassword) tr("Tasdiqlash uchun parolingizni kiriting.", "Введите пароль для подтверждения.", "Enter your password to confirm.")
                    else tr("Tasdiqlash uchun Google hisobingizni tanlaysiz.", "Для подтверждения выберите свой аккаунт Google.", "You'll pick your Google account to confirm."),
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                if (actions.usesPassword) PasswordField(deletePassword, { deletePassword = it; deleteError = null }, tr("Parol", "Пароль", "Password"), "account_delete_password")
                deleteError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (busy == "delete") LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { askDelete = false; deletePassword = ""; deleteError = null }, enabled = busy == null, modifier = Modifier.weight(1f)) {
                        Text(tr("Bekor qilish", "Отмена", "Cancel"))
                    }
                    Button(enabled = busy == null && (!actions.usesPassword || deletePassword.isNotBlank()), modifier = Modifier.weight(1f).testTag("account_delete_confirm"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError), onClick = {
                            busy = "delete"; deleteError = null
                            scope.launch {
                                try { actions.deleteAccount(if (actions.usesPassword) deletePassword else null); onDeleted() }
                                catch (e: CancellationException) { throw e }
                                catch (e: Exception) { deleteError = accountError(language, e) }
                                finally { busy = null }
                            }
                        }) { Text(tr("Butunlay o‘chirish", "Удалить навсегда", "Delete for good")) }
                }
            }
        }
    }
}

/** Shows how the cloud copy of the progress is doing, with a button to sync right now. */
@Composable
private fun CloudSyncCard(language: String) {
    fun tr(uz: String, ru: String, en: String) = localized(language, uz, ru, en)
    val status by CloudSync.status.collectAsState()
    AccountCard(Icons.Outlined.CloudSync, tr("Progress bulutda", "Прогресс в облаке", "Progress in the cloud"), "account_sync") {
        Text(tr("Testlar, kartalar, o‘yinlar, 3D, PDF belgilari, maqsad va o‘qish joyi hisobingiz bilan saqlanadi. Yangi telefonda shu hisob bilan kirsangiz, hammasi qaytadi.",
            "Тесты, карточки, игры, 3D, выделения в PDF, цель и место чтения сохраняются в аккаунте. На новом телефоне войдите в этот аккаунт — всё вернётся.",
            "Quizzes, cards, games, 3D, PDF highlights, your goal and reading place are kept with your account. Sign in on a new phone and it all comes back."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val (text, good) = when (val s = status) {
            is SyncStatus.Synced -> tr("Sinxronlandi · ", "Синхронизировано · ", "Synced · ") +
                java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(java.util.Date(s.at)) to true
            SyncStatus.Syncing -> tr("Sinxronlanmoqda…", "Синхронизация…", "Syncing…") to true
            is SyncStatus.Failed -> (if (s.denied) tr("Bulut ruxsat bermadi (Firestore qoidalari)", "Облако отказало (правила Firestore)", "The cloud refused (Firestore rules)")
                else tr("Internet yo‘q — keyinroq o‘zi urinadi", "Нет интернета — повторится позже", "Offline — will retry later")) to false
            SyncStatus.Off -> tr("Hali sinxronlanmagan", "Ещё не синхронизировано", "Not synced yet") to false
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill(text, good, Modifier.weight(1f, fill = false).testTag("account_sync_status"))
            TextButton(onClick = { CloudSync.syncNow() }, enabled = status != SyncStatus.Syncing && status != SyncStatus.Off,
                modifier = Modifier.testTag("account_sync_now")) { Text(tr("Hozir", "Сейчас", "Now")) }
        }
    }
}

@Composable
private fun AccountCard(icon: ImageVector, title: String, tag: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().testTag(tag),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

@Composable
private fun StatusPill(text: String, good: Boolean, modifier: Modifier) {
    val (bg, fg) = if (good) Color(0xFFDDF4E4) to Color(0xFF1B5E37) else Color(0xFFFFF1D6) to Color(0xFF7A4B00)
    Row(modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (good) Icons.Outlined.Verified else Icons.Outlined.ErrorOutline, null, tint = fg, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = fg, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun PasswordField(value: String, change: (String) -> Unit, label: String, tag: String) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth().testTag(tag), label = { Text(label) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
}
