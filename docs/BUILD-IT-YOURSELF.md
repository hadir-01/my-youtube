# Build it yourself

## With GitHub Actions (no setup)
1. Fork the repo.
2. Open the *Actions* tab, pick **Build APK**, press *Run workflow*.
3. Fill in a tag like `v0.2.0` to also publish a release with the APKs, or leave it empty to only get the files as a workflow artifact.

Every push to `main` builds too.

## Signed releases that update in place
Without a signing key the workflow builds a debug APK. Its signature changes on every build, so Android refuses to update over the old one; you have to uninstall first. To fix that, make a key once:

```
keytool -genkeypair -keystore bluepipe.keystore -alias bluepipe -keyalg RSA -keysize 4096 -validity 36500
base64 -w0 bluepipe.keystore
```

Then add two repository secrets (Settings > Secrets and variables > Actions):
- `KEYSTORE_B64` the base64 text from the second command
- `KEYSTORE_PASSWORD` the password you chose (use the same one for the key)

The alias has to stay `bluepipe`. Keep the keystore somewhere safe: lose it and nobody can update the app in place again. Never commit it.

## Locally
Needs JDK 25 and the Android SDK.

```
cd PipePipeClient
./gradlew assembleDebug
```
