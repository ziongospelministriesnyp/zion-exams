# Zion Exams Android WebView shell

This native shell sets FLAG_SECURE on its Android window and loads the GitHub Pages website over HTTPS.

- FLAG_SECURE deters ordinary Android screenshots and non-secure screen capture. It cannot stop external cameras or guarantee protection on rooted/compromised devices.
- The allowed host is a navigation boundary, not authentication.
- The appUrl and host allowlist must match the final GitHub Pages domain.
- No signing keystore is stored in this repository. Never commit one.
- The initial Actions workflow builds a debug APK for testing only, not a production release.
