package com.garmentiva.app

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LaundryNotificationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: GarmentDatabase
    private var base = 0L
    private val manager get() = context.getSystemService(NotificationManager::class.java)
    private fun posted() = manager.activeNotifications.filter { it.tag?.startsWith("laundry:") == true }
    private suspend fun awaitCount(count: Int) {
        val limit = android.os.SystemClock.elapsedRealtime() + 5000
        while (posted().size != count && android.os.SystemClock.elapsedRealtime() < limit) kotlinx.coroutines.delay(50)
        assertEquals(count, posted().size)
    }
    @Before fun setup() = runBlocking {
        check(context.packageName == "com.garmentiva.app.qa")
        val denied = InstrumentationRegistry.getArguments().getString("notificationsDenied") == "true"
        if (android.os.Build.VERSION.SDK_INT >= 33 && !denied) InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        db = Room.databaseBuilder(context, GarmentDatabase::class.java, "garmentiva.db").addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
        db.dao().deleteAll()
        base = System.currentTimeMillis() - 5000
        context.getSharedPreferences("laundry_notifications", Context.MODE_PRIVATE).edit().clear().commit()
        LaundryNotifications.setEnabled(context, true)
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", "en").commit()
        assertEquals("Unexpected device notification permission", !denied, LaundryNotifications.permitted(context))
    }
    @After fun cleanup() = runBlocking {
        LaundryNotifications.setEnabled(context, false)
        db.dao().deleteAll(); LaundryNotifications.reconcile(context, db); awaitCount(0)
        db.close()
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", "en").commit()
        Unit
    }
    private suspend fun load(id: String, end: Long) = LaundryLoad(id = id, name = "Private garment name must not appear", maxCelsius = 30, cycle = "GENTLE", endsAt = base + end).also { db.dao().save(it) }

    @Test fun dueReceiptSurvivesDatabaseReopenAndDoesNotCompleteOrExposeNames() = runBlocking {
        val load = load("due", 1000)
        LaundryNotifications.reconcile(context, db, base + 2000)
        awaitCount(1)
        val notification = posted().single().notification
        assertEquals("Time to check your laundry", notification.extras.getString("android.title"))
        assertFalse(notification.extras.getString("android.text")!!.contains(load.name))
        assertEquals(load, db.dao().getLoad(load.id))
        manager.cancel("laundry:due", 0)
        db.close(); db = Room.databaseBuilder(context, GarmentDatabase::class.java, "garmentiva.db").addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
        LaundryNotifications.reconcile(context, db, base + 3000)
        awaitCount(0) // A dismissed deadline must not be re-alerted on reopen/reboot.
    }

    @Test fun staleDeliveryRespectsPauseCancellationCompletionAndDeletion() = runBlocking {
        val running = load("paused", 10000)
        db.dao().pause(running.id, base + 5000)
        val cancelled = load("cancelled", 1000); db.dao().cancel(cancelled.id)
        val complete = load("complete", 1000); db.dao().complete(complete.id)
        load("deleted", 1000); db.dao().deleteAll()
        // Recreate only the non-running records after deletion.
        db.dao().save(running.withReminder(running.reminder().pause(base + 5000)))
        db.dao().save(cancelled.withReminder(cancelled.reminder().cancel()))
        db.dao().save(complete.withReminder(complete.reminder().complete()))
        LaundryNotifications.reconcile(context, db, base + 20000)
        awaitCount(0)
    }

    @Test fun extensionCancelsOldNotificationAndNewDeadlineCanNotify() = runBlocking {
        val load = load("extended", 1000)
        LaundryNotifications.reconcile(context, db, base + 2000); awaitCount(1)
        db.dao().extend(load.id, base + 2000, 15)
        LaundryNotifications.reconcile(context, db, base + 2000); awaitCount(0)
        LaundryNotifications.reconcile(context, db, base + 902001); awaitCount(1)
        assertFalse(db.dao().getLoad(load.id)!!.completed)
    }

    @Test fun independentLoadsNotifyInSelectedFrenchAndDisableClearsAll() = runBlocking {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", "fr").commit()
        load("one", 1000); load("two", 2000)
        LaundryNotifications.reconcile(context, db, base + 3000)
        awaitCount(2)
        posted().forEach { assertEquals("Pensez à vérifier votre lessive", it.notification.extras.getString("android.title")) }
        LaundryNotifications.setEnabled(context, false)
        LaundryNotifications.reconcile(context, db, base + 4000); awaitCount(0)
    }

    @Test fun notificationsAreOptInAndDeletingRecordsCancelsPostedReminders() = runBlocking {
        context.getSharedPreferences("laundry_notifications", Context.MODE_PRIVATE).edit().clear().commit()
        assertFalse(LaundryNotifications.enabled(context))
        load("private", 1000)
        LaundryNotifications.reconcile(context, db, base + 2000); awaitCount(0)
        LaundryNotifications.setEnabled(context, true)
        LaundryNotifications.reconcile(context, db, base + 2000); awaitCount(1)
        db.dao().deleteAll()
        LaundryNotifications.reconcile(context, db, base + 3000); awaitCount(0)
        assertFalse(context.getSharedPreferences("laundry_notifications", Context.MODE_PRIVATE).all.keys.any { it.startsWith("laundry:") })
    }

    @Test fun devicePermissionDecisionNeverChangesSavedReminder() = runBlocking {
        val load = load("permission", 1000)
        LaundryNotifications.reconcile(context, db, base + 2000)
        awaitCount(if (LaundryNotifications.permitted(context)) 1 else 0)
        assertEquals(load, db.dao().getLoad(load.id))
        assertFalse(LaundryNotifications.failed(context))
    }

    @Test fun actualInexactAlarmDeliversWithoutAnOpenActivity() = runBlocking {
        val now = System.currentTimeMillis()
        load("alarm", now - base + 3000)
        LaundryNotifications.reconcile(context, db, now)
        awaitCount(0)
        // Wait on the real OS alarm and manifest receiver, rather than calling the coordinator.
        val limit = android.os.SystemClock.elapsedRealtime() + 90000
        while (posted().isEmpty() && android.os.SystemClock.elapsedRealtime() < limit) kotlinx.coroutines.delay(500)
        assertEquals("Real alarm was not delivered within 90s on this device", 1, posted().size)
        assertFalse(db.dao().getLoad("alarm")!!.completed)
    }

    @Test fun receiverReconcilesPersistedDueLoad() = runBlocking {
        load("restored", 1000)
        context.sendBroadcast(Intent(context, LaundryReminderReceiver::class.java).setAction(LaundryNotifications.ACTION))
        val limit = android.os.SystemClock.elapsedRealtime() + 10000
        while (posted().isEmpty() && android.os.SystemClock.elapsedRealtime() < limit) kotlinx.coroutines.delay(100)
        awaitCount(1)
    }
}
