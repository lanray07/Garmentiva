# Local OCR feasibility experiment - 12 December 2026

The pinned PP-OCRv5 mobile text recognizer now executes on the Windows x64 host
using the free PaddlePaddle 3.3.0 CPU runtime in an isolated, ignored Python 3.10
virtual environment. Eight generated plain-text crops were processed with actual
model inference. No garment photograph, external image, protected care-symbol
artwork, paid API, training service or app recognition adapter was used.

The model/config/card hashes are checked against the previously retained
publisher acquisition receipt before inference. The optional runtime's 15 exact
wheel URLs/hashes, metadata licence declarations and installed notice hashes are
retained in `deliverables/recognition/OCR_HOST_RUNTIME_INVENTORY.json`.
This inventory does not audit every bundled native dependency or authorize
redistribution. No runtime or weights enter product Android/Fire variants; the subsequent isolated diagnostic module is described below. Model licences,
care-symbol rights, training/evaluation rights and runtime notices remain separate.

The script uses the pinned model dictionary, CTC blank/repeat removal and a local
BGR/CHW float32 transform. Text lines are resized to height 48, retain aspect ratio
and receive right zero-padding to at least 320 pixels. PIL bilinear interpolation
is not claimed numerically identical to the upstream OpenCV implementation. CPU
thread count is two, GPU and oneDNN are disabled, and no alternative model is
silently downloaded. No detector or image orientation model was run. This is an
experiment, not a canonical PaddleOCR pipeline or mobile implementation.

The clean restrictive phrases were transcribed as rendered. A generated crop
that removes the words "DO NOT" from "DO NOT WASH" produced "WASH", with mean
selected CTC score approximately 0.996. The model read the remaining visible text;
this is not evidence that it misread those pixels. It demonstrates that a high
transcription score does not establish label completeness or safe wash permission.
The partially cropped case similarly returned "NOT WASH". No score is treated as
a safety confidence or mapped into a garment-care field. Blank/blur/crop fixtures
are exploratory stress cases, not representative garment ground truth.

The JSON records each exact input hash, visible/full-text distinction, raw output,
CTC score, tensor shape and one inference/output-copy timing. Do not report an
accuracy percentage from these eight generated crops. Timings are one host run,
exclude image preprocessing/input copy and cannot predict Fire latency. Peak
memory, mobile conversion, full-label detection, natural garment images, all
label languages, symbol classes and an independent acceptance holdout remain
unvalidated. Network traffic was not measured; the experiment explicitly reads
local models and generated images and makes no inference API request.

## Reproduction

Use an isolated Windows x64 CPython 3.10 environment. Install the exact experiment
wheels using `pip install --require-hashes -r recognition/ocr-host-requirements.txt`.
The hash set pins the downloaded Windows wheels; other platforms need their own
reviewed package identities. Acquire the pinned model with
`scripts/acquire_ocr_candidate.py`, then run `scripts/probe_ocr_candidate.py` using
that environment. The generator uses the installed Arial font; its hash is in the
report. Font binaries are not redistributed. Inputs and runtime stay under ignored
`recognition/candidate-assets/`. Public evidence includes the generated text crops,
results and logs, with no user garment records or photographs.

The initial seven-crop run is retained under
`deliverables/recognition/history/initial-seven-text-crops/`. The final eight-case
run and provenance are in `deliverables/recognition/OCR_HOST_FEASIBILITY.json` and
`deliverables/validation/ocr-host-feasibility/`. The first run preceded the added
explicit prohibition-loss stress case. Neither is an independent accuracy study.

## Remaining scanner release gates

Obtain authorised representative garment photographs and expert ground truth;
resolve symbol/data/runtime rights; audit class mappings and supported regional
instructions; establish class-specific acceptance criteria before evaluation;
exclude garment/augmentation/training leakage; test missed restrictions and
unreadable/conflicting inputs; and measure offline inference/failure behaviour,
latency and memory on intended Fire devices. Preserve full-label context and
require explicit human confirmation plus deterministic safety checks. All 17
launch languages require reviewed safety content. Unvalidated recognition remains
disabled and no submission approval follows from this experiment.

References: [publisher model](https://huggingface.co/PaddlePaddle/PP-OCRv5_mobile_rec/tree/682f20538d8c086cb2128e5cfac775e6c4904e85),
[official inference API](https://paddle-inference.readthedocs.io/en/master/guides/quick_start/python_demo.html),
[text-recognition documentation](https://www.paddleocr.ai/latest/en/version3.x/module_usage/text_recognition.html).

## Subsequent isolated Fire execution

The generic text candidate now passes eight synthetic tensor parity checks in a separate offline diagnostic package on the physical Fire and emulator. This supersedes earlier statements that Fire runtime execution had not occurred; it does not establish garment or care-symbol accuracy. No runtime enters a product variant. See [offline probe evidence and limitations](OCR_FIRE_PROBE.md).
