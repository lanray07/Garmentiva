package com.garmentiva.app

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.room.Room
import androidx.room.withTransaction
import com.garmentiva.core.ReminderStatus
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

/** One inexact alarm for the earliest pending deadline. Room remains the source of truth. */
object LaundryNotifications {
    const val CHANNEL = "laundry_reminders"
    const val ACTION = "com.garmentiva.app.LAUNDRY_REMINDER"
    const val OPEN_LAUNDRY = "open_laundry"
    private const val TAG = "laundry:"
    private val mutex = Mutex()
    private fun prefs(context: Context) = context.getSharedPreferences("laundry_notifications", Context.MODE_PRIVATE)
    fun enabled(context: Context) = prefs(context).getBoolean("enabled", false)
    fun setEnabled(context: Context, enabled: Boolean) { check(prefs(context).edit().putBoolean("enabled", enabled).commit()) }
    fun failed(context: Context) = prefs(context).getBoolean("failed", false)
    fun recordFailure(context: Context) { prefs(context).edit().putBoolean("failed", true).commit() }

    fun localized(context: Context): Context {
        val language = context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("language", "") ?: ""
        if (language.isEmpty()) return context
        return context.createConfigurationContext(Configuration(context.resources.configuration).apply {
            val locale = Locale.forLanguageTag(language); setLocale(locale); setLayoutDirection(locale)
        })
    }
    fun createChannel(context: Context) {
        val local = localized(context)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, local.getString(R.string.notifications_title), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = local.getString(R.string.notification_channel_detail)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }
        )
    }
    fun permitted(context: Context): Boolean {
        createChannel(context)
        return (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL).importance != NotificationManager.IMPORTANCE_NONE
    }
    private fun alarmIntent(context: Context) = PendingIntent.getBroadcast(context, 0,
        Intent(context, LaundryReminderReceiver::class.java).setAction(ACTION).setData(Uri.parse("garmentiva://laundry-reminders")),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    suspend fun reconcile(context: Context, database: GarmentDatabase, now: Long = System.currentTimeMillis()) = mutex.withLock {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val manager = context.getSystemService(NotificationManager::class.java)
        val preferences = prefs(context)
        try {
            alarms.cancel(alarmIntent(context))
            val allowed = enabled(context) && permitted(context)
            // Serializes the current-state check and posting with every Room load transition/deletion.
            database.withTransaction {
                val loads = database.dao().loads().first()
                val running = loads.filter { it.reminder().status == ReminderStatus.RUNNING }
                val current = running.associateBy { TAG + it.id }
                manager.activeNotifications.filter { it.tag?.startsWith(TAG) == true }.forEach { posted ->
                    val load = current[posted.tag]
                    if (!allowed || load == null || load.endsAt!! > now || posted.notification.extras.getLong("deadline") != load.endsAt)
                        manager.cancel(posted.tag, 0)
                }
                val receipts = preferences.all.keys.filter { it.startsWith(TAG) }.toSet()
                val edit = preferences.edit()
                receipts.filter { it !in current }.forEach { edit.remove(it) }
                var next: Long? = null
                if (allowed) for (load in running) {
                    val deadline = load.endsAt!!
                    if (preferences.getLong(TAG + load.id, -1) == deadline) continue
                    if (deadline > now) { next = minOf(next ?: deadline, deadline); continue }
                    val local = localized(context)
                    val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java)
                        .putExtra(OPEN_LAUNDRY, true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    manager.notify(TAG + load.id, 0, NotificationCompat.Builder(local, CHANNEL)
                        .setSmallIcon(R.drawable.ic_notification_laundry)
                        .setContentTitle(local.getString(R.string.notification_due_title))
                        .setContentText(local.getString(R.string.notification_due_body))
                        .setStyle(NotificationCompat.BigTextStyle().bigText(local.getString(R.string.notification_due_body)))
                        .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true)
                        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                        .addExtras(android.os.Bundle().apply { putLong("deadline", deadline) }).build())
                    edit.putLong(TAG + load.id, deadline)
                }
                check(edit.commit())
                next?.let { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it, alarmIntent(context)) }
            }
            preferences.edit().putBoolean("failed", false).commit()
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { preferences.edit().putBoolean("failed", true).commit() }
    }

    suspend fun reconcile(context: Context) {
        val database = Room.databaseBuilder(context.applicationContext, GarmentDatabase::class.java, "garmentiva.db")
            .addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()
        try { reconcile(context, database) } finally { database.close() }
    }
}

/** No exported app actions; boot/update/time broadcasts only rebuild from private persisted state. */
class LaundryReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(LaundryNotifications.ACTION, Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try { withTimeout(8000) { LaundryNotifications.reconcile(context.applicationContext) } }
            catch (_: Exception) { LaundryNotifications.recordFailure(context) }
            finally { pending.finish() }
        }
    }
}
