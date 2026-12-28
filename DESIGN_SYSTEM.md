# Kharcha design guide

Home answers three questions at a glance. How much have I spent this month? How much came in? Which payments changed the totals? A single tap opens **Add entry** or a spending breakdown.

<p align="center">
  <img src="docs/screenshots/home.png" width="30%" alt="Home in light mode">
  <img src="docs/screenshots/home-dark.png" width="30%" alt="Home in dark mode">
  <img src="docs/screenshots/selection.png" width="30%" alt="Filtered transaction selection">
</p>

## Color and type

The [Compose theme](app/src/main/java/np/kharcha/Theme.kt) defines both palettes. Light mode uses pale surfaces and pine actions. Dark mode separates near-black backgrounds and charcoal rows with mint controls.

| Role | Light | Dark |
| --- | --- | --- |
| Background | `#F8F9F6` | `#101613` |
| Group surface | `#FFFFFF` | `#19211E` |
| Main text | `#16241F` | `#F2F6F2` |
| Supporting text | `#56645E` | `#ACBDB4` |
| Primary action | `#006B50` | `#83E2B7` |
| Text on action | `#FFFFFF` | `#003624` |

The primary button text contrast is 6.52 to 1 in light mode and 8.71 to 1 in dark mode. Supporting text on the page background measures 5.88 to 1 and 9.33 to 1 respectively. Test the actual components, including their disabled and selected states, after changing a color.

Manrope uses weights from 400 to 800 and tabular numbers. Right-align amounts and put long values on a separate line. Show the sign and currency explicitly. A chart has a named period, an amount and a text alternative. Keep a visible baseline for refunds. Financial values never animate through intermediate amounts.

## Interaction and accessibility

- Use a 4 dp spacing grid, 20 dp page margins and 48 dp minimum touch targets. Group related rows with subtle dividers. Use 14 dp control corners and 20 dp panels.
- Show the empty ledger with an original mountain illustration. Only plot confirmed entries. Separate access, connection and last detection in Tracking health.
- In [Tracking health](docs/screenshots/bank-alerts.png), keep each provider's settings next to its untinted mark. The [dark view](docs/screenshots/bank-alerts-night.png) uses the same switch and a separate text alert timestamp. Ask once before changing the bank source. Keep the switch reachable when detection pauses.
- Show Cash, eSewa and NIC ASIA as direct choices for manual entries. Keep detected and imported sources fixed. Selecting entries shows checkboxes, a count and explicit edit and delete actions.
- Pair each statement source with its mark and supported file types. Use one **Choose statements** action. In the [preview](docs/screenshots/provider-statement-night.png), show new amounts separately from skipped matches. Keep the confirmation count visible while the list scrolls and switch to full-width count rows for enlarged text.
- Save stays above the keyboard. Below 224 dp of available height, the actions scroll with the form. Ignore repeated taps during submission and while a successful editor closes.
- At larger text sizes, stack values and options. Preserve spoken names when inactive tab labels are hidden. Check both themes at 320 dp and at 160% text.
- System, Light and Dark apply to controls, dialogs, the calendar and [system bars](https://developer.android.com/reference/androidx/activity/SystemBarStyle). Interpret a [date picker value](https://developer.android.com/reference/kotlin/androidx/compose/material3/DatePickerState) as a UTC calendar day before using that date in Nepal.
- The active tab changes color over 170 ms. Screens fade in over 180 ms and out over 120 ms.

## Identity and credits

<img src="docs/brand/kharcha.svg" alt="Kharcha wallet and mountain mark" width="76" height="76">

The [editable original](docs/brand/kharcha.svg) combines a wallet, Himalayan peaks and a golden sun. The launcher has separate full-color and monochrome artwork. The [repository cover](docs/brand/cover.svg) and [download button](docs/brand/download.svg) follow the viewer's color scheme. The [QR code](docs/brand/install.svg) opens the GitHub prerelease page.

| Payment source | Official artwork | Local asset |
| --- | --- | --- |
| eSewa | [Google Play listing](https://play.google.com/store/apps/details?id=com.f1soft.esewa) | [192 px PNG](app/src/main/res/drawable-nodpi/esewa.png) |
| NIC ASIA MoBank | [Google Play listing](https://play.google.com/store/apps/details?id=com.f1soft.nicasiamobilebanking) | [192 px PNG](app/src/main/res/drawable-nodpi/mobank.png) |

Keep the source marks untinted and pair them with text. They identify payment sources and remain the property of their owners. Kharcha is independent of both providers. All app assets are local.

[Manrope](https://github.com/google/fonts/tree/main/ofl/manrope) and [Lucide](https://lucide.dev/license) 0.548.0 ship with their [font license](app/src/main/assets/licenses/manrope-ofl.txt) and [icon license](app/src/main/assets/licenses/lucide.txt). The repository artwork uses Manrope lettering.

Design references include [Material 3 for Compose](https://developer.android.com/develop/ui/compose/designsystems/material3), [Android accessibility](https://developer.android.com/guide/topics/ui/accessibility/apps), [Monzo Trends](https://monzo.com/blog/trends) and [Copilot's dashboard](https://help.copilot.money/en/articles/6045480-dashboard-tab-overview). Design review used [unslop by Damir Sokolovsky](https://heydamir.design/unslop), CC BY 4.0.
