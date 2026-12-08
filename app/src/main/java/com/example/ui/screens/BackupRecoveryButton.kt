package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.ui.viewmodel.BackupJsonValidator
import com.example.ui.viewmodel.SaveManagerViewModel
import com.example.ui.viewmodel.SaveSlot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BackupRecoveryButton(
    emptySlots: List<SaveSlot>,
    viewModel: SaveManagerViewModel,
    onRestored: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choosingSlot by rememberSaveable { mutableStateOf(false) }
    var destination by rememberSaveable { mutableStateOf<String?>(null) }
    var localSlots by remember { mutableStateOf(emptyList<String>()) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(destination) {
        if (destination != null) localSlots = viewModel.listLocalCheckpointSlots()
    }

    fun recover(restore: suspend () -> Result<Boolean>) {
        busy = true
        scope.launch {
            try {
                restore().getOrThrow()
                withContext(Dispatchers.Main.immediate) {
                    destination = null
                    onRestored()
                    Toast.makeText(context, "Carreira restaurada.", Toast.LENGTH_LONG).show()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                withContext(Dispatchers.Main.immediate) {
                    Toast.makeText(
                        context, error.localizedMessage ?: "Falha ao restaurar a carreira.", Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                busy = false
            }
        }
    }

    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val slot = destination
        if (uri != null && slot != null) {
            recover {
                val json = withContext(Dispatchers.IO) {
                    val input = checkNotNull(context.contentResolver.openInputStream(uri)) {
                        "Falha ao abrir o arquivo de backup."
                    }
                    BackupJsonValidator.read(input)
                }
                viewModel.restoreBackupInEmptySlot(slot, json)
            }
        }
    }

    TextButton(enabled = emptySlots.isNotEmpty(), onClick = { choosingSlot = true }) {
        Text("Restaurar backup em slot vazio")
    }

    if (choosingSlot) {
        AlertDialog(
            onDismissRequest = { choosingSlot = false },
            title = { Text("Escolha o slot de destino") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    emptySlots.forEach { slot ->
                        TextButton(onClick = {
                            choosingSlot = false
                            destination = slot.id
                        }) { Text("Slot ${slot.id}") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { choosingSlot = false }) { Text("Cancelar") }
            }
        )
    }

    destination?.let { slot ->
        AlertDialog(
            onDismissRequest = { if (!busy) destination = null },
            title = { Text(if (busy) "Restaurando carreira" else "Restaurar no slot $slot") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    localSlots.forEach { source ->
                        TextButton(enabled = !busy, onClick = {
                            recover { viewModel.restoreLocalCheckpoint(source, slot) }
                        }) { Text("Cópia local do slot $source") }
                    }
                    TextButton(enabled = !busy, onClick = {
                        openBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                    }) { Text("Escolher arquivo JSON") }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = { destination = null }) { Text("Cancelar") }
            }
        )
    }
}
