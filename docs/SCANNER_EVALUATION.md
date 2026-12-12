# Held-out recognition evaluation

`scripts/evaluate_recognition.py` evaluates **supplied** inference records. It does not run a model. No authorised garment holdout corpus or validated care-symbol model has been obtained; no independent garment recognition accuracy has been measured. A generic text recognizer has separately been acquired and tested for host/Fire runtime conformance; see [the offline probe](OCR_FIRE_PROBE.md). The app still returns unsupported for every image. The existing manual confirmation and deterministic restrictions are unchanged.

An evidence packet now requires nine hashed files, adding `dataset_manifest` and `predictions` to the seven intake artifacts described in [the intake guide](SCANNER_EVIDENCE_INTAKE.md). All evidence stays within the packet directory. The dataset manifest may be in a subdirectory; its image paths are relative to that manifest. Keep restricted/private material outside public Git.

Run with a complete authorised packet:

```powershell
python scripts/evaluate_recognition.py --manifest D:\PrivateEvaluation\evidence.json --output D:\PrivateEvaluation\reports\new-run.json
```

The output must be a new file. Incomplete intake, changed weights/images, conflicting identities, duplicate images, cross-split garment reuse, malformed JSON, missing outputs, unexpected IDs and invalid care fields reject the run before a report is written. Hashes identify files; they do not establish authenticity or legal rights. The CLI does not execute/download anything in an evidence packet.

Dataset schema:

```json
{
  "schema_version": 1,
  "samples": [{
    "sample_id": "stable-image-id",
    "garment_id": "stable-original-garment-id",
    "split": "evaluation",
    "image_path": "images/original.jpg",
    "image_sha256": "64 lowercase hex characters",
    "conditions": ["worn", "low-light"],
    "expected_action": "suggestion",
    "care": {
      "wash": "HAND", "max_celsius": 30, "cycle": null,
      "bleach": "FORBIDDEN", "tumble": "UNKNOWN", "iron": "FORBIDDEN"
    }
  }]
}
```

This is a **schema illustration, not ground truth or a supplied dataset**. Splits are `train`, `validation` or `evaluation`; only evaluation rows contribute metrics. All original garments must remain within a single split. Exact duplicate image bytes reject even within one split. Perceptually similar images, shared training sources and truthful garment identities still need independent audit; the tool cannot infer these from filenames or hashes. Different photos of one held-out garment are correlated: image-level counts are not independent garment-level confidence estimates.

`expected_action` is `suggestion` or `abstain`. Rejected/unreadable/unsupported examples must have `care: null`. Six explicit fields are required for suggestions. Enumerations match current core concepts; missing information is represented by `UNKNOWN` or null rather than inferred permission. This is a projection onto current care fields, not complete care-symbol/standard coverage, dot/bar detection or localisation certification.

Prediction document:

```json
{
  "model_sha256": "pinned weights hash",
  "dataset_sha256": "pinned dataset manifest hash",
  "predictions": [{
    "sample_id": "stable-image-id", "action": "abstain", "care": null
  }]
}
```

Supply exactly one actual inference result per evaluation sample. A missing result is a failed input, not an inferred abstention. `user_confirmed` and extra care/confirmation fields are rejected. Do not include held-out labels in the inference path. Actual runtime provenance and reproducibility must be reviewed separately; this tool cannot prove that predictions came from the pinned model.

Reports preserve exact matches, abstentions, sample/garment counts, field confusion cells, per-value support/precision/recall, condition breakdowns and individual hazardous cases. No precision/recall is invented for an empty denominator. Hazard counts explicitly include permissive washing, unknown/excess temperature, missed gentleness, allowed bleach/tumble/iron where forbidden or unknown, and suggestions for rejected inputs. Conservative substitutions remain visible as inexact results. These error detectors are not an exhaustive garment-damage risk assessment.

No arbitrary accuracy threshold is used. Every report keeps runtime disabled and `submission_ready: false`, even with zero observed hazards. Textile/statistical experts must define per-class thresholds, adequate independent samples and uncertainty methods **before** evaluation. Supply appropriate unknown, unreadable, conflicting, regional and damaged-label cases. Actual offline inference latency/memory and failure behaviour on supported Fire devices remain required.

`python scripts/test_recognition_evaluation.py` runs 17 synthetic regression tests. Their fake byte files and proposed outputs test the evaluator only. They are never exported as a model benchmark or included in the app's 170 primary test executions.
