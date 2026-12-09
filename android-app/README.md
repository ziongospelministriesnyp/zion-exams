# Zion Exams Android WebView shell

The Android app is a native WebView wrapper around the GitHub Pages frontend.

## Device protections and loading
- The native window sets `FLAG_SECURE` to block ordinary Android screenshots and non-secure screen capture in this app window.
- Main-frame navigation is restricted to the HTTPS GitHub Pages host. Mixed content, local file access and content-provider access are disabled.
- Safe Browsing is enabled on Android versions that support it. WebView debugging is explicitly disabled.
- Android system-bar and display-cutout insets are applied to the WebView so the page heading stays below the status bar on modern edge-to-edge devices.
- WebView uses the default HTTP cache and hardware acceleration; the PWA caches same-origin shell assets only, never dynamic exam/student API responses.

## Build
The Actions workflow creates a debug APK for testing. Current app version: 1.0.1 (versionCode 2).

- A CI build does not prove the app has been tested on physical phones.
- The APK is not a production-signed release.
- No signing keystore, passwords, admin key or Apps Script backend source belongs in this repository.

## Security limits
`FLAG_SECURE` does not stop an external camera, a rooted/compromised device, an OS exploit or screen capture outside the protected app window. A WebView host allowlist is a navigation boundary, not user authentication. The public Apps Script endpoint must validate every sensitive action server-side. Do not put private credentials or student results in public HTML/JS.
