# Signing the app (for Play Store / release builds)

Without signing secrets, GitHub Actions builds only a **debug APK**. You can
install that on a phone for testing, but Google Play won't accept it.

Once the four secrets below are set, every build also produces a
**signed release APK** and a **signed .aab bundle** (the bundle is what you
upload to Play).

You create the key and set the secrets yourself, so the passwords never leave
your machine.

## 1. Create the upload key (once)

You need `keytool`, which comes with any Java JDK:

```bash
keytool -genkeypair -v \
  -keystore amateurwire-upload.jks \
  -alias amateurwire \
  -keyalg RSA -keysize 4096 -validity 10000
```

It asks for a keystore password, a key password (you can use the same one) and
your name/organization details.

**Back up `amateurwire-upload.jks` and its passwords somewhere safe, outside
this repo.** With Play App Signing (the default for new apps) Google holds the
real app signing key. If you lose this upload key, Google can reset it, but
that takes a support request.

`*.jks` and `*.keystore` are in `.gitignore`, so the key can't be committed by
accident.

## 2. Add the secrets to GitHub

From the folder that holds the key (each command prompts for its value, so it
doesn't end up in your shell history):

```bash
base64 -w0 amateurwire-upload.jks | gh secret set ANDROID_KEYSTORE_BASE64 -R CJ7SHADOW/amateurwire-android
gh secret set KEYSTORE_PASSWORD -R CJ7SHADOW/amateurwire-android
gh secret set KEY_ALIAS         -R CJ7SHADOW/amateurwire-android   # amateurwire
gh secret set KEY_PASSWORD      -R CJ7SHADOW/amateurwire-android
```

Or set them in the web UI: repo → Settings → Secrets and variables → Actions.

## 3. Build

Push to `main`, or run **Actions → Build app → Run workflow**. The run's
summary page then lists these downloadable artifacts:

- `amateurwire-debug-…`: debug APK
- `amateurwire-release-…`: signed `app-release.apk` and `app-release.aab`

The version code is the workflow run number, so it goes up with every build,
as Play requires. The version name comes from `version` in `package.json`.

## Play Store notes

- **Privacy policy URL:** required, because the app uses the camera and
  microphone. A short page on chat.amateurwire.org is enough. It should say
  what's collected (callsign, audio and video sent live to the chosen server,
  nothing stored by the app itself).
- **Foreground service declaration:** the app declares `microphone` and
  `mediaPlayback` foreground-service types. Play Console asks you to justify
  them, under App content → Foreground service permissions. Explain that it
  keeps room audio running while the screen is off, and include a short video
  showing the "In <room>" notification.
- **Data safety form:** audio, video and callsign are sent to the server the
  user picks, in transit only. No ads, no analytics.
- **Content rating / target audience:** fill these in under App content.
- **Testing track first:** upload the `.aab` to Internal testing. Testers
  install from Play within minutes, with no review wait.
