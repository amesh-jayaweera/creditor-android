package com.ameshjayaweera.creditor.data

import android.content.Context
import android.util.AtomicFile
import com.ameshjayaweera.creditor.domain.BackupCodec
import com.ameshjayaweera.creditor.domain.BackupData
import com.ameshjayaweera.creditor.domain.BackupRetention
import com.ameshjayaweera.creditor.domain.RemoteBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class BackupManager(
    context: Context,
    private val dao: LoanDao,
    private val settings: SettingsStore,
    private val drive: DriveClient,
) {
    private val undoFile = File(context.filesDir, "before-restore.json")
    private val uploading = Mutex()

    private suspend fun snapshot(): BackupData {
        val s = settings.current()
        return BackupData(
            createdAt = System.currentTimeMillis(),
            businessName = s.businessName,
            currency = s.currency,
            rules = s.rules,
            templates = s.templates,
            customers = dao.customers().first().map { it.toDomain() },
            loans = dao.loans().first().map { it.toDomain() },
            payments = dao.payments().first().map { it.toDomain() },
            reminderLogs = dao.reminderLogs().first().map { it.toDomain() },
        )
    }

    /** The file for "Export", protected with the backup password if one is set. */
    suspend fun export(): ByteArray = withContext(Dispatchers.Default) { BackupCodec.encode(snapshot(), settings.backupKey()) }

    fun fileName(now: Long = System.currentTimeMillis()): String =
        DriveClient.PREFIX + DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm").format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())) + ".json"

    /**
     * Returns false when there is nothing to back up. An empty book must never be uploaded: on a new phone it
     * would push out the good backups from the old one.
     */
    suspend fun backUpToDrive(): Boolean = uploading.withLock {
        withContext(Dispatchers.Default) {
            val data = snapshot()
            if (data.loans.isEmpty()) return@withContext false
            try {
                drive.upload(fileName(data.createdAt), BackupCodec.encode(data, settings.backupKey()))
                settings.setBackupResult(successAt = data.createdAt)
            } catch (e: Exception) {
                settings.setBackupResult(successAt = null)
                throw e
            }
            // Only reached once the new copy is checked. A failed clean-up doesn't make the backup itself a failure.
            runCatching {
                BackupRetention.toDelete(drive.list(), System.currentTimeMillis(), ZoneId.systemDefault()).forEach { drive.delete(it.id) }
            }
            true
        }
    }

    suspend fun remoteBackups(): List<RemoteBackup> = drive.list()
    suspend fun download(backup: RemoteBackup): ByteArray = drive.download(backup.id)

    suspend fun decode(bytes: ByteArray, password: String?): BackupData =
        withContext(Dispatchers.Default) { BackupCodec.decode(bytes, password) }

    /** Keeps a copy of what is on the phone now, then swaps in the backup. */
    suspend fun restore(data: BackupData) {
        val current = snapshot()
        withContext(Dispatchers.IO) {
            val file = AtomicFile(undoFile)
            val out = file.startWrite()
            try {
                out.write(BackupCodec.encode(current, null))
                file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out)
                throw e
            }
        }
        apply(data)
    }

    fun canUndoRestore(): Boolean = undoFile.exists()

    suspend fun undoRestore() {
        val data = withContext(Dispatchers.IO) { BackupCodec.decode(AtomicFile(undoFile).readFully(), null) }
        apply(data)
        withContext(Dispatchers.IO) { undoFile.delete() }
    }

    private suspend fun apply(data: BackupData) {
        dao.replaceAll(
            data.customers.map { it.toRow() }, data.loans.map { it.toRow() },
            data.payments.map { it.toRow() }, data.reminderLogs.map { it.toRow() },
        )
        settings.setBusiness(data.businessName, data.currency)
        settings.setRules(data.rules)
        data.templates.forEach { (type, text) -> settings.setTemplate(type, text) }
    }
}
