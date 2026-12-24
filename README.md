# FolioVault — scan, search, keep it on your phone

Repo/package keep the working name `scanvault` / `com.singhsec.scanvault`; the
store display name is **FolioVault: Scan & OCR** ("ScanVault" already exists on
Play).

On-device document scanner + OCR vault for Android and Wear OS. No account, no
cloud, no ads, **no INTERNET permission** (CI verifies the merged manifest).

## Design — "the private archive"
Warm paper ivory, ink charcoal and brass; serif display type with tabular
numerals, hairline rules and diamond dividers. Documents are paper sheets with
layered page edges and type-coded spine tabs; expiry dates are inked stamps;
the expiry dashboard is a ledger with large day counts; scanning sits in an
ink dock with a brass medallion; the lock screen is a vault door with a brass
dial and biometric-first unlock. Tokens and signature components live in
`ui/Archive.kt`. Dark mode is deep graphite-ink with brass. The widget, Wear
app/Tile and launcher icon use the same ink-and-brass language.

## Features
- Scan via ML Kit Document Scanner (Play services UI — no CAMERA permission),
  system-camera fallback, import images/PDFs via picker
- Bundled ML Kit OCR (Latin), full-text search, auto title/total/date/type suggestions
- Folders, tags, favorites, types (receipt/ID/warranty/contract/medical/tax),
  expiry dates + daily on-device reminders + dashboard
- Multi-page PDF (A4/Letter/fit, quality options), merge/split/reorder/rotate/
  filter/crop, signature stamp, redaction burned into exports, share/save/print
- Biometric/PIN lock, auto-lock, optional FLAG_SECURE
- Password-encrypted backup export/import (AES-256-GCM, PBKDF2 210k) — export and import always free
- Glance widget (expiring docs); Wear OS expiry Tile + list + scan-later notes
  via Data Layer (watch is a glance/reminder surface, not a scanner)
- Free: 10 documents, full scan/PDF/export. Pro $4.99/mo, $24.99/yr (7-day
  trial), $49.99 lifetime — unlimited, OCR search, expiry dashboard, sign/redact,
  watch tile + complication. Existing documents/export are never locked.

## Build
CI (GitHub Actions) is the build machine: unit tests, lint, assembleDebug
(phone+wear), bundleRelease (phone+wear), merged-manifest INTERNET check,
Roborazzi screenshots → `docs/screenshots/` + artifact.
Phone compile/target SDK 36, min 26. Wear target 35, min 30.
AGP 9.1.1, Kotlin 2.4.20, Compose BOM 2026.06.00, Room 2.8.5, Billing 8.3.0.

## Play submission
[docs/play/LISTING.md](docs/play/LISTING.md) (copy, ASO),
[docs/play/COMPLIANCE.md](docs/play/COMPLIANCE.md) (Data Safety, rating,
permissions, billing products),
icon + feature graphic in `docs/play/`, privacy/support HTML in `website/`
(https://scanvault.singhsec.com/scanvault-privacy ·
https://scanvault.singhsec.com/scanvault-support · support@singhsec.com).

## License

Proprietary. All rights reserved. See [LICENSE](LICENSE). No commercial use without written permission.
