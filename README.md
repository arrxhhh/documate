# DocuMate

Your Documents. Organized, Protected.

Offline Android document scanner, PDF toolkit, document organizer and
secure personal document manager. No account, no ads, no tracking —
everything runs on the phone.

## Build

Requirements: JDK 17, Android SDK 35.

```bash
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

Release build configuration is included (`assembleRelease`); sign with
your own keystore before publishing.

## Features

- Camera scanner (CameraX) with edge detection, manual crop corners,
  perspective correction, filters, brightness/contrast, multi-page PDF/JPG
- Document manager: import PDF/images, folders/subfolders, categories,
  search (name + OCR text), sort, filter, grid/list, favourites, recent
- PDF tools: merge, split, compress, rotate, reorder, delete/extract
  pages, add text, handwritten signature — originals never overwritten
- Private Vault: PIN + biometric, AES-GCM encryption with Android Keystore,
  auto-lock on background
- Smart Document Info: separate PIN gate, encrypted metadata, issue/expiry
  dates, status, custom fields, expiry reminders (90/30/7/1 days)
- Offline OCR: bundled ML Kit models, English + Hindi (Devanagari)
- Encrypted backup/restore with a user password (PBKDF2 + AES-GCM)
- Dark navy/gold and light themes, onboarding + in-app user guide

## Notes / honest limitations

- PDF page operations render pages to images and rebuild the PDF, so
  edited PDFs keep readability but text is no longer selectable.
- Password-protected PDF export is not included (no suitably licensed
  library bundled); the Vault + encrypted backup cover protection.
- Metadata is stored in app-private files (JSON + AES-GCM encrypted
  stores) instead of Room/DataStore.
