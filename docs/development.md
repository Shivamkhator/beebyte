# BeeByte Development Guide

## 1. Prerequisites (No Android Studio Required)

BeeByte builds from the command line using Gradle Wrapper (`gradlew` / `gradlew.bat`):

- **JDK 21** (installed to `C:\Program Files\Eclipse Adoptium\jdk-21...` with `JAVA_HOME` configured)
- **Android SDK Command-Line Tools** (`C:\Android\Sdk` with `ANDROID_HOME` configured):
  - `platform-tools` (`adb`)
  - `platforms;android-36` / `platforms;android-37`
  - `build-tools;36.0.0`
- **Minimum Target Device:** Android 14 (API 34) or newer with **USB Debugging** enabled.

---

## 2. Common Gradle Commands

Run from the repository root (`V:\Downloads\Projects\BeeByte`):

```powershell
# Run all unit tests (pure-JVM + Android modules)
.\gradlew.bat test testDebugUnitTest

# Run Android Lint checks
.\gradlew.bat lintDebug

# Build debug APK
.\gradlew.bat assembleDebug

# Install debug APK to connected physical device
.\gradlew.bat installDebug
```

---

## 3. Physical Device Verification (`adb`)

```powershell
# Verify device connection
adb devices

# Launch BeeByte main activity
adb shell am start -n com.BeeByte.app/.MainActivity

# Stream BeeByte logs
adb logcat -s BeeByteOverlay BeeByteService BeeByteActivity
```

---

## 4. Release Signing (Local & CI)

**Never commit keystores, passwords, or `keystore.properties`.**

For local release builds, create an untracked `keystore.properties` in the repo root (git-ignored):

```properties
storeFile=path/to/BeeByte-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=BeeByte
keyPassword=YOUR_KEY_PASSWORD
```

In GitHub Actions (`.github/workflows/release.yml`), signing credentials are injected exclusively via encrypted **GitHub Repository Secrets**:

- `BeeByte_KEYSTORE_BASE64`
- `BeeByte_KEYSTORE_PASSWORD`
- `BeeByte_KEY_ALIAS`
- `BeeByte_KEY_PASSWORD`
