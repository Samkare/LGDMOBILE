# Provisioning Assets

This folder contains templates for moving LGDMDC toward Android Enterprise managed provisioning.

## Files

- `android-enterprise-qr-template.json`

## How to use the QR template

1. Replace `REPLACE_WITH_BASE64_SHA256_APK_CERT_CHECKSUM` with the signing certificate checksum for the release APK.
2. Replace the APK download URL with the final hosted release APK URL.
3. Convert the JSON into a QR code for Android Enterprise provisioning on a factory-reset device.

## Important

- This template is for enterprise-managed provisioning work, not for standard side-loaded debug installs.
- Production rollout should use a signed release APK, not the debug APK currently produced in this repo.
