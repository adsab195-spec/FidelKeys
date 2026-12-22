# Offline voice typing (Android prototype)
Build with Android SDK 34, NDK 27.2.12479018, CMake 3.22.1, Git and Gradle. CMake fetches whisper.cpp v1.7.6 at build time. Runtime recognition does not require internet. No model is bundled.

1. Obtain a multilingual whisper.cpp GGML model (not an English-only model), e.g. ggml-small.bin or ggml-small-q5_1.bin from https://huggingface.co/ggerganov/whisper.cpp/tree/main . Verify the model license before redistribution. An Amharic fine-tuned Whisper checkpoint requires compatible GGML conversion before import.
2. Open the Amharic keyboard and tap Voice. Grant microphone permission and import the model through the setup screen.
3. Return to the keyboard, tap Voice, speak, then tap again to stop. The recording is capped at 30 seconds. Recognition inserts text directly. Cancel with ×.
4. Test in airplane mode, including cancellation, password fields, editor switches, denied permissions, corrupt models, low-memory devices and several Amharic accents.

This is an unbuilt prototype: no Android SDK/device available in the editing environment. Model accuracy and memory usage are not measured. No iOS integration, streaming, VAD, automatic model download or dictionary rescoring is implemented. The model loads on each recognition request and is freed afterward. The keyboard does not run inference during ordinary typing. No recorded audio is saved to disk.

## Android editions
GitHub Actions fetches the multilingual model and builds Standard and Full Offline release APKs with the same application ID and signing configuration. Standard downloads the model from Hugging Face on request; Full Offline extracts its packaged model on first voice setup without networking. Both retain manual import. The extracted model requires additional storage. For a local offline build, place ggml-small-q5_1.bin in app/src/offline/assets/ and run gradle :app:assembleOfflineRelease. Standard: gradle :app:assembleStandardRelease. Model download currently checks length, not a pinned SHA-256; no pause/resume or cancellation. No device testing performed.
