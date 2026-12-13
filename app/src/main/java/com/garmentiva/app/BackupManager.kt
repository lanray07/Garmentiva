package com.garmentiva.app

import android.content.Context
import android.net.Uri
import com.garmentiva.core.PortableVault
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

internal enum class BackupStatus { IDLE, BUSY, SAVED, READY, RESTORED, FAILED }

/** Retains operation ownership across rotation; never saves a passphrase in Android state. */
internal class BackupManager(context: Context, private val database: GarmentDatabase, private val scope: CoroutineScope) {
    private val app = context.applicationContext
    private val service = RecordBackup(app, database)
    val state = MutableStateFlow(BackupStatus.IDLE)
    val preview = MutableStateFlow<RecordBackup.Prepared?>(null)
    @Synchronized fun discard() {
        if (state.value != BackupStatus.BUSY) { preview.value?.discard(); preview.value = null; state.value = BackupStatus.IDLE }
    }
    @Synchronized fun fail() { if (state.value != BackupStatus.BUSY) { preview.value?.discard(); preview.value = null; state.value = BackupStatus.FAILED } }
    @Synchronized private fun start(block: suspend () -> BackupStatus) {
        if (state.value == BackupStatus.BUSY) return
        state.value = BackupStatus.BUSY
        scope.launch {
            try { state.value = withContext(Dispatchers.IO) { block() } }
            catch (cancelled: CancellationException) { state.value = BackupStatus.IDLE; throw cancelled }
            catch (_: Exception) { preview.value?.discard(); preview.value = null; state.value = BackupStatus.FAILED }
        }
    }
    fun write(uri: Uri, password: CharArray) {
        if (state.value == BackupStatus.BUSY) { password.fill('\u0000'); return }
        start {
            try {
                require(uri.scheme == "content")
                val sealed = service.export(password)
                try { checkNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(sealed); it.flush() } }
                finally { sealed.fill(0) }
                BackupStatus.SAVED
            } finally { password.fill('\u0000') }
        }
    }
    fun read(uri: Uri, password: CharArray) {
        if (state.value == BackupStatus.BUSY) { password.fill('\u0000'); return }
        start {
            try {
                require(uri.scheme == "content")
                val sealed = checkNotNull(app.contentResolver.openInputStream(uri)).use { RecordBackup.bounded(it, PortableVault.MAX_PLAIN + PortableVault.OVERHEAD) }
                val prepared = try { service.prepare(sealed, password) } finally { sealed.fill(0) }
                preview.value?.discard(); preview.value = prepared
                BackupStatus.READY
            } finally { password.fill('\u0000') }
        }
    }
    fun restore() {
        val prepared = preview.value ?: return
        start {
            try { service.restore(prepared); BackupStatus.RESTORED }
            finally { prepared.discard(); preview.value = null }
        }
    }
}
