# PASS — version 0.2.0 migration and timer validation

The 55-case JVM suite includes 13 reminder and saved-plan cases. The 20-case Android suite passed on both physical Amazon Fire HD 10 KFTRWI/API 28 and AOSP emulator/API 36. XML/logs and current test totals are retained separately.

Verified behaviors:

- A schema 1 database upgrades through the registered Room migration to schema 2 without destructive fallback.
- Garments, linked repair costs, load members, active deadlines and unknown original confirmation dates remain intact.
- Existing confirmed records receive one legacy snapshot; unknown records receive none; nonexistent prior history is not fabricated.
- Current care updates and audit revisions commit together. Stale edits reject without adding a revision or relaxing the current restriction.
- Archiving does not change the care version; all-data deletion cascades to revisions.
- A selected 30-minute reminder uses that duration. Paused remaining time survives reopening; extension and resume preserve the remaining interval.
- Cancellation persists and prevents restart; changed care blocks resume while leaving the reminder paused.
- Expiry never marks the load complete. Invalid durations, invalid transitions, excessive extension and timestamp overflow reject.
- The UI exposes history, duration, start, pause, resume, extension, cancellation confirmation and explicit completion.

Limits: reminders are displayed in-app only; no background notification delivery or appliance monitoring is implemented. Wall-clock changes can affect running deadlines. Database migration testing is not backup/restore validation. None of these tests measures automatic label recognition or garment-damage rates.
