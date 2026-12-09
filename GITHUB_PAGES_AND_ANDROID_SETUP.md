# Zion Exams GitHub Pages and Android setup

## Publish website
The original frontend is retained at index.html/index.html. This branch adds a clean publishing copy in docs/.
1. Open repository Settings > Pages.
2. Choose Deploy from a branch.
3. Choose branch feat/mobile-pwa-android-security-audit and folder /docs for preview.
4. Save and wait for Pages deployment.
5. Test the HTTPS Pages URL on a phone.
6. After testing, merge this branch into main and set Pages to main /docs.

## Backend warning
The repository does not contain Code.gs. The frontend's API URL currently points to the existing Apps Script deployment. All non-read-only actions now use POST. Confirm the deployed Apps Script doPost handler supports every action before using this build for live exams.

## Android APK
The android-app folder contains a native WebView shell using FLAG_SECURE. The workflow builds a debug APK in GitHub Actions.
1. Open Actions.
2. Select Build Zion Exams Android APK.
3. Click Run workflow on this branch.
4. Download zion-exams-debug-apk after a successful run.
5. Test on a physical Android device.

## Production signing
This initial workflow intentionally does not create a production-signed APK. A private keystore and signing secrets must be configured before release. Never commit the keystore or passwords.

## Security
GitHub Pages is public hosting. Never put passwords, OTPs, admin secrets, or student records in HTML/JS. Browser localStorage is not authentication. User-Agent values are spoofable. Do not queue exam submissions for offline replay. Validate student ownership and attempt tokens in Apps Script.
