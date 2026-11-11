package com.medstudy.app

import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w411dp-h891dp-mdpi")
class AccountSettingsTest {
    @get:Rule val compose = createComposeRule()

    private class Fake(override val usesPassword: Boolean = true, override val usesGoogle: Boolean = false, var verified: Boolean = false) : AccountActions {
        override val email = "talaba@example.com"
        var sent = 0; var resets = 0; var refreshTo = false
        var password = "Eski1234!"
        var changed: String? = null
        var deletedWith: String? = "never"
        override fun isVerified() = verified
        override suspend fun sendVerification() { sent++ }
        override suspend fun refresh(): Boolean { verified = refreshTo; return verified }
        override suspend fun changePassword(current: String, new: String) {
            if (current != password) throw FirebaseAuthInvalidCredentialsException("ERROR_WRONG_PASSWORD", "wrong")
            changed = new; password = new
        }
        override suspend fun sendPasswordReset() { resets++ }
        override suspend fun deleteAccount(password: String?) {
            if (usesPassword && password != this.password) throw FirebaseAuthInvalidCredentialsException("ERROR_WRONG_PASSWORD", "wrong")
            deletedWith = password
        }
    }

    private fun show(fake: Fake, language: String = "UZ"): () -> Boolean {
        var deleted = false
        compose.setContent { MedStudyTheme("LIGHT") {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) {
                AccountSettingsScreen(language, fake) { deleted = true }
            }
        } }
        return { deleted }
    }

    @Test fun unverifiedEmailCanBeVerified() {
        val fake = Fake()
        show(fake)
        compose.onNodeWithText("talaba@example.com").assertExists()
        compose.onNodeWithTag("account_verified", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Tasdiqlanmagan").assertExists()
        compose.onNodeWithTag("account_send_verification").performClick()
        compose.waitUntil(3_000) { fake.sent == 1 }
        compose.onNodeWithText("Xat yuborildi: talaba@example.com").assertExists()
        compose.onNodeWithTag("account_check_verification").performClick()
        compose.onNodeWithText("Hali tasdiqlanmagan. Xatdagi havolani bosing.").assertExists()
        fake.refreshTo = true
        compose.onNodeWithTag("account_check_verification").performClick()
        compose.onNodeWithText("Tasdiqlangan").assertExists()
        compose.onNodeWithTag("account_send_verification").assertDoesNotExist()
    }

    @Test fun passwordChangeChecksEverythingBeforeAskingFirebase() {
        val fake = Fake(verified = true)
        show(fake)
        compose.onNodeWithTag("account_send_verification").assertDoesNotExist()
        compose.onNodeWithTag("account_change_password").performScrollTo().performClick()
        compose.onNodeWithText("Joriy parolni kiriting.").assertExists()
        compose.onNodeWithTag("account_current").performTextInput("Notogri1!")
        compose.onNodeWithTag("account_new").performTextInput("yangi123")
        compose.onNodeWithTag("account_change_password").performScrollTo().performClick()
        compose.onNodeWithText(PASSWORD_POLICY_MESSAGE).assertExists()
        compose.onNodeWithTag("account_new").performTextReplacement("Yangi123!")
        compose.onNodeWithTag("account_repeat").performTextInput("Yangi123?")
        compose.onNodeWithTag("account_change_password").performScrollTo().performClick()
        compose.onNodeWithText("Yangi parollar mos emas.").assertExists()
        compose.onNodeWithTag("account_repeat").performTextReplacement("Yangi123!")
        compose.onNodeWithTag("account_change_password").performScrollTo().performClick()
        compose.waitUntil(3_000) { compose.onAllNodesWithText("Joriy parol noto‘g‘ri.").fetchSemanticsNodes().isNotEmpty() }
        assertNull(fake.changed)
        compose.onNodeWithTag("account_current").performTextReplacement("Eski1234!")
        compose.onNodeWithTag("account_change_password").performScrollTo().performClick()
        compose.waitUntil(3_000) { fake.changed == "Yangi123!" }
        compose.onNodeWithText("Parol o‘zgartirildi ✓").assertExists()
        compose.onNodeWithTag("account_reset").performScrollTo().performClick()
        compose.waitUntil(3_000) { fake.resets == 1 }
    }

    @Test fun wrongPasswordDoesNotDeleteTheAccount() {
        val fake = Fake(verified = true)
        val deleted = show(fake)
        compose.onNodeWithTag("account_delete").performScrollTo().performClick()
        compose.onNodeWithTag("account_delete_dialog").assertExists()
        compose.onNodeWithTag("account_delete_confirm").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("account_delete_password").performScrollTo().performTextInput("xato")
        compose.onNodeWithTag("account_delete_confirm").performScrollTo().performClick()
        compose.waitUntil(3_000) { compose.onAllNodesWithText("Joriy parol noto‘g‘ri.").fetchSemanticsNodes().isNotEmpty() }
        assertFalse(deleted()); assertEquals("never", fake.deletedWith)
    }

    @Test fun emailAccountIsDeletedWithTheRightPassword() {
        val fake = Fake(verified = true)
        val deleted = show(fake)
        compose.onNodeWithTag("account_delete").performScrollTo().performClick()
        compose.onNodeWithTag("account_delete_password").performScrollTo().performTextInput("Eski1234!")
        compose.onNodeWithTag("account_delete_confirm").performScrollTo().performClick()
        compose.waitUntil(3_000) { deleted() }
        assertEquals("Eski1234!", fake.deletedWith)
    }

    @Test fun googleAccountHasNoPasswordFieldsAndConfirmsWithGoogle() {
        val fake = Fake(usesPassword = false, usesGoogle = true)
        val deleted = show(fake, "RU")
        compose.onNodeWithText("Подтверждён").assertExists()
        compose.onNodeWithText("Вы вошли через Google. Пароль управляется в аккаунте Google.").assertExists()
        compose.onNodeWithTag("account_current").assertDoesNotExist()
        compose.onNodeWithTag("account_delete").performScrollTo().performClick()
        compose.onNodeWithTag("account_delete_password").assertDoesNotExist()
        compose.onNodeWithTag("account_delete_confirm").performScrollTo().performClick()
        compose.waitUntil(3_000) { deleted() }
        assertNull(fake.deletedWith)
    }

    @Test fun deletingAnAccountClearsItsDataOnThePhone() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uid = "deleted-student"
        FlashStore(context, uid).markStudied(10)
        QuizStore(context, uid).record("q", QuizScore(1, 1))
        PdfMarkStore(context, uid).upsert("lessons/a.pdf", PdfMark("m", 0, 0, 1, markColours[0], "izoh", 1))
        QuizStore(context, "other").record("q", QuizScore(1, 1))
        clearLocalAccountData(context, uid)
        assertTrue(FlashStore(context, uid).studyDays().isEmpty())
        assertNull(QuizStore(context, uid).best("q"))
        assertTrue(PdfMarkStore(context, uid).allMarks().isEmpty())
        assertEquals(100, QuizStore(context, "other").best("q"))     // other accounts are untouched
    }
}
