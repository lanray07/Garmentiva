# Scanner evidence intake

The app still uses `UnavailableRecognizer`. No OCR engine, care-symbol weights, class coverage or recognition accuracy is delivered by this work. `recognition/evidence.json` honestly records the missing evidence; no proposed class is enabled.

Run `python scripts/validate_recognition_evidence.py`. Exit 1 means the evidence packet is incomplete. The checked-in packet is intentionally incomplete. CI uses `--expect-blocked` to check this state without calling it a scanner success. Run `python scripts/test_recognition_evidence.py` for eight synthetic intake guard cases; these are separate from the Android/JVM product counts.

A future packet needs a versioned model identifier, unique proposed class identifiers, and seven nonempty local files under its directory, each pinned by SHA-256: `weights`, `class_map`, `data_rights`, `model_rights`, `independent_evaluation`, `safety_acceptance_policy`, and `fire_device_results`. Each artifact entry has `path` and `sha256`. Paths escaping the directory, absent or modified files, empty evidence and any runtime enablement are rejected. Keep commercially restricted weights/data out of public Git; use an authorised private packet directory with `--manifest`.

The checker validates identity and completeness only. A matching file hash does not prove truthful provenance, legal rights or meaningful evaluation. Even a structurally complete packet reports `submission_ready: false` and cannot enable runtime classes. Independent reviewers must inspect the evidence, including commercial model/data/symbol permissions, held-out garment-level splits, restrictive-class errors, uncertainty, unsupported inputs, pre-agreed safety thresholds and actual offline Fire performance. See [scanner research and gates](SCANNER_RELEASE_RESEARCH.md). No statistical thresholds or expert approvals have been invented.

The existing runtime contract and manual confirmation/deterministic safety checks remain in place. Connecting a future recognizer requires a separate reviewed implementation and tests. This intake work closes a preparation gap; it does not close the scanner release blocker.
