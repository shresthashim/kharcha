# Kharcha 0.1.0-dev

## Evaluation build

Android 9 or newer · NPR · English · Asia/Kathmandu

This debug APK is for evaluation with synthetic records. The owner has not authorized a production release, distribution signing or a merge. The repository contains no signing keys. A build from another computer or CI may use a different debug certificate. Android will refuse an in-place update if the certificates differ. Use a separate test profile or emulator to avoid losing data.

## Try the ledger

1. Start with **Continue without access**. Create a cash expense and a separate income entry.
2. Choose eSewa or NIC ASIA on a manual entry. In **Transactions**, edit a single entry, then filter a list and use **Select all** to change or delete just the matching rows.
3. Explore **Analytics** and add an optional monthly spending limit from **Settings**. Switch the appearance between System, Light and Dark.
4. Open **Settings → Import and export** and try the synthetic example in [STATEMENTS.md](STATEMENTS.md). Inspect the preview and confirm it. Repeat the import and check the skipped records. Save the one-page PDF to a private folder, then remove test exports.
5. Inspect **Tracking health**. Android notification access is optional. Enabling it gives Android permission to deliver notifications from all apps. The listener checks the exact source and Android profile before reading text.

## What is included

An encrypted Room ledger, local notification parsing, duplicate and transfer handling, category learning, manual and selected changes, history, review, analytics, budgets, optional screen lock and local documents. The launcher and reporting screens use the original [Kharcha mark](docs/brand/kharcha.svg). The wallet and bank are identified with their own Android artwork.

## Before any release

- Complete [physical-device verification](https://github.com/shresthashim/kharcha/issues/1) using owner-controlled devices. Check delivery, update wording, grouping, restricted settings, revocation, battery restrictions and reboot with active notifications. Record synthetic reproductions only.
- Verify biometric enrollment changes and fallback, actual Android file providers, a full reset on a disposable profile and a normal install and update with the owner's chosen certificate.
- Review [security](SECURITY.md), [known limitations](KNOWN_LIMITATIONS.md), artwork rights, final permissions and retained data with the owner. Re-run [the test sequence](TESTING.md) on the approved merge candidate.
- The owner controls all merge, signing and release decisions.
