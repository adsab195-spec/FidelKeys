# FidelKeys Voice AI — experimental streaming Android integration
Whisper is removed from the Android build. The candidate is abdissa-png/amharic-asr-small, INT8 Zipformer transducer. Its custom export is NOT yet verified to be compatible with sherpa-onnx; do not publish until the gate and real speech tests pass.

On a networked PC with Python 3.10–3.12:

```
python -m pip install sherpa-onnx==1.12.26 huggingface_hub numpy soundfile onnx torch
python tools/voice/prepare_pack.py app/src/offline/assets/amharic-voice.zip
python tools/voice/benchmark.py sample.wav --reference "ሰላም እንዴት ናችሁ"
gradle :app:assembleStandardDebug :app:assembleOfflineRelease
```

If the gate fails, the model needs a compatible re-export or custom feature frontend; do not bypass it. Silence smoke test only checks graph execution, not recognition quality. Test 16 kHz Amharic speech, measure real-time factor, partial latency, memory and WER on device. The actual pack size is printed by the script. No model weights included in this source archive.

Standard: import the generated ZIP, or download it from the same GitHub release when built by release CI. Offline: bundled pack installs when setup opens. Both need microphone permission. Voice uses composing text for partial hypotheses and commits finalized segments. On APK update and app/keyboard startup, legacy ggml-*.bin model files (including .part and .tmp variants) are automatically removed from app-owned storage. Shared Downloads and settings are untouched. Previous streaming pack directories are removed after a replacement pack is successfully activated. Python validation uses 1.12.26; Android Maven dependency remains 1.12.24. iOS keyboard unchanged because third-party keyboards cannot directly access the microphone.

Dependency: sherpa-onnx 1.12.24 via XDcobra Maven distribution. Verify native ABI and dependency packaging on target devices. Model card lists Apache-2.0; verify upstream dataset obligations before distribution. No Android build or real model inference was performed in the editing environment.

## APK architecture
Release APKs now target arm64-v8a by default. Older 32-bit-only devices and x86 emulators are not supported by these APKs. For a local alternate build, use -PfidelAbi=armeabi-v7a or x86_64 if the dependency supports it. CI reports native library sizes.

## Smart Amharic formatting
Streaming hypotheses and final text use VoiceFormatting for ordinal numbers and punctuation. Final endpoint punctuation is heuristic, not a learned punctuation model; commas and semicolons are normalized when emitted by ASR. The IME window requests keep-screen-on only during an active voice session. No additional model or permission is required. Standalone Kotlin formatting checks passed; Android build and device tests remain required.

## Voice UI and offline startup
Offline flavor installs its bundled pack automatically on first microphone use. A dedicated permission activity requests only microphone access. Returning to the keyboard after granting permission attempts to resume dictation. The voice bar uses fixed-size controls and a wider stationary waveform. Startup stages are recorded before permission/model checks; stale session callbacks are ignored. Android build and device validation remain required; the reported exit reason alone does not identify the crash cause.
