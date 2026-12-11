# Optional laundry notifications

Version 0.5.0 adds local background reminders. They are off by default. Open More, enable Laundry notifications and, on Android 13 or newer, allow the requested notification permission. The device notification settings button also exposes channel controls. Denying permission preserves all in-app reminder controls.

## Behaviour and safety

The saved Room load is authoritative. A receiver re-reads current records before posting, so a late alarm cannot complete a load or revive a paused, cancelled, completed or deleted reminder. Extending a running reminder cancels its old notification and schedules the new deadline. Explicit completion remains the user's action. Notifications contain generic text, without garment names, care restrictions, photographs or costs. Tapping opens the Laundry tab. English/French text follows the app language setting, with Android resource fallback.

One immutable, explicit PendingIntent represents the earliest pending deadline. `AlarmManager.setAndAllowWhileIdle` schedules an **inexact** local wake-up. There is no exact-alarm access, foreground service, network permission, server, push provider, recurring schedule or appliance integration. Multiple due loads receive separate notifications. Private SharedPreferences retain the last notified deadline per running load; dismissing a notification does not cause the same deadline to re-alert on reopening. Paused/finished/deleted load receipts are removed. Notification posting uses stable tags and `onlyAlertOnce` to reduce repeat alerts if the process dies between posting and recording the receipt; exactly-once delivery across arbitrary process crashes is not promised.

All successful user data actions reconcile alarms. Foreground resume and system boot, app-replacement and clock/time-zone broadcasts reconcile saved deadlines too. A process mutex and Room read transaction serialize notification decisions with current load changes. Reconciliation cancels obsolete posted notifications, cancels the previous alarm, then schedules the earliest undelivered future deadline. Disabled or blocked notifications produce no alarm; reopening after changing device settings retries reconciliation. Scheduling/storage failures are recorded and shown in More.

## Delivery limits

Android/Fire OS battery restrictions, sleep, manufacturer settings and alarm batching can delay delivery. Force-stop prevents background reminders until the app is reopened. No reminder can be delivered while a device is powered off; boot handling may surface a previously due reminder after startup. Deadlines use wall-clock time, matching the existing persisted reminder model; clock edits can move the effective wait. This feature is a prompt to check laundry, not a precise appliance timer or safety-critical alarm.

A process death immediately after committing a load change and before alarm reconciliation can defer scheduling until the next foreground/system reconciliation. Permission denial and channel blocking keep the in-app fallback available. Hardware reboot, arbitrary crash timing, long Doze sessions and manufacturer-specific restrictions require additional release validation; a test that invokes reconciliation is not proof of these environments.

## Verification

`LaundryNotificationTest` checks actual OS alarm/manifest-receiver delivery without an open activity, persisted duplicate suppression across a database reopen, current-state suppression, extension, explicit completion preservation, independent French notifications, opt-in, deletion cleanup and explicit receiver dispatch. `NotificationSettingsWorkflowTest` exercises accessible English/French opt-in controls across activity recreation. Primary API 33+ QA cases grant POST_NOTIFICATIONS to the isolated QA package through UiAutomation. A separate invocation revokes the actual QA permission and verifies suppressed delivery with unchanged saved reminder data. Tests must never target the personal product package.

The current run results and hardware limits are recorded in `deliverables/validation/LAUNDRY_NOTIFICATIONS.md`. Existing 0.4.1 signing-candidate and console evidence remain historical; a previous signed APK does not contain this feature.

Reference: [Android alarm scheduling](https://developer.android.com/develop/background-work/services/alarms), checked 11 December 2026. The guidance documents inexact scheduling and restoring alarms after boot; it does not guarantee timing on any particular Fire device.
