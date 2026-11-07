package com.medstudy.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w411dp-h891dp-mdpi")
class GoogleSignInTest {
    @get:Rule val compose = createComposeRule()

    private fun show(language: String = "UZ", google: suspend (Context) -> Unit): () -> Boolean {
        // The screen holds an AuthRepository, so a (fake) default Firebase app must exist; no network is used.
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) com.google.firebase.FirebaseApp.initializeApp(context,
            com.google.firebase.FirebaseOptions.Builder().setApplicationId("1:1:android:1").setApiKey("test-key").setProjectId("medstudy-test").build())
        var signedIn = false
        compose.setContent { MedStudyTheme("LIGHT") {
            AuthScreen(onAuthenticated = { signedIn = true }, onGuest = {}, language = language, googleSignIn = google)
        } }
        return { signedIn }
    }

    @Test fun googleButtonSignsInWithoutEmailOrPassword() {
        var calls = 0
        val signedIn = show { calls++ }
        compose.onNodeWithTag("auth_google").performScrollTo().assertTextContains("Google orqali kirish", substring = true).performClick()
        compose.waitUntil(5_000) { signedIn() }
        assertEquals(1, calls)
    }

    @Test fun notConfiguredAndMissingAccountExplainWhatToDo() {
        var error: Exception = GoogleSignInUnavailableException()
        val signedIn = show(language = "RU") { throw error }
        compose.onNodeWithTag("auth_google").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Вход через Google ещё не настроен", substring = true).fetchSemanticsNodes().isNotEmpty() }
        error = NoCredentialException()
        compose.onNodeWithTag("auth_google").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("На телефоне нет аккаунта Google", substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertFalse(signedIn())
    }

    @Test fun closingTheAccountSheetShowsNoError() {
        val signedIn = show { throw GetCredentialCancellationException() }
        compose.onNodeWithTag("auth_google").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Google orqali kirib bo‘lmadi", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("auth_google").assertIsEnabled()
        assertFalse(signedIn())
    }

    @Test fun passwordRulesMatchTheFirebasePolicy() {
        assertFalse(passwordMeetsPolicy("abcdef12"))       // the old 6+ rule would have accepted this
        assertFalse(passwordMeetsPolicy("Abcdef12"))       // no special character
        assertFalse(passwordMeetsPolicy("Ab1!x"))          // too short
        assertTrue(passwordMeetsPolicy("Abcdef1!"))
        assertTrue(passwordMeetsPolicy("O‘quvchi2026#"))
        assertEquals(5, passwordRules.size)
    }

    @Test fun registrationTicksRulesAndRefusesAWeakPasswordBeforeAskingFirebase() {
        show { }
        compose.onNodeWithText("Hisobingiz yo‘qmi? Ro‘yxatdan o‘ting").performScrollTo().performClick()
        compose.onNodeWithText("Email").performTextInput("talaba@example.com")
        compose.onNodeWithText("Parol").performTextInput("abcdef12")
        fun state(i: Int) = compose.onNodeWithTag("password_rule_$i").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]
        assertEquals(listOf("ok", "ok", "missing", "ok", "missing"), (0..4).map { state(it) })
        compose.onNodeWithText("Parolni takrorlang").performTextInput("abcdef12")
        compose.onAllNodesWithText("Ro‘yxatdan o‘tish")[0].performScrollTo().performClick()
        compose.onNodeWithText("Parol kamida 8 belgi, katta va kichik harf, raqam va maxsus belgidan iborat bo‘lsin.").assertExists()
        compose.onNodeWithText("Parol").performTextReplacement("Abcdef1!")
        assertTrue((0..4).all { state(it) == "ok" })
    }

    @Test fun webClientIdIsReadFromGoogleServicesWhenPresent() {
        // Until the Google provider is enabled in Firebase, google-services.json has no Web client and the button explains it.
        val json = org.json.JSONObject(java.io.File("google-services.json").readText())
        val hasWebClient = json.getJSONArray("client").getJSONObject(0).optJSONArray("oauth_client")
            ?.let { arr -> (0 until arr.length()).any { arr.getJSONObject(it).optInt("client_type") == 3 } } ?: false
        val id = googleWebClientId(ApplicationProvider.getApplicationContext())
        if (hasWebClient) assertTrue(id!!.endsWith(".apps.googleusercontent.com")) else assertNull(id)
    }
}
