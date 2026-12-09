package com.example.ui.screens

import android.net.Uri
import android.provider.DocumentsContract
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.platform.LocalContext
import com.example.ui.viewmodel.BackupJsonValidator
import com.example.ui.viewmodel.LegacyBackupConverter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal class LegacyBackupConversionState : ViewModel() {
    var pending by mutableStateOf<Pair<Uri, File>?>(null)
        private set

    fun updatePending(conversion: Pair<Uri, File>?) {
        val previous = pending
        pending = conversion
        previous?.second?.delete()
    }

    override fun onCleared() {
        updatePending(null)
    }
}

@Composable
internal fun LegacyBackupConversionButton() {
    val conversionState = viewModel<LegacyBackupConversionState>()
    val context = LocalContext.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    var showConfirmation by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    suspend fun report(message: String) = withContext(Dispatchers.Main.immediate) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    val createCopy = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { destination ->
        val conversion = conversionState.pending
        if (destination == null || conversion == null) {
            conversionState.updatePending(null)
            busy = false
            if (destination != null) {
                scope.launch { report("Converta o backup novamente para gerar a cópia.") }
            }
        } else {
            scope.launch {
                try {
                    val source = conversion.first
                    val sameDocument = destination == source || (
                        source.authority == destination.authority &&
                            DocumentsContract.isDocumentUri(context, source) &&
                            DocumentsContract.isDocumentUri(context, destination) &&
                            DocumentsContract.getDocumentId(source) == DocumentsContract.getDocumentId(destination)
                        )
                    require(!sameDocument) { "Escolha um arquivo de destino diferente do original." }
                    withContext(Dispatchers.IO) {
                        val output = checkNotNull(resolver.openOutputStream(destination, "wt")) {
                            "Não foi possível abrir o arquivo de destino."
                        }
                        output.use { destinationStream ->
                            conversion.second.inputStream().use { it.copyTo(destinationStream) }
                        }
                    }
                    report("Cópia convertida. O arquivo original foi preservado.")
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    report(error.localizedMessage ?: "Falha ao gravar a cópia convertida.")
                } finally {
                    conversionState.updatePending(null)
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
                var staged: File? = null
                try {
                    val output = withContext(Dispatchers.IO) {
                        val temporary = File.createTempFile("legacy-backup-", ".json", context.cacheDir)
                        staged = temporary
                        temporary.bufferedWriter(Charsets.UTF_8).use { writer ->
                            val input = checkNotNull(resolver.openInputStream(source)) {
                                "Não foi possível abrir o backup original."
                            }
                            LegacyBackupConverter.convert(BackupJsonValidator.utf8(input), writer, System.currentTimeMillis())
                        }
                        temporary
                    }
                    conversionState.updatePending(source to output)
                    staged = null
                    showConfirmation = true
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    conversionState.updatePending(null)
                    busy = false
                    report(error.localizedMessage ?: "Falha ao converter o backup.")
                } finally {
                    staged?.delete()
                }
            }
        }
    }

    if (showConfirmation && conversionState.pending != null) {
        fun cancel() {
            showConfirmation = false
            conversionState.updatePending(null)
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

    TextButton(enabled = !busy && conversionState.pending == null, onClick = {
        busy = true
        chooseSource.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
    }) {
        Text("Converter backup antigo em uma cópia")
    }
}
