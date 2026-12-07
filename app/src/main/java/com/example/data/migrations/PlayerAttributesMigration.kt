package com.example.data.migrations

import androidx.sqlite.db.SupportSQLiteDatabase

// Campos @Embedded(prefix = "attr_") declarados em 0a0b77a e 13701a5.
private val embeddedAttributes = listOf(
    "reflexos", "pegada", "umContraUm", "saidaDeGol", "lancamento",
    "desarme", "marcacao", "cabeceio", "passeCurto", "cruzamento",
    "drible", "passe", "primeiroToque", "finalizacao", "chuteDeLonge",
    "controleBola", "posicionamento", "concentracao", "sangueFrio", "antecipacao",
    "bravura", "trabalhoEquipe", "decisao", "semBola", "visaoJogo",
    "criatividade", "agressividade", "lideranca", "regularidade", "agilidade",
    "impulsao", "forca", "velocidade", "aceleracao", "resistencia"
)

// As colunas do Player da versão 16 (2b01d27) coincidem com as da versão 17.
private val playerColumns = """
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `teamId` INTEGER NOT NULL, `name` TEXT NOT NULL,
    `age` INTEGER NOT NULL, `nationality` TEXT NOT NULL, `position` TEXT NOT NULL,
    `force` INTEGER NOT NULL, `energy` INTEGER NOT NULL, `moral` INTEGER NOT NULL,
    `salary` INTEGER NOT NULL, `contractDurationWeeks` INTEGER NOT NULL, `isFromAcademy` INTEGER NOT NULL,
    `careerApps` INTEGER NOT NULL, `careerGoals` INTEGER NOT NULL, `imageUrl` TEXT,
    `injuryWeeksRemaining` INTEGER NOT NULL, `suspensionWeeksRemaining` INTEGER NOT NULL, `yellowCardsAccumulated` INTEGER NOT NULL,
    `isStarter` INTEGER NOT NULL, `isOnLoan` INTEGER NOT NULL, `loanWeeksRemaining` INTEGER NOT NULL,
    `originalTeamId` INTEGER NOT NULL, `careerAssists` INTEGER NOT NULL, `careerTackles` INTEGER NOT NULL,
    `careerSaves` INTEGER NOT NULL, `ratingSum` REAL NOT NULL, `ratingCount` INTEGER NOT NULL,
    `maxHistoricalForce` INTEGER NOT NULL, `market_value` INTEGER NOT NULL, `min_price` INTEGER NOT NULL,
    `max_price` INTEGER NOT NULL, `demand_level` TEXT NOT NULL, `finishing` INTEGER NOT NULL,
    `passing` INTEGER NOT NULL, `pace` INTEGER NOT NULL, `strength` INTEGER NOT NULL,
    `vision` INTEGER NOT NULL, `defense` INTEGER NOT NULL, `scoutedLevel` INTEGER NOT NULL,
    `atributosJson` TEXT, `atributos` TEXT NOT NULL, `potential` INTEGER NOT NULL,
    `gols` INTEGER NOT NULL, `assistencias` INTEGER NOT NULL, `partidasDisputadas` INTEGER NOT NULL,
    `minutosJogados` INTEGER NOT NULL, `mediaNotas` REAL NOT NULL, `focoTreino` TEXT,
    `condicao` INTEGER NOT NULL, `evolucaoMensal` REAL NOT NULL
""".trimIndent()
private val playerColumnNames = playerColumns.split(',').map { it.substringAfter('`').substringBefore('`') }

internal fun migrateEmbeddedPlayerAttributes(db: SupportSQLiteDatabase) {
    val columns = db.query("PRAGMA table_info(`players`)").use { cursor ->
        val index = cursor.getColumnIndexOrThrow("name")
        buildSet { while (cursor.moveToNext()) add(cursor.getString(index)) }
    }
    if (columns.none { it.startsWith("attr_") }) return

    val sourceColumns = playerColumnNames.filterNot { it == "atributos" } +
        embeddedAttributes.map { "attr_$it" }
    check(columns == sourceColumns.toSet()) { "Estrutura desconhecida para atributos da versão 15." }

    val invalidAttributes = embeddedAttributes.joinToString(" OR ") {
        "typeof(`attr_$it`) <> 'integer' OR `attr_$it` NOT BETWEEN -2147483648 AND 2147483647"
    }
    db.query("SELECT 1 FROM `players` WHERE $invalidAttributes LIMIT 1").use {
        check(!it.moveToFirst()) { "Atributos históricos inválidos. Migração cancelada." }
    }

    val attributesJson = embeddedAttributes.joinToString(" || ',' || ") { attribute ->
        "'\"$attribute\":' || `attr_$attribute`"
    }
    val targetColumns = playerColumnNames.joinToString { "`$it`" }
    val sourceValues = playerColumnNames.joinToString {
        if (it == "atributos") "'{' || $attributesJson || '}'" else "`$it`"
    }
    db.execSQL("CREATE TABLE `players_migration_16` ($playerColumns)")
    db.execSQL("INSERT INTO `players_migration_16` ($targetColumns) SELECT $sourceValues FROM `players`")
    // Preserve a sequência mesmo quando o último jogador inserido já foi removido.
    db.execSQL("""
        UPDATE sqlite_sequence SET seq = MAX(seq, COALESCE(
            (SELECT seq FROM sqlite_sequence WHERE name = 'players'), 0
        )) WHERE name = 'players_migration_16'
    """.trimIndent())
    db.execSQL("""
        INSERT INTO sqlite_sequence (name, seq)
        SELECT 'players_migration_16', seq FROM sqlite_sequence WHERE name = 'players'
        AND NOT EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = 'players_migration_16')
    """.trimIndent())
    db.execSQL("DROP TABLE `players`")
    db.execSQL("ALTER TABLE `players_migration_16` RENAME TO `players`")
    db.execSQL("CREATE INDEX `index_players_teamId` ON `players` (`teamId`)")
    db.execSQL("CREATE INDEX `index_players_position` ON `players` (`position`)")
    db.execSQL("CREATE INDEX `index_players_isStarter` ON `players` (`isStarter`)")
    db.execSQL("CREATE INDEX `index_players_originalTeamId` ON `players` (`originalTeamId`)")
}
