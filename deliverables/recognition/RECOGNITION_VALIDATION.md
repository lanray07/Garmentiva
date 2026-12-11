# Recognition validation — BLOCKED

No automatic recognition classes are enabled. No OCR, classifier, detector, trained weights or external generative-vision service is packaged. Adapter: `UnavailableRecognizer` in `core`. All byte sequences return `UNSUPPORTED` with zero care suggestions.

This behavior is intentionally independent of confidence: no arbitrary confidence threshold is used. Manual original-label entry and user attestation are distinct from model validation and manufacturer verification.

Model provenance: none. Training/evaluation dataset: none. Model/data redistribution licence: none available. Accuracy, precision, recall, false positives, false negatives, confusion matrix, inference latency and RAM: **NOT TESTED**, not 0% or 100%.

Before enabling any class: obtain authorised weights and independent representative evaluation images; keep train/evaluation splits separate; establish class-specific safety thresholds in advance with textile expertise; assess restrictive-instruction errors explicitly; test unreadable, cropped, rotated, low-light and unsupported regional labels; record latency and memory on every advertised Fire configuration. Classes missing or failing this evidence stay disabled. Model output always requires user confirmation and deterministic restrictions remain authoritative.

Image handling currently offers camera delegation, gallery import, bounded decoding, JPEG metadata stripping, 90-degree rotation, fixed centre cropping and a mean-luminance warning. Blur detection, arbitrary interactive cropping and model inference are outstanding.

The supplied-output evaluator is implemented in scripts/evaluate_recognition.py. Its 17 synthetic tests validate measurement and rejection rules only; no real model/corpus was evaluated. See docs/SCANNER_EVALUATION.md.
