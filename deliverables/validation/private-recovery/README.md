# Actual owner recovery follow-up — 13 December 2026

Saved-file recovery and the encrypted Fire copy now pass. The owner re-entered
the existing phrase in the local window; the saved signing key passed a recovered
sign/verify challenge without Windows DPAPI. The saved record/photo vault passed
the real Android importer/exporter in an isolated QA database. Three encrypted
vaults were copied to a new Fire Downloads folder and pulled back for SHA-256
comparison. Re-running the copy command verifies the existing copies without
overwriting them or creating duplicates.

See [observed outcomes](preservation-status.json) and
[actual saved-vault rehearsal output](saved-vault-restore-instrumentation.txt).
The public output omits personal record contents, subjects, archive hashes,
paths, key material and recovery phrases. The personal app was stopped for a
consistent snapshot; the owner must reopen it to resume its reminders.

The original private rehearsal failed during authenticated decryption, before
record parsing. A synthetic `bytes(range(256))*32` transfer reproduced truncation:
8,192 bytes sent through raw ADB shell stdin became 26 remote bytes. ASCII armor,
private decoding and exact readback delivered all 8,192 bytes. No cryptographic
algorithm or care validation rule was weakened. See the
[before-fix result](before-transfer-fix.txt), [transport reproduction](synthetic-transfer-reproduction.json)
and [three host boundary tests](transport-host-tests.txt).

The updated QA test APK passed [12 synthetic Fire backup cases](fire-qa-results.json).
The [main APK preservation guard](main-installation-guard.json) remained green.
The resume option reuses the original encrypted vaults and phrase; no new key or
phrase is required after a private-test failure.

The [later isolated original rollback rehearsal](../original-rollback/README.md)
also passed. No personal Fire clear, uninstall, replacement or physical rollback
occurred. Signing identity adoption and exact physical migration approval remain
separate decisions. A saved record/photo backup does not transfer Android
Keystore keys, credentials, Premium grants or account/store bindings.

All 17 launch languages remain required; 357 human care-safety decisions remain
pending. Recognition and checkout stay disabled. Live LAT purchase, restore and
fulfilment remain untested. This checkpoint uses no paid service or overage.
