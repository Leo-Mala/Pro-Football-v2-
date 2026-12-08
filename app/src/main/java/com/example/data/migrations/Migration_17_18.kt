package com.example.data.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// 8e71708, 5887109 e f9e263a declaravam índices diferentes com version = 17.
val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        alignPlayerAndTransferOrderIndices(db)
    }
}

internal fun alignPlayerAndTransferOrderIndices(db: SupportSQLiteDatabase) {
    db.execSQL("DROP INDEX IF EXISTS `index_players_teamId`")
    db.execSQL("DROP INDEX IF EXISTS `index_players_position`")
    db.execSQL("DROP INDEX IF EXISTS `index_players_isStarter`")
    db.execSQL("CREATE INDEX IF NOT EXISTS `index_players_teamId_position_force` ON `players` (`teamId`, `position`, `force`)")
    db.execSQL("CREATE INDEX IF NOT EXISTS `index_players_teamId_isStarter` ON `players` (`teamId`, `isStarter`)")
    db.execSQL("CREATE INDEX IF NOT EXISTS `index_players_originalTeamId` ON `players` (`originalTeamId`)")
    db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfer_orders_playerId` ON `transfer_orders` (`playerId`)")
    db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfer_orders_status` ON `transfer_orders` (`status`)")
    db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfer_orders_season_week` ON `transfer_orders` (`season`, `week`)")
}
