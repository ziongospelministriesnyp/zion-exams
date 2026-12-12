# ZION EXAMS — security and release gate

## Confirmed decisions

- Permanent Android package ID: `com.ziongospelministries.zionexams`.
- App label: `ZION EXAMS`.
- The owner confirmed the package ID on 10 December 2026.
- The existing upgrade branch remains separate from `main`.

## Source review performed

- Frontend attempt operations carry the Student ID for progress save, language switch, certificate verification and submit.
- The upgrade frontend sends only the public read-only `exams` and `leaderboard` operations using GET; other API operations use POST.
- The prepared private Apps Script candidate checks attempt ownership for progress save, language switch, certificate verification and public submit.
- The prepared Apps Script candidate rejects state-changing and identity-sensitive GET requests.
- The prepared Apps Script candidate uses full UUID attempt IDs, UUID-derived six-digit OTP generation and MailApp's send-only OAuth scope.
- The prepared Apps Script candidate serializes admin-check requests through the script lock. The admin feature should remain disabled until its authentication design has been reviewed.
- The Android release workflow installs a fixed Android platform/build-tools version and checks package ID, non-debuggable status, declared permissions, alignment and APK signature before making a GitHub Release.

## Release is not approved yet

- [ ] Compare the private Apps Script candidate with the exact bound Apps Script project open in Google.
- [ ] Authorize the MailApp send-only scope as the Apps Script owner and verify OTP email delivery.
- [ ] Test one-time registration using a controlled test email.
- [ ] Test normal exam start, progress save, language switching, certificate verification, manual submission, result/profile and timeout watchdog.
- [ ] Verify a different Student ID cannot save, switch language, verify a certificate or submit another student's attempt.
- [ ] Verify GET returns an error for every mutating/identity-sensitive action while POST still works.
- [ ] Review administrator authentication before enabling the admin page.
- [ ] Create a private release keystore and secure offline backup.
- [ ] Add the four signing secrets to GitHub Actions.
- [ ] Build and inspect the signed release APK.
- [ ] Test the signed APK on a physical Android device.
- [ ] If Play Protect continues to block the exact signed build, submit a Google appeal after policy review.

## Production protection

The pull request is intentionally still Draft and is not merged. This branch update does not deploy GitHub Pages or Apps Script. The live Google Sheet was inspected read-only; no records were edited or deleted. Keep Play Protect enabled and do not install a build that Play Protect blocks.

## Play Protect remediation change (proposed)

- Removed the APK self-installer flow and `REQUEST_INSTALL_PACKAGES` permission from the Android app. App updates must now be installed manually from the official release page.
- Removed the FileProvider used only for handing downloaded APKs to Android's package installer.
- Firebase push notifications and topic subscription remain in place; app-update-specific notification behavior was removed.
- This change does not establish the cause of the Play Protect detection and is not a guarantee the warning will clear. The exact release APK still requires independent scanning, signature verification and, if flagged, Google review/appeal before distribution.
