package com.example.ui.screens

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.BackupJsonValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class LegacyBackupConversionButtonTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val files = TemporaryFolder()

    @Test
    fun recoveringCompositionWhileDestinationPickerIsOpenPreservesConversion() {
        val legacyJson = checkNotNull(javaClass.getResourceAsStream("/backups/8e71708.json"))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val original = files.newFile("original.json").apply { writeText(legacyJson) }
        val destination = files.newFile("converted.json")
        var destinationRequest: Int? = null
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                when (contract) {
                    is ActivityResultContracts.OpenDocument ->
                        dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(Uri.fromFile(original)))
                    is ActivityResultContracts.CreateDocument -> destinationRequest = requestCode
                    else -> error("Contrato de documentos inesperado.")
                }
            }
        }
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    LegacyBackupConversionButton()
                }
            }
        }

        compose.onNodeWithText("Converter backup antigo em uma cópia").performClick()
        compose.waitUntil(timeoutMillis = 15_000) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.onAllNodes(androidx.compose.ui.test.hasText("Salvar cópia")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Salvar cópia").performClick()
        assertNotNull(destinationRequest)

        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            registry.dispatchResult(
                checkNotNull(destinationRequest),
                Activity.RESULT_OK,
                Intent().setData(Uri.fromFile(destination))
            )
        }
        compose.waitUntil(timeoutMillis = 15_000) {
            shadowOf(Looper.getMainLooper()).idle()
            ShadowToast.getLatestToast() != null
        }

        assertEquals("Cópia convertida. O arquivo original foi preservado.", ShadowToast.getTextOfLatestToast())
        val converted = BackupJsonValidator.parseForRestore(destination.readText())
        assertEquals(9007199254740993L, converted.getAsJsonObject("save").get("bankBalance").asLong)
        assertEquals(legacyJson, original.readText())
    }
}
