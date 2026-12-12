# Offline OCR probe evidence

Two actual device runs each passed one JUnit probe containing eight synthetic model inputs. See `summary.json`, per-device `fixed-native-packaging/` raw results and capability measurements. `initial-native-parity/` retains both JNI failures before any inference. Build/conversion failures and final passes are in `build-logs/`; text encoding/colour normalization is described in the summary. These files are retained observations, not regenerated successes.

The reference manifest identifies ignored input/output tensors and model hashes. APKs and model bytes are excluded from public Git; local exact APKs are under `deliverables/android/ocr-probe/`. Source hashes use LF-normalized bytes. Static licence acquisition is recorded separately. No care instructions, garment accuracy, 17-language recognition or commercial approval follows. See [scope and reproduction](../../../docs/OCR_FIRE_PROBE.md).
