# Persistent debug APK signing

The debug package is `com.mawrid.quran.debug`. Android permits an install-over update only when the incoming APK is signed by the same signing certificate as the installed APK.

The build workflow supports one persistent debug keystore. Keep that keystore private and back it up securely. **Never commit it to this repository or upload it as a public artifact.**

## 1. Create the keystore once

Run this on a computer with a JDK installed (the `keytool` command comes with the JDK):

```sh
keytool -genkeypair -v \
  -keystore mawrid-debug.keystore \
  -alias mawrid-debug \
  -keyalg RSA -keysize 2048 -validity 10000
```

Choose a strong keystore password when prompted. When asked for the key password, use the **same password**. Keep both private and do not lose the keystore.

## 2. Encode the keystore

Linux:
```sh
base64 -w 0 mawrid-debug.keystore
```

macOS:
```sh
base64 < mawrid-debug.keystore | tr -d '\\n'
```

Windows PowerShell:
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\\mawrid-debug.keystore"))
```

Copy the resulting single-line Base64 value. Do not post it in issues, pull requests, chat, or source files.

## 3. Add four repository Actions secrets

In the repository, open **Settings → Secrets and variables → Actions → New repository secret**. Add these exact names:

| Secret name | Value |
|---|---|
| `MAWRID_DEBUG_KEYSTORE_BASE64` | The complete Base64 output from step 2 |
| `MAWRID_DEBUG_KEYSTORE_PASSWORD` | The keystore password |
| `MAWRID_DEBUG_KEY_ALIAS` | `mawrid-debug` |
| `MAWRID_DEBUG_KEY_PASSWORD` | The key password (same as the keystore password if you followed step 1) |

Do not share the secret values. The workflow validates the keystore and alias before using it.

## 4. Build and install

After the secrets are saved, run **Actions → Build debug APKs → Run workflow** (or push a commit). A successful signed run publishes APKs to a GitHub prerelease and also uploads all APK variants as a downloadable Actions artifact.

Use `app-arm64-v8a-debug.apk` for most modern Android phones. Keep using the same keystore for every future debug build. If you already installed an APK signed with a different temporary key, Android may reject the update; that one-time mismatch cannot be repaired by changing the new APK. Uninstalling the old app may then be necessary and can erase its local app data.

## If the secrets are not configured

The workflow still builds and uploads APK artifacts, but it uses the runner's temporary debug key and does **not** publish a release. Such an APK is for testing only and is not guaranteed to install over an earlier build.
