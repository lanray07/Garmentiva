package com.garmentiva.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.garmentiva.billing.amazon.*
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Foreground QA verification only. Never grants benefits or calls Amazon fulfilment. */
internal class QaReceiptPump(private val context: Context, private val store: QaReceiptStore = QaReceiptStore(context)) {
    class RestoreOwner(val credential: QaBillingCredential, val account: String)
    private val handler = Handler(Looper.getMainLooper())
    private val executor = ScheduledThreadPoolExecutor(1).apply { removeOnCancelPolicy = true }
    private val journal = ReceiptJournal(QaBillingTransport.SKU, store)
    private val transport = QaBillingTransport()
    private val queued = AtomicBoolean()
    @Volatile private var closed = false
    @Volatile private var foreground = false
    @Volatile private var customer: String? = null
    @Volatile private var generation = 0
    private var lastRound = 0L
    private var recoveryOwner: Pair<String, String>? = null
    private var recoveryAfter: String? = null
    private var recoveryGeneration = -1
    init {
        synchronized(pumps) { pumps += this }
        executor.scheduleWithFixedDelay({ wake() }, 120, 120, TimeUnit.SECONDS)
    }
    fun customerChanged(value: String?) { generation++; customer = value }
    fun resume(value: String?) { customer = value; foreground = true; wake() }
    fun pause() { foreground = false; generation++ }
    private fun current(run: Int, credential: QaBillingCredential) = !closed && run == generation && credential.current()

    /** Obtain a server-authenticated owner before asking the SDK to restore receipts. */
    fun prepareRestore(callback: (RestoreOwner?) -> Unit) {
        val run = generation
        executor.execute {
            val owner = try {
                val credential = QaBillingCredential.capture(context)
                val session = credential?.let { transport.session(it) }
                if (credential == null || session == null || !current(run, credential)) null
                else RestoreOwner(credential, session.account)
            } catch (_: Exception) { null }
            handler.post { if (!closed && run == generation) callback(owner) }
        }
    }
    fun accept(receipt: UnverifiedReceipt, owner: RestoreOwner) {
        val run = generation
        executor.execute {
            try {
                if (!current(run, owner.credential) || customer != receipt.customer) return@execute
                journal.enqueue(owner.account, receipt) { current(run, owner.credential) && customer == receipt.customer }
                wake()
            } catch (_: Exception) { /* No fulfilment; SDK restore remains the recovery source. */ }
        }
    }
    fun wake() {
        if (closed || !foreground || customer == null || !queued.compareAndSet(false, true)) return
        executor.execute {
            try {
                if (closed || !foreground) return@execute
                val now = System.currentTimeMillis()
                if (lastRound > 0 && now - lastRound in 0..29_999) return@execute
                lastRound = now
                val run = generation; val sdkCustomer = customer ?: return@execute
                val credential = QaBillingCredential.capture(context) ?: return@execute
                val session = transport.session(credential) ?: return@execute
                if (!current(run, credential) || customer != sdkCustomer) return@execute
                if (session.customer == sdkCustomer) {
                    val owner = session.account to sdkCustomer
                    if (recoveryOwner != owner || recoveryGeneration != run) {
                        recoveryOwner = owner; recoveryAfter = null; recoveryGeneration = run
                    }
                    val page = transport.outbox(credential, session, recoveryAfter)
                    if (!foreground || !current(run, credential) || customer != sdkCustomer) return@execute
                    if (page != null) {
                        for (receipt in page.receipts) journal.enqueue(session.account, receipt) {
                            foreground && current(run, credential) && customer == sdkCustomer
                        }
                        // Advance only after durable staging; restart safely replays from the start.
                        recoveryAfter = page.next
                    }
                } else { recoveryOwner = null; recoveryAfter = null }
                for (work in journal.due(session.account, sdkCustomer, now)) {
                    if (!foreground || !current(run, credential) || customer != sdkCustomer) break
                    val result = transport.verify(credential, session, work.receipt)
                    if (!current(run, credential) || customer != sdkCustomer) break
                    if (result.decision == QaBillingTransport.Decision.REVOKED) journal.removeRevoked(work)
                    else journal.defer(work, System.currentTimeMillis(), result.decision == QaBillingTransport.Decision.DELIVERY_REQUIRED)
                    // ACTIVE remains durable pending work until real benefit delivery is installed/tested.
                    // No notification or acknowledgement may be sent from this verification-only pump.
                }
            } catch (_: Exception) { /* Preserve encrypted work; never log receipts or credential errors. */ }
            finally { queued.set(false) }
        }
    }
    fun close() {
        closed = true; generation++; handler.removeCallbacksAndMessages(null); executor.shutdownNow()
        synchronized(pumps) { pumps -= this }
    }
    companion object {
        private val pumps = mutableSetOf<QaReceiptPump>()
        fun signedOut(context: Context) {
            synchronized(pumps) { pumps.forEach { it.generation++; it.customer = null } }
            QaReceiptStore(context).clear()
        }
    }
}
