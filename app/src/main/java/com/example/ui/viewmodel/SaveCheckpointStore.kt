package com.example.ui.viewmodel

import android.content.Context
import com.example.data.GameRepository
import com.example.ui.viewmodel.SaveManagerViewModel.SaveBackupData
import com.google.gson.Gson
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream

internal suspend fun captureSaveBackup(repository: GameRepository): SaveBackupData? =
    repository.withTransaction {
        val save = repository.getGameSave() ?: return@withTransaction null
        SaveBackupData(
            save = save,
            teams = repository.getAllTeams(),
            players = repository.getAllPlayers(),
            fixtures = repository.getAllFixtures(),
            records = repository.getAllHistoricalRecords(),
            transactions = repository.getAllTransactions(),
            installments = repository.getAllInstallments(),
            loans = repository.getAllLoans(),
            legends = repository.getAllLegends(),
            offers = repository.getAllOffers(),
            orders = repository.getOrders(),
            historicoEvolucao = repository.getAllHistorico()
        )
    }

internal class SaveCheckpointStore(private val directory: File) {
    suspend fun capture(slotId: String, repository: GameRepository): SaveBackupData? = writeMutex.withLock {
        val destination = fileForSlot(slotId)
        val backup = captureSaveBackup(repository) ?: return@withLock null
        check(directory.isDirectory || directory.mkdirs()) { "Falha ao criar a pasta de backups locais." }
        writeCheckpointAtomically(destination, validate = { temporary ->
            BackupJsonValidator.validateCareer(BackupJsonValidator.utf8(temporary.inputStream()))
        }) { output ->
            val writer = output.bufferedWriter(Charsets.UTF_8)
            Gson().toJson(backup, SaveBackupData::class.java, writer)
            writer.flush()
        }

        backup
    }

    fun availableSlots(): List<String> = slotIds.filter { fileForSlot(it).isFile }

    fun open(slotId: String) = fileForSlot(slotId).inputStream()

    private fun fileForSlot(slotId: String): File {
        require(slotId in slotIds) { "Slot de carreira inválido." }
        return File(directory, "slot-$slotId.json")
    }

    companion object {
        private val writeMutex = Mutex()
        private val slotIds = (1..SaveManagerViewModel.MAX_SAVE_SLOTS).map { it.toString() }

        fun forApplication(context: Context) = SaveCheckpointStore(File(context.filesDir, "career-backups"))
    }
}


// A publicação ocorre somente depois que os bytes foram gravados e sincronizados.
internal fun writeCheckpointAtomically(
    destination: File,
    validate: (File) -> Unit = {},
    write: (FileOutputStream) -> Unit
) {
    val temporary = File.createTempFile(destination.nameWithoutExtension + "-", ".tmp", destination.parentFile)
    try {
        FileOutputStream(temporary).use {
            write(it)
            it.fd.sync()
        }
        validate(temporary)
        // O armazenamento interno do Android usa rename atômico dentro do mesmo diretório.
        check(temporary.renameTo(destination)) { "Falha ao publicar a cópia de segurança." }
    } finally {
        if (temporary.exists()) temporary.delete()
    }
}
