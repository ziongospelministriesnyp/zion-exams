# Zion Exams GitHub Pages and Android setup

## Preview the website
The original frontend is retained at `index.html/index.html`; the publishing copy is `docs/index.html`.

1. Open repository Settings → Pages.
2. Select **Deploy from a branch**.
3. Select branch `feat/mobile-pwa-android-security-audit` and folder `/docs`.
4. Save, wait for GitHub Pages to publish, then test the HTTPS site on phones.
5. Do not switch production traffic until the separate Apps Script backend has been patched and end-to-end tested.

After review, merge the pull request and change Pages to `main /docs` if that is the intended production branch.

## Private Apps Script backend
The repository deliberately does not contain `Code.gs`, `appsscript.json`, student data or signing secrets. Install the separately supplied private patch in the bound Apps Script project and redeploy it as a new Web App version. That backend patch:
- Restricts GET to public read-only exam/leaderboard data; sensitive actions must use POST.
- Calculates topper from official current Rank 1 results, rather than the legacy name in `Exams!AE`.
- Provides a signed 30-day profile token after email OTP, stored locally on that device.
- Adds a per-email OTP sending limit and a short homepage cache for periodic refresh.

The website's API URL points to the existing Apps Script deployment. Verify that it is still the intended deployment URL after the owner deploys the updated version.

## Android APK
The `android-app/` folder is a native WebView shell. The Actions workflow builds a debug APK when the PR branch changes.
1. Open Actions → **Build Zion Exams Android APK**.
2. Select the workflow run for this branch.
3. Download the `zion-exams-debug-apk` artifact after success.
4. Install and test it on actual Android devices, including devices with display cut-outs and Android 15+ edge-to-edge behavior.

The APK build is a debug build, not a production-signed release. A private keystore and Actions secrets must be configured separately for release signing. Never commit the keystore or passwords.

## Security limits
GitHub Pages is public static hosting. Never put admin keys, OTPs, signing keys or private student data in HTML/JS or public GitHub files. Browser storage is not an HttpOnly credential store; a saved profile token is a bearer token and can be stolen from a compromised browser/device. The private Apps Script patch limits its lifetime to 30 days, and rotating the Script Property `ZION_PROFILE_SESSION_SECRET` invalidates existing profile tokens.

A public Apps Script endpoint with Google Sheets is not a hardened high-concurrency exam platform. The patch adds safeguards but cannot guarantee protection against all attacks, account compromise, malicious extensions, rooted devices, insider access or denial-of-service. Use a strong unique admin passcode, enable 2-step verification on the Google owner account, limit editor access, keep private backups and test with dedicated test students before real exams. Browser screenshot signals cannot prove a screenshot was captured; Android `FLAG_SECURE` blocks ordinary captures only within the native app window.
