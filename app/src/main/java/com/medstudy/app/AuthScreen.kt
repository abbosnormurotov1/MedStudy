
package com.medstudy.app

import androidx.compose.ui.semantics.stateDescription

import androidx.compose.ui.semantics.semantics

import androidx.compose.material.icons.outlined.RadioButtonUnchecked

import androidx.compose.material.icons.outlined.CheckCircle

import androidx.compose.ui.platform.testTag

import androidx.compose.material.icons.outlined.AccountCircle

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.ui.text.font.FontWeight
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.FirebaseNetworkException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit,
    onGuest: () -> Unit,
    language: String = "UZ",
    changeLanguage: (String) -> Unit = {},
    googleSignIn: suspend (android.content.Context) -> Unit = { AuthRepository().signInWithGoogle(it) }
) {
    fun tr(text: String) = authText(language, text)
    val focus = LocalFocusManager.current
    val repository = remember { AuthRepository() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    var isRegister by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var messageIsError by remember { mutableStateOf(true) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
        modifier = Modifier.widthIn(max = 480.dp)
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            listOf("UZ", "RU", "EN").forEach { code -> FilterChip(selected = language == code, onClick = { changeLanguage(code) }, enabled = !loading, label = { Text(code) }) }
        }
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
            Icon(Icons.Outlined.LocalHospital, null, Modifier.padding(18.dp).size(40.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(16.dp))

        Text(
            "MedStudy",
            style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            if (isRegister) tr("Yangi hisob yarating")
            else tr("Hisobingizga kiring")
        )

        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it.take(254); message = "" },
            label = { Text(tr("Email")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !loading
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it; message = "" },
            label = { Text(tr("Parol")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if(isRegister) ImeAction.Next else ImeAction.Done),
            keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }, onDone = { focus.clearFocus() }),
            shape = MaterialTheme.shapes.medium,
            trailingIcon = { IconButton(onClick = { visible = !visible }) { Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (visible) tr("Parolni yashirish") else tr("Parolni ko‘rsatish")) } },
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !loading
        )

        if (isRegister) {
            // The same rules Firebase enforces, ticked off while the student types.
            Column(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp).testTag("password_rules"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                passwordRules.forEachIndexed { i, (label, ok) ->
                    val met = ok(password)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("password_rule_$i")
                        .semantics { stateDescription = if (met) "ok" else "missing" }) {
                        Icon(if (met) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, Modifier.size(16.dp),
                            tint = if (met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        Text(tr(label), style = MaterialTheme.typography.bodySmall,
                            color = if (met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it; message = "" },
                label = { Text(tr("Parolni takrorlang")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !loading
            )
        }

        Spacer(Modifier.height(16.dp))

        if (message.isNotBlank()) {
            StudyFeedback(tr(message), error = messageIsError)
            Spacer(Modifier.height(12.dp))
        }
        Button(
            onClick = {
                focus.clearFocus()
                message = ""
                messageIsError = true

                if (email.isBlank() || password.isBlank()) {
                    message = "Email va parolni kiriting."
                    return@Button
                }

                if (isRegister && !passwordMeetsPolicy(password)) {
                    message = PASSWORD_POLICY_MESSAGE
                    return@Button
                }

                if (isRegister && password != confirmPassword) {
                    message = "Parollar bir xil emas."
                    return@Button
                }

                scope.launch {
                    loading = true
                    try {
                        if (isRegister) {
                            withTimeout(25_000) { repository.register(email, password) }
                        } else {
                            withTimeout(25_000) { repository.login(email, password) }
                        }
                        onAuthenticated()
                    } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                        message = "Ulanish vaqti tugadi. Qayta urining."
                    } catch (e: CancellationException) { throw e
                    } catch (e: Exception) { message = authMessage(e)
                    } finally {
                        loading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = !loading
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Text(tr("Kutilmoqda..."))
            } else {
                Text(
                    if (isRegister) tr("Ro‘yxatdan o‘tish")
                    else tr("Tizimga kirish")
                )
            }
        }

        // Or one tap with the Google account already on the phone (no password to remember).
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f))
            Text(tr("yoki"), Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(Modifier.weight(1f))
        }
        OutlinedButton(
            onClick = {
                focus.clearFocus()
                message = ""
                messageIsError = true
                scope.launch {
                    loading = true
                    try {
                        withTimeout(60_000) { googleSignIn(context) }
                        onAuthenticated()
                    } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                        message = "Ulanish vaqti tugadi. Qayta urining."
                    } catch (e: CancellationException) { throw e
                    } catch (_: androidx.credentials.exceptions.GetCredentialCancellationException) {
                        // The student closed the account sheet: nothing to report.
                    } catch (e: Exception) { message = authMessage(e)
                    } finally {
                        loading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("auth_google"),
            enabled = !loading
        ) {
            Icon(Icons.Outlined.AccountCircle, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(tr("Google orqali kirish"))
        }

        TextButton(
            onClick = {
                isRegister = !isRegister
                password = ""
                confirmPassword = ""
                message = ""
            },
            enabled = !loading
        ) {
            Text(
                if (isRegister)
                    tr("Hisobingiz bormi? Tizimga kiring")
                else
                    tr("Hisobingiz yo‘qmi? Ro‘yxatdan o‘ting")
            )
        }

        if (!isRegister) TextButton(enabled = !loading, onClick = {
            scope.launch {
                loading = true
                messageIsError = true
                try {
                    withTimeout(25_000) { repository.resetPassword(email) }
                    messageIsError = false
                    message = "Hisob mavjud bo‘lsa, tiklash xati yuboriladi. Emailingizni tekshiring."
                } catch (_: kotlinx.coroutines.TimeoutCancellationException) { message = "Ulanish vaqti tugadi." }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) { message = authMessage(e) }
                finally { loading = false }
            }
        }) { Text(tr("Parolni unutdingizmi?")) }
        HorizontalDivider()
        TextButton(onClick = onGuest, enabled = !loading) {
            Text(tr("Mehmon sifatida davom etish"))
        }

    }
    }
}

private fun authMessage(error: Exception): String = when (error) {
    is IllegalArgumentException -> if (error.message == PASSWORD_POLICY_MESSAGE) PASSWORD_POLICY_MESSAGE else "Ma’lumotlarni tekshiring."
    is GoogleSignInUnavailableException -> "Google orqali kirish hali sozlanmagan. Email yoki mehmon sifatida davom eting."
    is androidx.credentials.exceptions.NoCredentialException -> "Telefonda Google hisobi topilmadi. Sozlamalardan Google hisobini qo‘shing."
    is com.google.firebase.auth.FirebaseAuthUserCollisionException -> "Bu email boshqa usul bilan ro‘yxatdan o‘tgan. Email va parol bilan kiring."
    is androidx.credentials.exceptions.GetCredentialException -> "Google orqali kirib bo‘lmadi. Qayta urining."
    is FirebaseNetworkException -> "Internetga ulanib qayta urining."
    is FirebaseAuthException -> when (error.errorCode) {
        "ERROR_EMAIL_ALREADY_IN_USE" -> "Bu email bilan hisob mavjud. Kirish bo‘limidan foydalaning."
        "ERROR_INVALID_EMAIL" -> "Email manzili noto‘g‘ri."
        "ERROR_WEAK_PASSWORD", "ERROR_PASSWORD_DOES_NOT_MEET_REQUIREMENTS" -> PASSWORD_POLICY_MESSAGE
        "ERROR_OPERATION_NOT_ALLOWED" -> "Email orqali kirish hali yoqilmagan. Mehmon sifatida davom etishingiz mumkin."
        else -> "Kirish amalga oshmadi. Email va parolni tekshiring."
    }
    else -> "Ulanishda xatolik. Qayta urining yoki mehmon sifatida davom eting."
}
