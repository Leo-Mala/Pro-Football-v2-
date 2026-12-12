package com.example

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.AppDatabase
import com.example.data.Fixture
import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.Player
import com.example.data.Team
import com.example.data.TransactionRecord
import com.example.ui.viewmodel.BackupJsonValidator
import com.example.ui.viewmodel.SaveCheckpointStore
import com.example.ui.viewmodel.captureSaveBackup
import com.example.ui.viewmodel.restoreValidatedCareerBackup
import com.example.usecase.CloseWeekUseCase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CareerRecoveryInstrumentedTest {
    @Test
    fun restoresWalCheckpointAfterAnInterruptedAttemptAndAdvancesOnlyTheRestoredCareer() {
        runBlocking(Dispatchers.IO) {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val marker = File.createTempFile("career-recovery-", ".tmp", context.cacheDir)
            val directory = File(marker.path + "-dbs")
            try {
                check(directory.mkdir())
                suspend fun withDatabase(name: String, block: suspend (AppDatabase) -> Unit) {
                    val database = Room.databaseBuilder(
                        context, AppDatabase::class.java, File(directory, name).absolutePath
                    ).setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING).build()
                    try {
                        block(database)
                    } finally {
                        database.close()
                    }
                }

                withDatabase("source.db") { sourceDb ->
                    withDatabase("destination.db") { destinationDb ->
                        val source = GameRepository(sourceDb)
                        val destination = GameRepository(destinationDb)
                        val save = GameSave(coachName = "Carreira descartável", playerTeamId = 1, currentWeek = 7)
                        val clubs = (1L..2).map {
                            Team(id = it, name = "Clube $it", city = "Cidade", state = "MG", division = 1)
                        }
                        source.withTransaction {
                            source.saveGameSave(save)
                            source.saveTeams(clubs)
                            source.savePlayers(listOf(Player(id = 10, teamId = 1, name = "Atleta", age = 23,
                                position = "ATA", force = 77, contractDurationWeeks = 18)))
                            source.saveFixtures(listOf(Fixture(id = 20, season = save.currentSeason, week = 7,
                                homeTeamId = 1, awayTeamId = 2, competitionType = "SERIE_A",
                                isPlayed = true, homeScore = 2, awayScore = 1)))
                            source.saveTransaction(TransactionRecord(id = 30, season = save.currentSeason, week = 6,
                                type = "RECEITA_SEMANAL", description = "Receita anterior", amount = 500, isIncome = true))
                        }

                        val checkpoint = SaveCheckpointStore(File(directory, "checkpoints"))
                        val captured = requireNotNull(checkpoint.capture("1", source))
                        assertTrue(File(directory, "source.db-wal").length() > 0)
                        val originalBytes = checkpoint.open("1").use { it.readBytes() }
                        fun readCheckpoint() = BackupJsonValidator.decodeCareer(
                            BackupJsonValidator.utf8(checkpoint.open("1"))
                        )

                        assertEquals(captured, readCheckpoint())
                        suspend fun snapshot(repository: GameRepository) =
                            captureSaveBackup(repository)?.copy(createdAt = captured.createdAt)

                        val sqlite = destinationDb.openHelper.writableDatabase
                        sqlite.execSQL("""
                            CREATE TRIGGER reject_restore BEFORE INSERT ON transaction_history
                            BEGIN SELECT RAISE(ABORT, 'falha simulada durante restauração'); END
                        """.trimIndent())
                        val interrupted = runCatching { restoreValidatedCareerBackup(destination, readCheckpoint()) }
                        assertTrue(interrupted.exceptionOrNull() is android.database.sqlite.SQLiteConstraintException)
                        assertFalse(destination.containsCareerData())

                        sqlite.execSQL("DROP TRIGGER reject_restore")
                        restoreValidatedCareerBackup(destination, readCheckpoint())
                        assertEquals(captured, snapshot(destination))
                        assertTrue(CloseWeekUseCase(destination).advance(save))
                        assertEquals(8, destination.getGameSave()?.currentWeek)
                        assertEquals(17, destination.getPlayer(10)?.contractDurationWeeks)

                        val restored = snapshot(destination)
                        val occupied = runCatching { restoreValidatedCareerBackup(destination, readCheckpoint()) }
                        assertTrue(occupied.exceptionOrNull()?.message.orEmpty().contains("slot contém dados"))
                        assertEquals(restored, snapshot(destination))
                        assertEquals(captured, snapshot(source))
                        assertArrayEquals(originalBytes, checkpoint.open("1").use { it.readBytes() })
                    }
                }
            } finally {
                directory.deleteRecursively()
                marker.delete()
            }
        }
    }
}
