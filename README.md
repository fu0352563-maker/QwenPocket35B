# QwenPocket 35B — first installable shell

This is the first Android APK shell, not a functioning 35B inference app.
It has an offline-only manifest (no INTERNET permission), Android file picker for GGUF selection, and a JNI status stub. It does NOT yet link llama.cpp, parse model tensors, or generate tokens.

Target: Android API 30+, arm64-v8a, Java 17, Android Gradle Plugin 8.7.3.
Cloud CI builds a debug APK on each push and uploads it as a GitHub Actions artifact.

Important hardware caveat: a Snapdragon 680 tablet with 8 GB RAM is extremely constrained for a 35B model. mmap does not remove the need to access all model weights and does not guarantee loading or usable speed. Full model inference is experimental and may fail.

The next engineering step is to vendor/pin a llama.cpp revision that supports the exact Qwen model architecture, then implement JNI model load, tokenizer/chat template, streaming generation, cancellation, and memory diagnostics. Do not label the app as a working AI until those tests pass.
