# YESMIN AI — Android source project

A native Kotlin Android assistant prototype with:
- Dark Jarvis-inspired dashboard
- Hindi/English speech recognition through Android's speech service
- Android Text-to-Speech (voice depends on installed device voices)
- Gemini API chat
- YouTube search
- Installed-app picker and shortcuts for WhatsApp / Chrome / Android Settings
- Coding workspace with generate, copy and save-as-text actions
- Settings for Gemini key, model, language and speech speed

## Termux setup

Install Termux from a trusted source, then:

```bash
pkg update && pkg upgrade -y
pkg install openjdk-17 gradle unzip -y
termux-setup-storage
```

Download `YesminAI.zip` to the phone's Downloads folder, then:

```bash
cd ~
cp ~/storage/downloads/YesminAI.zip .
unzip -o YesminAI.zip
cd YesminAI_Full
chmod +x build-termux.sh
./build-termux.sh
```

The output APK, if the Android SDK is installed and configured, is:
`app/build/outputs/apk/debug/app-debug.apk`

## Android SDK note

Android Gradle Plugin 8.7.3 requires a compatible Android SDK (API 35) and build-tools. Termux packages and SDK setup vary by device. If the build says SDK location is missing, install/configure a compatible Android SDK and set `ANDROID_HOME`, or open the project in Android Studio and build `assembleDebug`.

## Gemini setup

1. Create an API key using Google AI Studio: https://aistudio.google.com/
2. Install and open YESMIN AI.
3. Go to SETTINGS and paste the key.
4. Keep the model set to `gemini-2.0-flash` unless you have changed it to a model currently supported by your Gemini API account.
5. Press TEST GEMINI CONNECTION.

API model availability can change. If that model is unavailable, choose a currently supported Gemini model in Settings.

## Important security and feature notes

- This is a working starter implementation, not a production-ready Jarvis clone. Build and test on your device.
- API key storage here uses private app preferences for a personal prototype. A distributed app should call a secure backend proxy; never embed a developer/shared key in an APK.
- Speech recognition uses the Android speech recognition service and may need internet/device language packs. The available voice and accent depend on installed Android TTS engines.
- Always-on "Hey Yesmin" wake-word detection is not included.
- Screen tapping or broad Accessibility automation is not included. Android requires a separately disclosed Accessibility Service and the user must enable it manually. This project uses ordinary Android intents and the installed-app picker instead.
- YouTube search opens official YouTube results in the browser/app; the user chooses the result and playback.
- The coding workspace generates and saves text/code; it does not execute generated code.
- No sensitive action is automated. Review generated code and commands before running them.
