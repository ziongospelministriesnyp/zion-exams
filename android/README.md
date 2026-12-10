# ZION EXAMS Android wrapper

This is a native Android WebView shell for the existing GitHub Pages exam app.

## App identity

- App label: ZION EXAMS
- Provisional application ID: `com.ziongospelministries.zionexams`
- Start URL: `https://ziongospelministriesnyp.github.io/zion-exams/`

The application ID becomes the permanent Android app identity after release. Confirm it before publishing a production APK or Play Store listing.

## Included safeguards

- `FLAG_SECURE` deters ordinary screenshots and screen recording; it cannot guarantee protection against every capture path.
- Only the GitHub Pages app host is allowed to navigate inside the WebView. Other top-level HTTPS/mail/tel links open outside the app.
- JavaScript and DOM storage are enabled because the web app requires them.
- File/content URL access, mixed content, pop-up windows and WebView debugging are disabled.
- Web permissions are denied by default.
- Certificate attachment selection is supported through the Android file picker.
- The custom User-Agent suffix is informational only and is not authentication.

The Google Apps Script API is used by the page's fetch requests; API requests are not treated as top-level navigation.

## Build without Android Studio

The GitHub Actions workflow builds a debug APK for pushes to this branch and pull requests. Open the repository's **Actions** tab, open the latest **Android APK** run, and download the **zion-exams-debug-apk** artifact.

The workflow also supports signed release APKs on version tags such as `v1.0.0`. It requires these repository Actions secrets:

- `ANDROID_KEYSTORE_BASE64` — base64-encoded JKS/PKCS12 keystore file
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Do not commit a keystore or passwords to the repository. Create and keep a backup of the signing key. If the signing key is lost, future updates under the same application ID cannot be signed with the same identity.

Example to base64-encode a keystore on a local machine:
```bash
base64 -w 0 zion-release.jks
```
On Windows PowerShell:
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("zion-release.jks"))
```

After adding the four secrets, push a version tag (for example `v1.0.0`) to trigger the signed release workflow. Never publish a release until the application ID and signing key have been confirmed.

## Important

The APK is only a wrapper around the website. The website and Apps Script backend must be deployed and reachable. Offline mode does not support exam attempts or answer submission.
