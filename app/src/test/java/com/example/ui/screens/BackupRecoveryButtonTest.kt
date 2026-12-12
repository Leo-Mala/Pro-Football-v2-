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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.GamePreferencesRepository
import com.example.data.GameRepository
import com.example.data.repository.GameSaveRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.LegacyBackupConverter
import com.example.ui.viewmodel.SaveManagerViewModel
import com.example.ui.viewmodel.SaveSlot
import com.example.util.DefaultDispatcherProvider
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class BackupRecoveryButtonTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val files = TemporaryFolder()

    @Test
    fun documentSelectionRestoresTheChosenEmptySlotAndPreservesSource() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val original = checkNotNull(javaClass.getResourceAsStream("/backups/8e71708.json"))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val json = LegacyBackupConverter.convert(original, 1234).toString()
        val source = files.newFile("career.json").apply { writeText(json) }
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                assertTrue(input is Array<*> && "application/json" in input)
                dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(Uri.fromFile(source)))
            }
        }
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }
        val database = Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java).build()
        try {
            val repository = GameRepository(database)
            val saves = mockk<GameSaveRepository>()
            every { saves.getRepositoryForSlot("3") } returns repository
            val preferences = mockk<GamePreferencesRepository>()
            coEvery { preferences.loadSaveSlots() } returns emptyList()
            coEvery { preferences.updateSlotMetadata(any(), any(), any(), any(), any(), any()) } returns Unit
            val viewModel = SaveManagerViewModel(application, saves, preferences, DefaultDispatcherProvider())
            val restored = AtomicBoolean()

            compose.setContent {
                MyApplicationTheme {
                    CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                        BackupRecoveryButton(listOf(SaveSlot("3", exists = false)), viewModel) {
                            restored.set(true)
                        }
                    }
                }
            }

            compose.onNodeWithText("Restaurar backup em slot vazio").performClick()
            compose.onNodeWithText("Slot 3").performClick()
            compose.onNodeWithText("Restaurar no slot 3").assertIsDisplayed()
            compose.onNodeWithText("Escolher arquivo JSON").performClick()
            compose.waitUntil(timeoutMillis = 15_000) {
                shadowOf(Looper.getMainLooper()).idle()
                restored.get() || ShadowToast.getLatestToast() != null
            }
            assertTrue(ShadowToast.getTextOfLatestToast(), restored.get())

            runBlocking {
                assertEquals(9007199254740993L, repository.getGameSave()?.bankBalance)
                assertEquals(8L, repository.getAllLoans().single().id)
            }
            assertEquals(json, source.readText())
        } finally {
            database.close()
        }
    }
}
