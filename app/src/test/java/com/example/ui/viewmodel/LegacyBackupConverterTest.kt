package com.example.ui.viewmodel

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import com.google.gson.stream.JsonWriter

class LegacyBackupConverterTest {
    private fun fixture(revision: String): String =
        checkNotNull(javaClass.getResourceAsStream("/backups/$revision.json"))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test fun streamsALegacyBackupBeyondTheOldSizeLimit() {
        val fixture = BackupJsonValidator.parseObject(fixture("d3c42f2"))
        val template = fixture.getAsJsonArray("players")[0].asJsonObject
        val adapter = Gson().getAdapter(JsonElement::class.java)
        val directory = java.nio.file.Files.createTempDirectory("legacy-backup-volume").toFile()
        try {
            val original = directory.resolve("legacy.json")
            val converted = directory.resolve("converted.json")
            JsonWriter(original.bufferedWriter()).use { writer ->
                writer.beginObject()
                for ((key, value) in fixture.entrySet()) {
                    writer.name(key)
                    if (key == "players") {
                        writer.beginArray()
                        for (id in 1..76_320) {
                            val record = template.deepCopy().apply { addProperty("id", id) }
                            adapter.write(writer, record)
                        }
                        writer.endArray()
                    } else {
                        adapter.write(writer, value)
                    }
                }
                writer.endObject()
            }
            assertTrue(original.length() > BackupJsonValidator.MAX_JSON_CHARS)
            converted.bufferedWriter().use { writer ->
                LegacyBackupConverter.convert(original.bufferedReader(), writer, 1234)
            }
            val decoded = BackupJsonValidator.decodeCareer(converted.bufferedReader())
            assertEquals(76_320, decoded.players!!.size)
            assertEquals(76_320L, decoded.players!!.last().id)
            assertEquals(9007199254740993L, decoded.save!!.bankBalance)
            assertTrue(decoded.loans!!.isEmpty())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun bothHistoricalExportsPreserveEverySerializedCollection() {
        for (revision in listOf("d3c42f2", "8e71708")) {
            val original = fixture(revision)
            val source = BackupJsonValidator.parseObject(original)
            val converted = BackupJsonValidator.parse(LegacyBackupConverter.convert(original, 1234).toString())
            source.entrySet().forEach { (key, value) ->
                assertEquals(key, value.toString(), converted.get(key).toString())
            }
            for (key in BackupJsonValidator.collections - source.keySet()) {
                assertTrue(key, converted.getAsJsonArray(key).isEmpty)
            }
            assertEquals(1234L, converted.get("createdAt").asLong)
            assertFalse(converted.has("appVersion"))
            val backup = Gson().fromJson(converted, SaveManagerViewModel.SaveBackupData::class.java)
            assertEquals(9007199254740993L, backup.save!!.bankBalance)
            assertEquals(80, backup.players!!.single().atributos.finalizacao)
            assertEquals(if (revision == "8e71708") 1 else 0, backup.loans!!.size)
            assertEquals(if (revision == "8e71708") 1 else 0, backup.installments!!.size)
            assertThrows(IllegalArgumentException::class.java) { BackupJsonValidator.parse(original) }
        }
    }

    @Test fun partialAndModernEnvelopesAreRejectedByExplicitConversion() {
        rejected { remove("loans") }
        rejected { remove("transactions") }
        rejected { addProperty("backupVersion", 1) }
        rejected { add("legends", JsonArray()) }
        rejected { addProperty("createdAt", 1234) }
        val modern = LegacyBackupConverter.convert(fixture("8e71708"), 1234).apply {
            remove("backupVersion")
            remove("databaseVersion")
        }
        assertThrows(IllegalArgumentException::class.java) {
            LegacyBackupConverter.convert(modern.toString(), 1234)
        }
    }

    @Test fun malformedFieldsAndConflictingKeysAreRejectedBeforeConversion() {
        rejected { getAsJsonObject("save").remove("bankBalance") }
        rejected { getAsJsonObject("save").addProperty("bankBalance", "9007199254740993") }
        rejected { getAsJsonObject("save").addProperty("currentWeek", 2147483648L) }
        rejected { getAsJsonObject("save").addProperty("unmapped", 1) }
        rejected {
            getAsJsonArray("players")[0].asJsonObject.getAsJsonObject("atributos").remove("finalizacao")
        }
        val duplicate = fixture("8e71708").replace("\"bankBalance\":", "\"bankBalance\": 0, \"bankBalance\":")
        assertThrows(IllegalArgumentException::class.java) { LegacyBackupConverter.convert(duplicate, 1234) }
    }

    @Test fun duplicateIdsAndMissingClubsAreRejected() {
        rejected { getAsJsonArray("transactions").add(getAsJsonArray("transactions")[0].deepCopy()) }
        rejected { getAsJsonArray("fixtures")[0].asJsonObject.addProperty("awayTeamId", 9999) }
        rejected { getAsJsonArray("players")[0].asJsonObject.addProperty("teamId", 9999) }
        rejected { getAsJsonObject("save").addProperty("playerTeamId", 9999) }
        rejected { getAsJsonArray("installments")[0].asJsonObject.addProperty("buyerTeamId", 9999) }
        rejected { getAsJsonArray("loans")[0].asJsonObject.addProperty("ownerTeamId", 9999) }
    }

    private fun rejected(change: JsonObject.() -> Unit) {
        val root = BackupJsonValidator.parseObject(fixture("8e71708")).apply(change)
        assertThrows(IllegalArgumentException::class.java) {
            LegacyBackupConverter.convert(root.toString(), 1234)
        }
    }
}
