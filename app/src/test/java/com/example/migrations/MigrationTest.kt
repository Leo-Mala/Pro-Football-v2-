package com.example.migrations

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.Atributos
import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.Player
import com.example.data.PlayerLoan
import com.example.data.SAVE_DATABASE_VERSION
import com.example.data.TransferInstallment
import com.example.data.Team
import com.example.data.TransactionRecord
import com.example.data.TransferOrder
import com.example.data.migrations.MIGRATION_14_15
import com.example.data.migrations.MIGRATION_15_16
import com.example.data.migrations.MIGRATION_16_17
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {

    private inline fun <T> AppDatabase.useDatabase(block: (AppDatabase) -> T): T =
        try {
            block(this)
        } finally {
            close()
        }

    @Test
    fun roomOpensVersion16AndPreservesRows() = runBlocking {
        verifyRoomMigration(16)
    }

    @Test
    fun roomOpensVersion15AndPreservesEmbeddedAttributes() = runBlocking {
        verifyRoomMigration(15)
    }

    @Test
    fun roomOpensVersion17WithOriginalIndices() = runBlocking {
        verifyRoomMigration(17, oldPlayerIndices = true, oldOrderIndices = true)
    }

    @Test
    fun roomOpensVersion17WithOnlyUpdatedPlayerIndices() = runBlocking {
        verifyRoomMigration(17, oldOrderIndices = true)
    }

    @Test
    fun roomOpensVersion17WithBothUpdatedIndices() = runBlocking {
        verifyRoomMigration(17)
    }

    private suspend fun verifyRoomMigration(
        sourceVersion: Int,
        oldPlayerIndices: Boolean = sourceVersion < 17,
        oldOrderIndices: Boolean = sourceVersion < 17
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-$sourceVersion-${UUID.randomUUID()}.db"
        fun open() = AppDatabase.buildDatabaseWithName(context, name)

        val save = GameSave(playerTeamId = 42, bankBalance = 123456789)
        val team = Team(id = 42, name = "União", city = "Recife", state = "PE", division = 1)
        val gson = Gson()
        val attributeValues = gson.toJsonTree(Atributos()).asJsonObject.apply {
            keySet().sorted().forEachIndexed { index, field -> addProperty(field, index + 51) }
        }
        val player = Player(
            id = 81, teamId = 42, name = "João", age = 21, position = "ATA", force = 72,
            atributos = gson.fromJson(attributeValues, Atributos::class.java), atributosJson = "{\"passe\":49}"
        )
        val transaction = TransactionRecord(
            id = 12, week = 1, season = 2026, type = "VENDA", description = "Receita",
            amount = 350000, isIncome = true, timestamp = 123
        )
        val order = TransferOrder(
            id = 19, type = "VENDA", playerId = 81, sellerTeamId = 42,
            playerName = "João", playerPosition = "ATA", playerForce = 72, offeredPrice = 250000,
            demandLevel = "medium", status = "pending", week = 1, season = 2026, timestamp = 123
        )
        val installment = TransferInstallment(
            id = 23, playerId = 81, buyerTeamId = 42, sellerTeamId = 43,
            totalAmount = 900, downPayment = 300, installmentAmount = 300,
            totalInstallments = 2, remainingInstallments = 1, nextDueWeek = 2, season = 2026
        )
        val loan = PlayerLoan(
            id = 31, playerId = 81, ownerTeamId = 43, borrowerTeamId = 42,
            startSeason = 2026, startWeek = 1, durationWeeks = 4, remainingWeeks = 3,
            weeklyFee = 75, buyoutOptionPrice = 1500
        )
        try {
            open().useDatabase { database ->
                val repo = GameRepository(database)
                repo.saveGameSave(save)
                repo.saveTeams(listOf(team))
                repo.savePlayers(listOf(player))
                repo.saveTransaction(transaction)
                repo.saveOrder(order)
                val db = database.openHelper.writableDatabase

                if (sourceVersion < 17) {
                    db.execSQL("DROP TABLE `transfer_installments`")
                    db.execSQL("DROP TABLE `player_loans`")
                } else {
                    repo.saveInstallments(listOf(installment))
                    repo.saveLoans(listOf(loan))
                }
                if (oldPlayerIndices) {
                    db.execSQL("DROP INDEX `index_players_teamId_position_force`")
                    db.execSQL("DROP INDEX `index_players_teamId_isStarter`")
                }
                if (oldOrderIndices) {
                    db.execSQL("DROP INDEX `index_transfer_orders_playerId`")
                    db.execSQL("DROP INDEX `index_transfer_orders_status`")
                    db.execSQL("DROP INDEX `index_transfer_orders_season_week`")
                }
                if (sourceVersion == 15) {
                    // 0a0b77a e 13701a5 declaravam Atributos embutido em players.
                    val createSql = db.query("SELECT sql FROM sqlite_master WHERE name = 'players'").use {
                        check(it.moveToFirst())
                        it.getString(0)
                    }
                    val attributeColumns = attributeValues.keySet().joinToString { "`attr_$it` INTEGER NOT NULL" }
                    db.execSQL(createSql.substringAfter('(').let {
                        "CREATE TABLE players_15 (" + it.replace("`atributos` TEXT NOT NULL", attributeColumns)
                    })
                    val originalColumns = db.query("PRAGMA table_info(`players`)").use { cursor ->
                        val nameIndex = cursor.getColumnIndexOrThrow("name")
                        buildList {
                            while (cursor.moveToNext()) add(cursor.getString(nameIndex))
                        }.filterNot { it == "atributos" }
                    }
                    val ordinaryColumns = originalColumns.joinToString { "`$it`" }
                    val embeddedColumns = attributeValues.keySet().joinToString { "`attr_$it`" }
                    val embeddedValues = attributeValues.entrySet().joinToString { it.value.asInt.toString() }
                    db.execSQL(
                        "INSERT INTO players_15 ($ordinaryColumns, $embeddedColumns) " +
                            "SELECT $ordinaryColumns, $embeddedValues FROM players"
                    )
                    db.execSQL("DROP TABLE `players`")
                    db.execSQL("ALTER TABLE `players_15` RENAME TO `players`")
                }
                if (oldPlayerIndices) {
                    db.execSQL("CREATE INDEX `index_players_teamId` ON `players` (`teamId`)")
                    db.execSQL("CREATE INDEX `index_players_position` ON `players` (`position`)")
                    db.execSQL("CREATE INDEX `index_players_isStarter` ON `players` (`isStarter`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_players_originalTeamId` ON `players` (`originalTeamId`)")
                }
                db.execSQL("UPDATE sqlite_sequence SET seq = 999 WHERE name = 'players'")
                db.execSQL("DROP TABLE `room_master_table`")
                db.version = sourceVersion
            }

            open().useDatabase { database ->
                val repo = GameRepository(database)
                assertEquals(SAVE_DATABASE_VERSION, database.openHelper.writableDatabase.version)
                assertEquals(save, repo.getGameSave())
                assertEquals(listOf(team), repo.getAllTeams())
                assertEquals(listOf(player), repo.getAllPlayers())
                database.openHelper.writableDatabase.query("SELECT seq FROM sqlite_sequence WHERE name = 'players'").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(999L, it.getLong(0))
                }
                assertEquals(listOf(transaction), repo.getAllTransactions())
                assertEquals(listOf(order), repo.getOrders())
                assertEquals(if (sourceVersion == 17) listOf(installment) else emptyList(), repo.getAllInstallments())
                assertEquals(if (sourceVersion == 17) listOf(loan) else emptyList(), repo.getAllLoans())
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun unsupportedVersionLeavesOriginalDatabaseIntact() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-unsupported-${UUID.randomUUID()}.db"
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(13) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    // Marcador sintético para verificar integridade, sem representar um schema histórico.
                    db.execSQL("CREATE TABLE marker (value TEXT NOT NULL)")
                    db.execSQL("INSERT INTO marker VALUES ('original')")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                    error("A versão do arquivo original mudou.")
            }).build()
        val factory = FrameworkSQLiteOpenHelperFactory()
        try {
            factory.create(config).use { assertEquals(13, it.writableDatabase.version) }
            AppDatabase.buildDatabaseWithName(context, name).useDatabase { database ->
                val failure = assertThrows(IllegalStateException::class.java) {
                    database.openHelper.writableDatabase
                }
                assertTrue(failure.message.orEmpty().contains("from 13 to $SAVE_DATABASE_VERSION"))
            }
            factory.create(config).use { helper ->
                assertEquals(13, helper.writableDatabase.version)
                helper.writableDatabase.query("SELECT value FROM marker").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("original", it.getString(0))
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun testMigrationChainFrom14To17() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(14) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `game_save` (`id` INTEGER PRIMARY KEY NOT NULL, `coachName` TEXT NOT NULL, `coachReputation` INTEGER NOT NULL, `currentWeek` INTEGER NOT NULL, `currentSeason` INTEGER NOT NULL, `playerTeamId` INTEGER NOT NULL, `bankBalance` INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `teams` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `city` TEXT NOT NULL, `state` TEXT NOT NULL, `country` TEXT NOT NULL, `division` INTEGER NOT NULL, `rating` INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `players` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `teamId` INTEGER NOT NULL, `name` TEXT NOT NULL, `age` INTEGER NOT NULL, `position` TEXT NOT NULL, `force` INTEGER NOT NULL)")
                    // Tabela mínima para exercitar os índices na última etapa da cadeia.
                    db.execSQL("CREATE TABLE `transfer_orders` (`playerId` INTEGER, `status` TEXT, `season` INTEGER, `week` INTEGER)")
                    db.execSQL("ALTER TABLE `players` ADD COLUMN `isStarter` INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE `players` ADD COLUMN `originalTeamId` INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `transaction_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `week` INTEGER NOT NULL, `season` INTEGER NOT NULL, `type` TEXT NOT NULL, `description` TEXT NOT NULL, `amount` INTEGER NOT NULL, `isIncome` INTEGER NOT NULL)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val factory = FrameworkSQLiteOpenHelperFactory()
        val openHelper = factory.create(config)
        val db = openHelper.writableDatabase

        // 1. Inserir dados pré-migração na V14
        db.execSQL("INSERT INTO game_save (id, coachName, coachReputation, currentWeek, currentSeason, playerTeamId, bankBalance) VALUES (1, 'Técnico Migração', 50, 1, 2026, 100, 5000000)")
        db.execSQL("INSERT INTO teams (id, name, city, state, country, division, rating) VALUES (100, 'Time Migração', 'Cidade', 'MG', 'Brasil', 1, 75)")
        db.execSQL("INSERT INTO players (id, teamId, name, age, position, force) VALUES (1001, 100, 'Jogador Migração', 25, 'MEI', 80)")
        db.execSQL("INSERT INTO transaction_records (week, season, type, description, amount, isIncome) VALUES (1, 2026, 'TICKET', 'Venda de Ingressos', 50000, 1)")

        // 2. Executar Migração 14 -> 15
        MIGRATION_14_15.migrate(db)

        val cursorHistory = db.query("SELECT COUNT(*) FROM transaction_history")
        assertTrue(cursorHistory.moveToFirst())
        assertEquals("Deve migrar 1 registro para transaction_history", 1, cursorHistory.getInt(0))
        cursorHistory.close()

        // 3. Executar Migração 15 -> 16
        MIGRATION_15_16.migrate(db)

        // 4. Executar Migração 16 -> 17
        MIGRATION_16_17.migrate(db)

        val cursorInstallments = db.query("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='transfer_installments'")
        assertTrue(cursorInstallments.moveToFirst())
        assertEquals(1, cursorInstallments.getInt(0))
        cursorInstallments.close()

        val cursorLoans = db.query("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='player_loans'")
        assertTrue(cursorLoans.moveToFirst())
        assertEquals(1, cursorLoans.getInt(0))
        cursorLoans.close()

        db.query("SELECT coachName, bankBalance, playerTeamId FROM game_save WHERE id=1").use {
            assertTrue(it.moveToFirst())
            assertEquals("Técnico Migração", it.getString(0))
            assertEquals(5000000L, it.getLong(1))
            assertEquals(100L, it.getLong(2))
        }
        db.query("SELECT name, teamId, force FROM players WHERE id=1001").use {
            assertTrue(it.moveToFirst())
            assertEquals("Jogador Migração", it.getString(0))
            assertEquals(100L, it.getLong(1))
            assertEquals(80, it.getInt(2))
        }
        db.query("SELECT name FROM teams WHERE id=100").use {
            assertTrue(it.moveToFirst())
            assertEquals("Time Migração", it.getString(0))
        }
        openHelper.close()
    }
}
