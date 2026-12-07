package com.example.ui.viewmodel

import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import org.junit.Assert.assertEquals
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
}
