# Opt-in voice capability validation

`-PvoiceValidation=true` includes `VoiceCapabilityTest` only in the isolated QA
instrumentation APK. It is excluded from normal tests and store captures. Compile
it with the existing configured QA public host/client values when testing on the
physical Fire, to preserve that app's authentication configuration. Do not run
all fixture tests against configured QA.

The probe checks the absence of a granted microphone permission, counts installed
delegated recognition handlers and initializes the existing default TTS engine.
It selects only English voices advertised as offline and not requiring an
installation. It requests no download, microphone input or speaker playback.
An available voice must complete asynchronous synthesis of a public safety
sentence into a private QA WAV. The test checks RIFF/WAVE structure, a nonempty
non-silent data section and the completion callback. It does not listen to or
certify pronunciation, meaning, accents or physical audio output. Provider network
activity is not measured. No paid API or new service is configured.

Unavailable initialization or no installed suitable voice produces explicit
unavailability metadata, not a successful voice-feature claim. The probe itself
can pass while synthesis is unavailable. Once a voice is selected, an engine
error or malformed/empty audio fails the test. Audio stays in the private QA
external-files area; publish only sanitized capability metadata and hashes.

Run only the opt-in class:

```powershell
python scripts/run_device_validation.py --serial G001KT0620330AWU --class-filter com.garmentiva.app.VoiceCapabilityTest --expected-tests 1 --name voice-capability
```

All other languages, real recognition, microphone routing, spoken safety-content
review and accessibility journeys need separate device validation. Touch
alternatives remain required when speech is unavailable. This probe does not
satisfy the full commercial voice acceptance criteria.

## Measured results — 12 December 2026

One explicitly filtered probe case passed on each device. On Fire HD 10 KFTRWI /
API 28, the installed `com.ivona.tts.oem` engine listed one offline English voice
and completed a 280,152-byte WAV (280,108 audio data bytes) from the current public
safety string. No delegated recognition handler was found. On the owned AOSP
API 36 emulator, TTS initialization was unavailable and no recognition handler
was found; synthesis was therefore not attempted. The successful emulator probe
records unavailability, not functioning TTS or an app fallback UI certification.

The app APK hash matches the final CSV validation artifact; the opt-in runner
has its own hash. No raw audio was copied to public deliverables or Git. Local
build, raw runner statuses, device metadata, public-string/audio hashes and
sanitized capability reports are retained under
`deliverables/validation/voice-capability/`. The first Windows invocation split
Gradle property values incorrectly; it was stopped and replaced with an explicit
argument-list invocation. This is limited capability evidence, not release
approval or 17-language speech certification.
