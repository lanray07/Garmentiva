package com.garmentiva.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.garmentiva.billing.amazon.*
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.CountDownLatch

/** Shared foreground verifier. QA never delivers or fulfils; main-package LAT delivers
 * only its CSV test capability after fresh authenticated proof and trusted binding. */
internal class QaReceiptPump(private val context: Context, private val store: QaReceiptStore = QaReceiptStore(context),
    private val notifyFulfilled: ((VerifiedDelivery) -> Unit)? = null,
    private val accessChanged: (Boolean) -> Unit = {}) {
    class RestoreOwner(val credential: QaBillingCredential, val account: String, val customer: String?)
    private val handler = Handler(Looper.getMainLooper())
    private val executor = ScheduledThreadPoolExecutor(1).apply { removeOnCancelPolicy = true }
    private val journal = ReceiptJournal(QaBillingTransport.SKU, store)
    private val transport = QaBillingTransport()
    private val benefits = PremiumDeliveryStore(context)
    private val lease = PremiumAccessLease()
    @Volatile private var accessOwner: Pair<String, String>? = null
    @Volatile private var accessCredential: QaBillingCredential? = null
    private val commercial = context.packageName == "com.garmentiva.app" && context.resources.getBoolean(R.bool.commercial_lat)
    private fun clearAccess() { lease.clear(); accessOwner = null; accessCredential = null; handler.post { accessChanged(false) } }
    fun reportsAllowed(): Boolean = !deleting.get() && accessCredential?.current() == true && accessOwner?.let { lease.active(it.first, it.second) } == true
    private fun notifyOnMain(proof: VerifiedDelivery, allowed: () -> Boolean) {
        val done = CountDownLatch(1); val success = AtomicBoolean(); val expired = AtomicBoolean()
        val task = Runnable {
            try { if (!expired.get() && allowed()) { checkNotNull(notifyFulfilled).invoke(proof); success.set(true) } }
            catch (_: Exception) { /* Retain work and never acknowledge a failed SDK call. */ }
            finally { done.countDown() }
        }
        handler.post(task)
        if (!done.await(10, TimeUnit.SECONDS)) { expired.set(true); handler.removeCallbacks(task) }
        check(success.get())
    }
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
    fun customerChanged(value: String?) { generation++; customer = value; clearAccess() }
    fun resume(value: String?) { customer = value; foreground = true; wake() }
    // Stop new verification/delivery when backgrounded. Keep the bounded existing
    // lease so the system document picker can return without losing CSV access.
    // Logout, credential expiry and customer changes still invalidate immediately.
    fun pause() { foreground = false; generation++ }
    private fun current(run: Int, credential: QaBillingCredential) = !closed && !deleting.get() && run == generation && credential.current()

    /** Obtain a server-authenticated owner before asking the SDK to restore receipts. */
    fun prepareRestore(callback: (RestoreOwner?) -> Unit) {
        val run = generation
        executor.execute {
            val owner = try {
                val credential = QaBillingCredential.capture(context)
                val session = credential?.let { transport.session(it) }
                if (credential == null || session == null || !current(run, credential)) null
                else RestoreOwner(credential, session.account, session.customer)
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
        if (closed || deleting.get() || !foreground || customer == null || !queued.compareAndSet(false, true)) return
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
                    if (commercial) benefits.read()?.takeIf { it.account == session.account && it.customer == sdkCustomer }?.let {
                        journal.enqueue(session.account, UnverifiedReceipt(it.customer, it.receipt, it.sku, false)) {
                            foreground && current(run, credential) && customer == sdkCustomer
                        }
                    }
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
                } else { recoveryOwner = null; recoveryAfter = null; clearAccess() }
                for (work in journal.due(session.account, sdkCustomer, now)) {
                    if (!foreground || !current(run, credential) || customer != sdkCustomer) break
                    val verifiedSince = SystemClock.elapsedRealtime()
                    val result = transport.verify(credential, session, work.receipt)
                    if (!current(run, credential) || customer != sdkCustomer) break
                    if (result.decision == QaBillingTransport.Decision.REVOKED) {
                        clearAccess(); if (commercial) benefits.clear(); journal.removeRevoked(work)
                    } else if (commercial && notifyFulfilled != null && result.delivery != null) {
                        val proof = result.delivery
                        fun bound() = foreground && current(run, credential) && customer == sdkCustomer &&
                            session.customer == sdkCustomer && SystemClock.elapsedRealtime() - verifiedSince in 0..60_000
                        fun deliver(value: VerifiedDelivery): Boolean {
                            if (!benefits.deliver(value, ::bound)) return false
                            lease.deliver(value, verifiedSince); accessOwner = session.account to sdkCustomer; accessCredential = credential
                            handler.post { if (bound()) accessChanged(true) }
                            handler.postDelayed({ if (!reportsAllowed()) accessChanged(false) }, 180_000)
                            return true
                        }
                        // A previously reported receipt still needs fresh verification and
                        // local delivery on restart/another device, but no second SDK report.
                        if (!result.fulfilmentPending) {
                            if (deliver(proof)) journal.removeDelivered(work)
                            else journal.defer(work, System.currentTimeMillis(), true)
                            continue
                        }
                        val fulfilment = VerifiedFulfilment(QaBillingTransport.SKU, "lat",
                            identity = { if (bound()) session.account to sdkCustomer else null },
                            verify = { if (it == proof.receipt && bound()) proof else null },
                            deliverDurably = ::deliver,
                            notifyFulfilled = { receipt -> check(receipt == proof.receipt); notifyOnMain(proof, ::bound) },
                            acknowledge = { check(bound()); transport.acknowledge(credential, proof) })
                        if (fulfilment.process(work.receipt) == VerifiedFulfilment.Result.CLIENT_REPORTED) journal.removeDelivered(work)
                        else journal.defer(work, System.currentTimeMillis(), true)
                    } else journal.defer(work, System.currentTimeMillis(), result.decision == QaBillingTransport.Decision.DELIVERY_REQUIRED)
                }
            } catch (_: Exception) { /* Preserve encrypted work; never log receipts or credential errors. */ }
            finally { queued.set(false) }
        }
    }
    fun close() {
        closed = true; generation++; clearAccess(); handler.removeCallbacksAndMessages(null); executor.shutdownNow()
        synchronized(pumps) { pumps -= this }
    }
    companion object {
        private val pumps = mutableSetOf<QaReceiptPump>()
        private val deleting = AtomicBoolean()
        fun deletionInProgress(): Boolean = deleting.get()
        fun beginDeletion(context: Context): Boolean {
            if (!deleting.compareAndSet(false, true)) return false
            try { signedOut(context); return true }
            catch (_: Exception) { deleting.set(false); return false }
        }
        fun endDeletion() { deleting.set(false) }
        fun signedOut(context: Context) {
            synchronized(pumps) { pumps.forEach { it.generation++; it.customer = null; it.clearAccess() } }
            QaReceiptStore(context).clear()
            PremiumDeliveryStore(context).clear()
        }
    }
}
