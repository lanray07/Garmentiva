# Privacy and security

Implemented controls: no INTERNET permission; no embedded credentials; no accounts/analytics; Room/private app storage; no automatic Android backup; optional delegated speech with disclosure; private file provider limited to camera cache; no exported file provider; only launcher activity exported; cleartext disabled; image bounds inspected before downsampled decoding and re-encoded without EXIF metadata; local deletion with explicit confirmation; parameterised Room queries and relational foreign keys; no client purchasing entitlement simulator.

Limits: filesystem encryption relies on Android/device configuration; no app-level encryption or biometric lock; rooted/compromised devices are outside these controls. Speech services are external device components and may process audio online. Imported/cancelled image versions can remain in private storage until all-data deletion or uninstall. Original gallery images remain under the user’s control. A local app-data deletion cannot erase external gallery originals. No backup/export path exists yet. Detailed security assessment, malicious-image fuzzing, restore validation and Fire-specific security validation are NOT TESTED.

No claim of GDPR, UK GDPR or other legal compliance is made. Release requires a reviewed privacy policy and store privacy disclosures that match final features and providers.
