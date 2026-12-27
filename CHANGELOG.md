# Changelog

## 0.1.0-dev · Unreleased

### Ledger and capture

- Added an offline NPR ledger encrypted with SQLCipher and a Keystore-wrapped secret.
- Added an exact-package listener for eSewa and NIC ASIA MoBank. Added active-notification recovery and a tracking health screen.
- Separated transaction amounts, fees and reported balances. Held ambiguous results for review and kept opaque replay markers after individual deletion.
- Reconciled bank and wallet transfers with direction, time and provider evidence. Kept charges separate. Added local merchant category rules.

### Everyday use

- Added a manual editor for cash, eSewa and NIC ASIA. Added one-tap choices for direction and source, a Nepal-date calendar and a save action that remains reachable with the keyboard open.
- Added search, filters, single and multi-selection, batch edits, delete confirmation and stale-selection safeguards.
- Added a monthly summary, detailed trends, date comparisons, optional overall and category limits, and local warnings.
- Introduced light, dark and system themes, Manrope type, an original Himalayan wallet SVG, launcher variants and offline source logos.

### Privacy and files

- Added an optional biometric lock, supported Android screen-lock fallback, timed relocking, a protected activity and local reset.
- Added a validated CSV preview, atomic import, CSV export and a single-page PDF spending summary through the Android document picker.
- Added a permission audit, versioned migration tests, Android instrumentation, synthetic preview fixtures and pull request checks.
