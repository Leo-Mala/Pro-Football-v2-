package com.example.ui.viewmodel

import com.google.gson.Gson
import com.google.gson.JsonObject
import java.io.Reader
import java.io.StringReader
import java.io.StringWriter
import java.io.Writer

internal object LegacyBackupConverter {
    fun convert(input: Reader, output: Writer, convertedAt: Long) =
        BackupJsonValidator.convertLegacy(input, output, convertedAt)

    fun convert(json: String, convertedAt: Long): JsonObject {
        val output = StringWriter()
        convert(StringReader(json), output, convertedAt)
        return Gson().fromJson(output.toString(), JsonObject::class.java)
    }
}
