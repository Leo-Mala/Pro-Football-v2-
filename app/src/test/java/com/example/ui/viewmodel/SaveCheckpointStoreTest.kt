package com.example.ui.viewmodel

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.Player
import com.example.data.Team
import com.example.data.TransactionRecord
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SaveCheckpointStoreTest {
    @get:Rule val directory = TemporaryFolder()

    @Test
    fun capturesCommittedWalChangesAndKeepsSlotBackupsIndependent() = runBlocking {
        val databaseFile = File(directory.root, "career.db")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = Room.databaseBuilder(context, AppDatabase::class.java, databaseFile.absolutePath)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()
        val other = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val db = source.openHelper.writableDatabase
            db.query("PRAGMA journal_mode").use {
                assertTrue(it.moveToFirst())
                assertEquals("wal", it.getString(0))
            }
            db.query("PRAGMA wal_autocheckpoint=0").use { it.moveToFirst() }
            db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }

            val repository = GameRepository(source)
            val sourceSave = seedCareer(repository, "Carreira do WAL")
            val record = TransactionRecord(
                id = 8, week = 1, season = 2026, type = "RECEITA", description = "Última transação",
                amount = 600, isIncome = true, timestamp = 1234
            )
            repository.saveTransaction(record)
            assertTrue(File(databaseFile.path + "-wal").length() > 32)

            val otherRepository = GameRepository(other)
            val otherSave = seedCareer(otherRepository, "Outra carreira")
            val store = SaveCheckpointStore(directory.root)
            assertNotNull(store.capture("2", repository))
            assertNotNull(store.capture("3", otherRepository))

            val secondSlot = readSlot("2")
            assertEquals(sourceSave, secondSlot.save)
            assertEquals(listOf(record), secondSlot.transactions)
            val thirdSlot = readSlot("3")
            assertEquals(otherSave, thirdSlot.save)
            assertTrue(thirdSlot.transactions!!.isEmpty())

            repository.saveGameSave(sourceSave.copy(playerTeamId = 999))
            try {
                store.capture("2", repository)
                fail("O conteúdo inválido deveria interromper o backup.")
            } catch (_: IllegalArgumentException) {
                assertEquals(sourceSave, readSlot("2").save)
                assertEquals(otherSave, readSlot("3").save)
            }

            val updatedSave = sourceSave.copy(bankBalance = sourceSave.bankBalance + 600)
            repository.saveGameSave(updatedSave)
            assertNotNull(store.capture("2", repository))
            assertEquals(updatedSave, readSlot("2").save)
            assertEquals(otherSave, readSlot("3").save)
        } finally {
            other.close()
            source.close()
        }
    }

    @Test
    fun interruptedWriteKeepsPreviousBackup() {
        val destination = File(directory.root, "slot-2.json").apply { writeText("cópia anterior") }

        try {
            writeCheckpointAtomically(destination) {
                it.write("cópia parcial".toByteArray(Charsets.UTF_8))
                throw IOException("interrupção simulada")
            }
            fail("A falha de gravação deveria ser propagada.")
        } catch (_: IOException) {
            assertEquals("cópia anterior", destination.readText())
            assertEquals(listOf(destination.name), directory.root.list()!!.toList())
        }
    }

    private suspend fun seedCareer(repository: GameRepository, coach: String): GameSave {
        val save = GameSave(playerTeamId = 1, coachName = coach)
        repository.withTransaction {
            repository.saveGameSave(save)
            repository.saveTeams(listOf(Team(id = 1, name = "União", city = "Recife", state = "PE", division = 1)))
            repository.savePlayers(listOf(Player(id = 2, teamId = 1, name = "João", age = 22, position = "ATA", force = 70)))
        }
        return save
    }

    private fun readSlot(slotId: String): SaveManagerViewModel.SaveBackupData {
        val json = File(directory.root, "slot-$slotId.json").readText()
        return Gson().fromJson(BackupJsonValidator.parseForRestore(json), SaveManagerViewModel.SaveBackupData::class.java)
    }
}
