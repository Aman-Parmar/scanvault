# FolioVault — Play compliance pack

## Data Safety answers
- Does your app collect or share any of the required user data types? **No.**
  FolioVault has no INTERNET permission, no account, no analytics/ads SDKs.
  Documents, OCR text, PIN hash and settings stay in app-private storage.
  Google Play handles purchases; FolioVault receives only entitlement state.
  The ML Kit document scanner runs in Google Play services and returns page
  images to the app; ML Kit OCR (bundled model) processes images on-device.
  Neither sends document content to us — we operate no server.
- Is all user data encrypted in transit? N/A (no data leaves the device except
  user-initiated export/share/print and Play purchase processing).
- Can users request data deletion? Yes — delete documents in-app or uninstall;
  there is no server copy. Contact: support@singhsec.com.

## Content rating questionnaire
Utility/productivity app. No violence, sexual content, profanity, gambling,
drugs, or user-generated public content. Users can scan their own documents;
nothing is shared publicly by the app. Expected rating: Everyone / PEGI 3.
Digital purchases: yes (Pro subscription + lifetime).

## Target audience & content
Adults managing personal/business paperwork (18+ positioning, not designed for
children). Not a Families-policy app. No ads.

## Permissions justification
- POST_NOTIFICATIONS: expiry reminders for IDs/warranties/contracts. Requested
  only after the user sets a first expiry date (soft prompt) or enables
  reminders in Settings. Never on launch. Declining disables reminders only.
- USE_BIOMETRIC: optional vault unlock. PIN fallback always available.
- No CAMERA permission: scanning uses the Google Play services document
  scanner UI; fallback uses the system camera app via intent.
- No storage/media permission: import/export use the system picker (SAF).
- No INTERNET permission: verified absent from the merged manifest in CI
  (library-merged copies are stripped with tools:node="remove").
- Wear: POST_NOTIFICATIONS + VIBRATE for expiry alerts on watch.

## Billing products (create exactly these in Play Console)
| Product ID | Type | Price | Notes |
|---|---|---|---|
| foliovault_pro_monthly | Subscription | $4.99/mo | Base plan monthly, auto-renewing |
| foliovault_pro_yearly | Subscription | $24.99/yr | 7-day free trial offer, then yearly |
| foliovault_pro_lifetime | One-time product | $49.99 | Non-consumable |
Library: Play Billing 8.3.0. Restore purchases in-app. Grace/hold handled by
Play; entitlement re-queried on launch. Existing documents/export never gated.

## Preview video (post-launch asset task — not in v1 submission)
No preview video ships with the first submission; do not upload a placeholder.
Post-launch: 20s capture of the real app — scan a receipt → search hit
highlighted → redact → lock — real UI in the first 10s, ≥80% actual
experience, captions, YouTube public/unlisted with ads off and embedding on.
Feature graphic already serves as the video cover.
