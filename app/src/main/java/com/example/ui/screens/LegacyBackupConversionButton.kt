package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.ui.viewmodel.BackupJsonValidator
import com.example.ui.viewmodel.LegacyBackupConverter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStreamReader

@Composable
internal fun LegacyBackupConversionButton() {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    var showConfirmation by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun report(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    val createCopy = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { destination ->
        val conversion = pending
        pending = null
        if (destination == null || conversion == null) {
            busy = false
        } else {
            scope.launch {
                try {
                    require(destination != conversion.first) { "Escolha um arquivo de destino diferente do original." }
                    withContext(Dispatchers.IO) {
                        val output = checkNotNull(resolver.openOutputStream(destination, "wt")) {
                            "Não foi possível abrir o arquivo de destino."
                        }
                        output.bufferedWriter(Charsets.UTF_8).use { it.write(conversion.second) }
                    }
                    report("Cópia convertida. O arquivo original foi preservado.")
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    report(error.localizedMessage ?: "Falha ao gravar a cópia convertida.")
                } finally {
                    busy = false
                }
            }
        }
    }

    val chooseSource = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source ->
        if (source == null) {
            busy = false
        } else {
            scope.launch {
                try {
                    val converted = withContext(Dispatchers.IO) {
                        val input = checkNotNull(resolver.openInputStream(source)) {
                            "Não foi possível abrir o backup original."
                        }
                        val json = InputStreamReader(input, Charsets.UTF_8.newDecoder()).buffered().use { reader ->
                            val buffer = CharArray(8192)
                            buildString {
                                while (true) {
                                    val count = reader.read(buffer)
                                    if (count == -1) break
                                    require(length + count <= BackupJsonValidator.MAX_JSON_CHARS) {
                                        "O backup excede o limite de 32 milhões de caracteres."
                                    }
                                    append(buffer, 0, count)
                                }
                            }
                        }
                        LegacyBackupConverter.convert(json, System.currentTimeMillis()).toString()
                    }
                    pending = source to converted
                    showConfirmation = true
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    pending = null
                    busy = false
                    report(error.localizedMessage ?: "Falha ao converter o backup.")
                }
            }
        }
    }

    if (showConfirmation) {
        fun cancel() {
            showConfirmation = false
            pending = null
            busy = false
        }
        AlertDialog(
            onDismissRequest = ::cancel,
            title = { Text("Criar cópia convertida?") },
            text = {
                Text("A cópia preserva os registros presentes no arquivo. Coleções que o formato antigo não exportava ficarão vazias. O original será preservado.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmation = false
                    createCopy.launch("backup-convertido.json")
                }) { Text("Salvar cópia") }
            },
            dismissButton = { TextButton(onClick = ::cancel) { Text("Cancelar") } }
        )
    }

    TextButton(enabled = !busy, onClick = {
        chooseSource.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
        busy = true
    }) {
        Text("Converter backup antigo em uma cópia")
    }
}
