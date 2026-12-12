# Offline Fire OCR probe — 12 December 2026

The pinned generic PP-OCRv5 mobile text recognizer executes offline in an isolated developer package on the physical KFTRWI Fire tablet (API28) and owned AOSP API36 emulator. Each device passed one JUnit probe containing eight synthetic tensors. This measures numerical conversion/runtime conformance, not garment or care-symbol accuracy. Product recognition remains disabled.

| Observation | Fire API28 | AOSP API36 |
| --- | ---: | ---: |
| Maximum absolute FP32 difference from Paddle reference | 0.0000390410 | 0.0001637936 |
| Median inference plus output-copy time, eight inputs | 150.708 ms | 71.302 ms |
| Whole-process maximum VmHWM | 220712 KiB | 236204 KiB |
| INTERNET permission | Absent | Absent |

The preselected absolute tolerance is 0.001 and all greedy CTC transcriptions must match. Timing excludes photograph capture, detection and preprocessing. Process memory includes JVM/JNI, tensors, output/reference copies and test overhead; it is not isolated model peak memory. One cold session and eight generated text crops do not establish production performance.

The cropped prohibition still produces **WASH** with a roughly 0.996 selected-token CTC score when the crop excludes **DO NOT**. A high token score cannot prove a complete label or authorize washing. No care instructions are produced, no care-symbol detector is tested, and no independent garment holdout or 17-language recognition validation exists.

## Isolation and reproducibility

`:ocr-probe` is included only with `-PocrProbe=true`. Its application ID is `com.garmentiva.ocrprobe`; it has no product dependency, camera/microphone permission or Internet permission. The test manifest also removes transitive INTERNET. The runner verifies both APK identities, target package, permissions, model hash and per-run nonce before accepting results. It installs only the separate probe packages. CI compiles this module without ignored model assets; CI does not run inference.

1. Acquire the exact publisher model revision using the existing candidate acquisition procedure. Model bytes and generated tensors remain in ignored `recognition/candidate-assets/`.
2. Use the existing host Paddle3.3.0 environment to run `scripts/probe_ocr_candidate.py --prepare-mobile-reference`. This produces eight FP32 input/output references and hashes.
3. Create a separate Windows x64 CPython3.10 environment; install `recognition/ocr-conversion-requirements.txt` with pip. It pins exact wheel hashes, including Paddle3.1.1, paddle2onnx2.1.0, ONNX1.17.0, ORT1.23.2 and NumPy1.26.4. Run `scripts/convert_ocr_candidate.py` with that environment.
4. Build with `gradlew.bat -PocrProbe=true :ocr-probe:assembleDebug :ocr-probe:assembleDebugAndroidTest` using JDK17.
5. Run `python scripts/run_ocr_device_probe.py --serial <explicit-device> --name <new-run-name>`. The owned emulator guard requires `GarmentivaRelease_API36`. Current script assumes the Windows Android SDK tools.

The converted ONNX model is 16,529,870 bytes, SHA256 `45efd6931f4d4b2671961143551886714150b669e2b0b2d6ce900e1c55972c3a`. The diagnostic package uses official `com.microsoft.onnxruntime:onnxruntime-android:1.23.2`, CPU only, two intra-op threads, one inter-op thread, BASIC optimization and telemetry disabled. Apache and ONNX Runtime notices are bundled in diagnostic test assets. Model/runtime metadata and notices are evidence to review; they do not settle training-data, care-symbol or commercial distribution rights.

## Failures retained

Conversion first failed without setuptools. Paddle3.0.0 was then rejected by the Windows converter guard; Paddle3.2.1 failed native DLL loading. Paddle3.1.1 completed conversion and all eight host parity comparisons. No vendor check was bypassed. Both first device runs failed JNI loading before inference because the runtime was packaged only in the test APK. Moving it into the separate diagnostic app and enabling legacy JNI packaging fixed those runs. Original failures and final passes are retained, not counted as successes.

See [raw device and build evidence](../deliverables/validation/ocr-fire-probe/README.md), [conversion report](../deliverables/recognition/OCR_MOBILE_CONVERSION.json), and [exact runtime inventory](../deliverables/recognition/OCR_MOBILE_RUNTIME_INVENTORY.json). No paid service was used. An authorized independent care-label corpus, symbol model, restriction-specific acceptance thresholds and safety review still block enabling automatic recognition.
