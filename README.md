# POVIA

Android voice assistant project with:
- Jetpack Compose interface (existing visual layout retained)
- Fully on-device speech-to-text using Vosk (no Android/Google speech-recognition service)
- Persian and English offline recognition models
- User-recorded voice phrase library for Persian and English; recordings are stored privately on the phone
- Wake phrase detection for “POVIA” / “پویا” while the app is open
- Existing optional secure AI backend and local demo replies

## Important: one-time model setup

The recognition engine itself works offline, but its language model files must be packaged into the APK. The model files are large and are not source code. They are not included in this source archive because the build environment used to prepare it had no access to the model download hosts.

Before building, run **one** of these scripts from the project root:

- Windows PowerShell: `powershell -ExecutionPolicy Bypass -File .\scripts\download_models.ps1`
- Linux/macOS: `bash ./scripts/download_models.sh`

The scripts download the official Vosk small Persian model (~53 MB) and small US English model (~40 MB), then place them in `app/src/main/assets/model-fa` and `app/src/main/assets/model-en`. Rebuild the app after that. The models are packaged inside the APK, so speech recognition does not need internet after installation.

Model information and licenses:
- Persian: `vosk-model-small-fa-0.42` (Apache 2.0)
- English: `vosk-model-small-en-us-0.15` (Apache 2.0)
- Vosk Android library: Apache 2.0

## Android setup

1. Open the `POVIA` folder in Android Studio.
2. Run the model setup script above once.
3. Let Gradle sync, then build and install the app.
4. Grant microphone permission.
5. Select Persian or English recognition from the app's language chips.
6. Open **مدیریت صدا** and record each phrase in the selected language. The recordings remain on this device.

## Voice behavior and limitations

- Google TextToSpeech has been removed. POVIA never falls back to a system voice. It plays a phrase only when that exact phrase has a user recording.
- The voice studio contains the predefined interface/status phrases. Arbitrary AI-generated sentences cannot be spoken in your voice unless that exact sentence has also been recorded. The app still displays such replies as text.
- The wake phrase is detected locally while POVIA is open and the microphone permission is granted. Android does not allow an ordinary activity to keep the microphone running indefinitely in the background. Background wake listening would require a separate foreground service, a persistent notification, and additional battery/privacy handling; it is not claimed by this build.
- Speech recognition is offline. The optional AI backend is still online and remains optional. With `BACKEND_URL` blank, POVIA uses the existing local demo response logic, not a full local large language model.
- The compact Persian model is designed for mobile devices, but its recognition accuracy is lower than larger server models and depends on microphone quality and speaking style.

## Optional AI backend

Never put an API key in the Android app or commit it to GitHub.

1. In `server/`, copy `.env.example` to `.env`.
2. Set `OPENAI_API_KEY` in `.env`.
3. Install and start the backend:
   ```bash
   cd server
   npm install
   npm start
   ```
4. Deploy the backend to a host that provides HTTPS.
5. Set `BACKEND_URL` in `app/src/main/java/com/povia/assistant/MainActivity.kt` to your HTTPS `/chat` endpoint.

## Project structure

- `app/`: Android application
- `app/src/main/java/com/povia/assistant/VoskSpeechEngine.kt`: offline microphone + recognition engine
- `app/src/main/java/com/povia/assistant/VoiceLibrary.kt`: recorded phrase storage and playback
- `scripts/`: one-time language model setup scripts
- `server/`: optional AI proxy
