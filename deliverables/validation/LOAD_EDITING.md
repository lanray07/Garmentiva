# PASS — planned-load editing, version 0.4.0

64 JVM cases and all 42 Android cases passed on both physical Fire HD 10/API 28 and AOSP API 36. Archived v0.4 primary XML reports contain 106 distinct cases and 148 successful executions, with no final failures/errors/skips. The JVM suite was explicitly rerun, rather than counted from an older cached execution. Screenshot-only reruns are separate.

Eight new persistence/safety cases verify:

- Load identity survives membership replacement/reopen; name/duration persist, restrictive temperature/cycle recalculate, and garment care/history remain unchanged.
- Empty, duplicate, missing, archived, unconfirmed, hand-wash and special-instruction members reject without altering the saved load.
- Competing metadata edits reject. Membership-only edits reject stale snapshots even when every load field is identical.
- Running, paused, completed and cancelled loads cannot open an editable snapshot or accept edits. An older planned snapshot also rejects after a reminder transition.
- Fresh care restrictions and different composition signatures apply at save time; restrictions cannot be overridden in the editor.
- Invalid names and durations reject without partial writes.
- An injected SQLite trigger failure during member insertion rolls back the settings update and removed membership together.

Four new UI cases cover cancelled edits, changed membership/name/duration, empty/invalid-duration button states, archived-member removal, stale-input preservation and reopening fresh data, and a French save journey. Existing manual-label navigation exposed shared tab scroll positions; each tab now maintains a separate list state.

The initial Fire run passed 40/42 cases and exposed stale card data on reopening an editor and scroll positions transferring between tabs. Those defects were fixed before the successful complete reruns. Initial XML/logs remain in `v04-first-fire-results.xml` and `v04-first-fire-run.txt`; they are not included in the current passing primary summary.

Visual inspection also identified a keyboard covering bottom controls. The editor applies keyboard/system insets and uses numeric duration input with a Done action. An additional Fire test exposed dismissal through the activity’s keyboard controller rather than the dialog’s controller. Keyboard/focus controllers now come from inside the dialog; the test checks that the layout returns to its initial full height after Done. Keyboard-open and expanded Fire captures are inspected separately. A pre-fix image is retained under `history/v0.4-development`, and failed focused checks are retained in `v04-ime-capture-diagnostic.txt` and `v04-ime-resize-diagnostic.txt`. They are diagnostics, not passing/store evidence.

Limits: tablet landscape configurations only for new editor flows. Phone/large-font/accessibility combinations and very large wardrobe performance remain unverified. Independent safety-language review is still required. These are plans/reminders, not appliance programmes or controls; background notifications and automatic label recognition remain unavailable.

Capture execution is separate from the primary suite. One capture-only run was interrupted by early test-runner cleanup and produced six failures; `v04-interrupted-capture-diagnostic.txt` retains that run. The full 12-case capture suite was then rerun to completion and passed before collection/cleanup. It does not replace or inflate the 148 primary executions.
