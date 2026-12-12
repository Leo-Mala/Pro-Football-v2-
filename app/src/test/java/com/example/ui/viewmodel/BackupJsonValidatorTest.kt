package com.example.ui.viewmodel

import com.example.data.SAVE_DATABASE_VERSION
import com.example.data.ClubLegend
import com.example.data.HistoricoEvolucao
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonValidatorTest {
    private val collections = listOf("teams", "players", "fixtures", "records", "transactions",
        "installments", "loans", "legends", "offers", "orders", "historicoEvolucao")

    private fun complete() = JsonObject().apply {
        addProperty("backupVersion", 1)
        addProperty("databaseVersion", 17)
        add("save", JsonObject())
        collections.forEach { add(it, JsonArray()) }
    }

    private fun rejected(json: String) {
        assertTrue("Expected rejection: $json", runCatching { BackupJsonValidator.parse(json) }.isFailure)
    }

    @Test fun explicitEmptyCollectionsAreAcceptedByEnvelopeValidator() {
        val root = complete()
        assertEquals(root, BackupJsonValidator.parse(root.toString()))
    }

    @Test fun everyMissingNullOrWrongTypeCollectionIsRejected() {
        for (key in collections) {
            rejected(complete().apply { remove(key) }.toString())
            rejected(complete().apply { add(key, JsonNull.INSTANCE) }.toString())
            rejected(complete().apply { add(key, JsonObject()) }.toString())
            rejected(complete().apply { add(key, JsonArray().apply { add(JsonNull.INSTANCE) }) }.toString())
        }
    }

    @Test fun missingOrInvalidVersionIsRejected() {
        for (key in listOf("backupVersion", "databaseVersion")) {
            rejected(complete().apply { remove(key) }.toString())
            rejected(complete().apply { add(key, JsonPrimitive("17")) }.toString())
            rejected(complete().apply { addProperty(key, 1.5) }.toString())
        }
    }

    @Test fun malformedTruncatedAndTrailingContentAreRejected() {
        val json = complete().toString()
        listOf("", "null", "[]", json.dropLast(1), json + "{}", json.replace("\"save\"", "save")).forEach { rejected(it) }
    }

    @Test fun duplicateKeysAreRejectedAtEveryDepth() {
        val json = complete().toString()
        rejected(json.replace("\"backupVersion\":1", "\"backupVersion\":1,\"backupVersion\":2"))
        rejected(json.replace("\"save\":{}", "\"save\":{\"id\":null,\"id\":1}"))
        rejected(json.replace("\"players\":[]", """ "players":[{"atributos":{"passe":1,"pa\u0073se":2}}] """))
    }

    @Test fun restoreRejectsMissingFieldsCoercionOverflowAndUnknownData() {
        invalidRestore { getAsJsonObject("save").remove("bankBalance") }
        invalidRestore { getAsJsonObject("save").addProperty("bankBalance", "12") }
        invalidRestore { getAsJsonObject("save").add("bankBalance", JsonNull.INSTANCE) }
        invalidRestore { getAsJsonObject("save").addProperty("id", 0) }
        invalidRestore { getAsJsonObject("save").addProperty("currentWeek", 2147483648L) }
        invalidRestore { getAsJsonArray("players")[0].asJsonObject.getAsJsonObject("atributos").remove("passe") }
        invalidRestore { getAsJsonArray("loans")[0].asJsonObject.remove("status") }
        invalidRestore { add("unknownCollection", JsonArray()) }
        invalidRestore { addProperty("databaseVersion", SAVE_DATABASE_VERSION + 1) }
    }

    @Test fun restoreRejectsDuplicateIdsAndInvalidClubReferences() {
        invalidRestore { getAsJsonArray("fixtures").add(getAsJsonArray("fixtures")[0].deepCopy()) }
        invalidRestore { getAsJsonArray("transactions").add(getAsJsonArray("transactions")[0].deepCopy()) }
        invalidRestore { getAsJsonArray("installments")[0].asJsonObject.addProperty("buyerTeamId", 999) }
        invalidRestore { getAsJsonArray("legends")[0].asJsonObject.addProperty("teamId", 999) }
    }

    @Test fun restoreAcceptsNullableFieldsAndHistoricalPlayerIds() {
        val root = versionedBackup()
        root.getAsJsonArray("players")[0].asJsonObject.add("imageUrl", JsonNull.INSTANCE)
        assertEquals(root.toString(), BackupJsonValidator.parseForRestore(root.toString()).toString())
    }

    @Test fun restoreRejectsMissingOrRepeatedActiveLoanPlayersButKeepsCompletedHistory() {
        invalidRestore { getAsJsonArray("loans")[0].asJsonObject.addProperty("playerId", 999) }
        invalidRestore {
            val loans = getAsJsonArray("loans")
            loans.add(loans[0].asJsonObject.deepCopy().apply { addProperty("id", 100) })
        }

        val historical = versionedBackup()
        historical.getAsJsonArray("loans")[0].asJsonObject.apply {
            addProperty("status", "COMPLETED")
            addProperty("playerId", 999)
            addProperty("remainingWeeks", 0)
        }
        val restored = BackupJsonValidator.decodeCareer(historical.toString().reader())
        assertEquals(999L, restored.loans!!.single().playerId)
    }

    @Test fun restoreAcceptsPreviouslyExportedVersion17() {
        val root = versionedBackup().apply { addProperty("databaseVersion", 17) }
        assertEquals(17, BackupJsonValidator.parseForRestore(root.toString()).get("databaseVersion").asInt)
    }

    private fun invalidRestore(change: JsonObject.() -> Unit) {
        val root = versionedBackup().apply(change)
        assertThrows(IllegalArgumentException::class.java) { BackupJsonValidator.parseForRestore(root.toString()) }
    }

    private fun versionedBackup(): JsonObject {
        val legacy = checkNotNull(javaClass.getResourceAsStream("/backups/8e71708.json"))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val gson = Gson()
        return LegacyBackupConverter.convert(legacy, 1234).apply {
            getAsJsonArray("legends").add(gson.toJsonTree(ClubLegend(10, 1, "Jogador", "ATA")))
            getAsJsonArray("historicoEvolucao").add(
                gson.toJsonTree(HistoricoEvolucao(11, 999, "2026-01", "passe", 70, 71))
            )
        }
    }
}
