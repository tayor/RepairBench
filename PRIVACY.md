# Privacy Policy — RepairBench

**RepairBench** (`app.repairbench.android`) is built to be **100% offline-first and zero-network**.

## Data Collection

- **Zero data collected**: RepairBench does not collect, transmit, sell, or share any personal data, usage analytics, crash reports, advertising identifiers, or telemetry.
- **Zero network access**: `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` are explicitly stripped from the merged Android manifest at build time (`tools:node="remove"`), verified automatically in CI/release checks.
- **Zero proprietary SDKs**: The app contains no Google Play Services, Firebase, analytics, or ad SDKs. Google Play's encrypted `DEPENDENCY_INFO_BLOCK` is disabled in Gradle (`dependenciesInfo { includeInApk = false; includeInBundle = false }`).

## Local Storage & Backups

Android Cloud Auto Backup is disabled (`allowBackup="false"` and `<cloud-backup>` excluded). All repair tickets, customer records, checklists, and media are stored locally with user-initiated backup archives and PDF/CSV export.

## Android Permissions Used

- **`android.permission.CAMERA`**: Capture before/after device repair photos and scan job/IMEI barcodes and QR codes locally.

## Verification

Because RepairBench is free and open-source software (`GPL-3.0-or-later`), anyone can audit the source code and inspect the built APK manifest with `aapt2 dump badging` to confirm that no network permissions or trackers are present.
