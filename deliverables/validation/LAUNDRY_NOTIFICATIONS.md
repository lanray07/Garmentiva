# Laundry notifications — verified development checkpoint

11 December 2026, version 0.5.0/code 6, schema 3. This is not full release acceptance.

The retained Compose BOM 2025.06.01 aligns UI/Foundation/Runtime/ui-test to 1.8.3. The actual QA APK/test APK pair passed 53 cases on Fire HD 10 KFTRWI/API 28 and 53 on the owned AOSP API 36 AVD. Together with 64 fresh JVM cases, this is 170 primary successful executions and 117 distinct cases. Raw AndroidJUnitRunner streams and mechanical JSON/JUnit translations are in `device-runs`; no per-case timings were invented. No final primary failures or skips.

Separate passing checks: 11 repeated modal/timer cases, one real Android 36 POST_NOTIFICATIONS denial, one reusable-runner smoke and two native capture cases. These are not added to the primary counts. Core tests were rerun on the retained source. Release and QA lint have zero errors; remaining warnings are retained in notification-lint.json.

The new cases cover a real inexact OS alarm and manifest receiver with no open activity; persisted duplicate suppression; pause/cancel/complete/deletion suppression; extension; independent English/French notification text without garment names/costs; opt-in; selected-locale controls across recreation; notification navigation; and denied-permission behaviour that leaves the reminder unchanged. Expiry never completes a load.

## Environment and diagnostics

The Fire run kept normal system animations. Android 36 used the standard disabled-system-animation instrumentation environment. Its fingerprint is `Android/sdk_phone64_x86_64/emu64x:16/BE2A.250530.026.D1/13818094:userdebug/test-keys`, default x86_64 image revision 2, 1280x800 at 160dpi. The owned AVD is GarmentivaRelease_API36. Original animation settings were restored after testing; no AVD data was wiped.

Earlier 1.8.0 emulator runs had intermittent injected-input failures and one captured System UI ANR. Reboot and disabling animations alone did not clear all failures. The aligned 1.8.3 comparison passed both complete suites and the additional modal run. Exact upstream root cause is unproven; see docs/ANDROID36_TEST_RESEARCH.md. Earlier failed/intermediate runs are diagnostic evidence in history/v0.5-development and are not counted as successful primary runs. Condition-based UI waits now await actual Room values, ready controls and closed modals rather than assuming Compose idleness includes external work.

The personal Fire product remained version 0.2.0/code 2/UID 10826. Only QA/preview fixture data was reset or seeded. The signed product upgrade smoke used only the owned AVD and a pinned predecessor APK/certificate; it requested no clear/uninstall and preserved the package UID.

## Limits

Hardware reboot restoration, long Doze, arbitrary crash timing, other Fire models/OS versions, screen readers, large-font/narrow layouts, actual camera/voice and IAP remain unverified. Inexact alarms can be delayed. Force-stop prevents delivery until reopening. A same-deadline receipt reduces duplicates but does not promise exactly-once delivery across arbitrary crashes. See docs/LAUNDRY_NOTIFICATIONS.md.

Automatic recognition remains unavailable and no classes/models/SDKs were enabled. Rights, independent care/translation review, remaining locales, billing and all other master-brief gates still block production submission. The seven current signing checks and bounded signed upgrade smoke do not change that assessment.
