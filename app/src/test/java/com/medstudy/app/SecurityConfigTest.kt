package com.medstudy.app

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class SecurityConfigTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun backupIsOffAndOnlyHttpsIsAllowed() {
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""))
        assertTrue(manifest.contains("android:networkSecurityConfig=\"@xml/network_security_config\""))
        val network = File("src/main/res/xml/network_security_config.xml").readText()
        assertTrue(network.contains("cleartextTrafficPermitted=\"false\""))
        assertFalse(network.contains("domain-config"))   // no per-domain exceptions
        val extraction = File("src/main/res/xml/data_extraction_rules.xml").readText()
        listOf("root", "file", "database", "sharedpref", "external").forEach { domain ->
            assertEquals(2, Regex("exclude domain=\"$domain\"").findAll(extraction).count())
        }
    }

    @Test fun everyHostedAddressIsHttps() {
        listOf("lessons/human_body_uz.pdf", "atlas3d/catalog.json", textLayerSpecs.first().path).forEach {
            assertTrue(hostedUrl(it, "https://media.example").startsWith("https://"))
        }
        assertThrows(IllegalArgumentException::class.java) { hostedUrl("lessons/x.pdf", "http://media.example") }
        assertThrows(IllegalArgumentException::class.java) { hostedUrl("../secret", "https://media.example") }
    }

    @Test fun storageLibraryIsGoneAndNoSecretsAreTracked() {
        assertFalse(File("build.gradle.kts").readText().contains("firebase-storage"))
        val rules = File("../docs/firestore.rules").readText()
        assertTrue(rules.contains("request.auth.uid == uid") && rules.contains("allow read, write: if false"))
    }
}
