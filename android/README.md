# ZION EXAMS Android wrapper

This is the native Android WebView shell for the ZION EXAMS website.

## Confirmed app identity

- App label: `ZION EXAMS`
- Permanent application ID: `com.ziongospelministries.zionexams` (confirmed by the owner on 10 December 2026)
- Start URL: `https://ziongospelministriesnyp.github.io/zion-exams/`
- Current Android update: `1.0.2` / versionCode `3`
- Minimum Android: API 23
- Compile / target SDK: API 35

Do not change the application ID after the first public release. Android treats a different application ID as a different app.

## Included safeguards

- `FLAG_SECURE` is applied to the single native Activity and re-applied whenever it resumes, covering every WebView screen in the APK. This blocks ordinary Android screenshots and screen recording; it is not a guarantee against rooted/compromised devices or external cameras.
- On Android 13 (API 33) and newer, the Activity preview is also disabled in the Recents screen.
- The native APK checks GitHub Releases when opened and shows an in-app update prompt when a newer published APK version is available. Users must download and approve Android's installer; updates are not silently installed.
- These native protections do not apply when the same website is opened in Chrome or installed as a browser-based PWA. Screenshot blocking requires the native Android APK.
- Only the GitHub Pages app host is allowed for top-level navigation inside the WebView. External HTTPS, `mailto:` and `tel:` links open outside the app.
- JavaScript and DOM storage are enabled because the website requires them.
- File/content URL access, mixed content, pop-up windows and WebView debugging are disabled.
- Web permission requests are denied by default.
- Certificate attachment selection uses the Android file picker.
- The custom User-Agent suffix is informational only; it is not authentication.
- The app declares only the `INTERNET` permission in its Android manifest.

The Google Apps Script API is called by the page's fetch requests; those API requests are not treated as top-level WebView navigation.

## Debug APK versus release APK

The GitHub Actions `zion-exams-debug-apk` artifact is for development testing only. It is debug-signed and must not be shared as the public app. To test screenshot protection, install the signed `ZION-EXAMS.apk` from a GitHub Release, not the website's browser-installed PWA.

A signed release APK is built only from a version tag (for example `v1.0.0`) after all four repository Actions secrets have been configured. The release workflow aligns and signs the APK, then checks:

- package ID equals `com.ziongospelministries.zionexams`;
- the release is not marked debuggable;
- the only declared Android permission is `INTERNET`;
- APK alignment and APK signature verification pass.

The workflow publishes a signed APK asset to a GitHub Release only after these checks succeed.

## Create and protect the signing key

On the owner's Windows computer, open PowerShell and run:

```powershell
keytool -genkeypair -v -keystore zion-exams-release.jks -storetype JKS -alias zion-exams -keyalg RSA -keysize 4096 -validity 10000
```

Choose unique passwords and keep the keystore and passwords private. Make two secure backups. Never commit the keystore or passwords to Git, upload them to chat, or share them with students. Losing this key can prevent future updates under the same application ID.

## Configure GitHub Actions secrets

In this repository, open **Settings → Secrets and variables → Actions → New repository secret** and create:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

To copy the keystore as a Base64 value in PowerShell:

```powershell
$bytes = [IO.File]::ReadAllBytes((Join-Path $PWD 'zion-exams-release.jks'))
$base64 = [Convert]::ToBase64String($bytes)
Set-Clipboard $base64
```

Paste the clipboard contents directly into the `ANDROID_KEYSTORE_BASE64` GitHub secret. Set `ANDROID_KEY_ALIAS` to `zion-exams`. Set the password secrets to the exact passwords entered during key creation. Do not paste secrets into this chat or repository files.

## Do not publish yet

Do not create a version tag or publish an APK until:

1. the Apps Script source and manifest have been compared to the exact bound project;
2. MailApp authorization and OTP registration tests pass;
3. ownership checks pass for progress saving, language switching, certificate verification and submission;
4. the public GET endpoint rejects state-changing actions;
5. the signed APK builds and passes its automated package, permission and signature checks;
6. the signed APK has been installed and tested on a physical Android device.

The website and Apps Script backend must be deployed and reachable for the WebView app to work. Offline mode does not support exam attempts or answer submission.

## Play Protect

A private release signature and a clean build are necessary release hygiene, but they do not guarantee that Play Protect will remove an existing harmful-app classification. Keep Play Protect enabled. If the exact signed release is still blocked after a security review, follow Google's official [Play Protect developer guidance](https://developers.google.com/android/play-protect/warning-dev-guidance) and file an appeal if the classification appears incorrect.
