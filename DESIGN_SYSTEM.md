# Ledger design

Kharcha helps people in Nepal understand spending across a bank and a wallet. The character is calm and precise. Use warm ledger paper by day, charcoal by night, and emerald ink for the key amount and measured spending. One daily chart leads, with a ranked list for detail. Pair provider labels on either side of a transfer using a single directional line.

Use a 4 dp grid, 24 dp page margins, 48 dp minimum touch targets, simple dividers and flat sections. Prefer system sans with tabular figures and two weights. Align values to the end, label the period and currency explicitly, and pair chart geometry with spoken values. Avoid ornamental cards. Check narrow screens and enlarged text in both themes.

Design review informed by [unslop by Damir Sokolovsky](https://heydamir.design/unslop), CC BY 4.0.

## First emulator review

The 320 dp tracking view exposed unnecessary wrapping in two Android status labels and test content behind the system bar. Shorten those labels and use safe drawing insets in the synthetic host. At 1.6× text, stack facts vertically. The activity already reserves insets.

For the main ledger, lead with the Gregorian reporting month, listener status and exact net spending in emerald. Use bars for recorded daily activity, a visible baseline for refunds and text descriptions of each interval. Keep the ledger flat, with muted source lines and a separate right-aligned amount column. Split longer values onto a new line. The current theme follows Android until explicitly changed. Use a compact, labelled bottom bar and standard Material press feedback. Financial data never animates through intermediate amounts.

## Modern dashboard and payment controls

An emerald panel groups monthly spending, cumulative change, income and net cash flow. Open it to compare individual days in Analytics. Plot only confirmed records. An empty ledger shows a Himalayan illustration in daylight or moonlight without fake transactions. Cash and provider payments share the same signed amount column. Category symbols and labels help identify rows. Choosing a row replaces the symbol with a checkbox and shows explicit edit and delete controls.

Light mode uses a warm, pale surface, white groups and pine green actions. Dark mode uses three charcoal tones for the background, rows and controls, with mint actions. Manrope uses tabular figures and distinct weights for headings, amounts, controls and secondary details. Both the typeface and Lucide outline icons are packaged locally with licenses in app/src/main/assets/licenses. The layout uses 20 dp page margins and 48 dp minimum touch targets. Larger text stacks values and selectively hides inactive navigation labels while preserving their spoken names.

Design research included [Monzo Trends](https://monzo.com/blog/trends), [Copilot's dashboard](https://help.copilot.money/en/articles/6045480-dashboard-tab-overview), [Android accessibility](https://developer.android.com/guide/topics/ui/accessibility/apps) and [Material 3 for Compose](https://developer.android.com/develop/ui/compose/designsystems/material3). The design keeps tracking and recent records close to the chart and makes manual entry available with one tap. Assets come from [Manrope](https://github.com/google/fonts/tree/main/ofl/manrope) and [Lucide](https://lucide.dev/license) 0.548.0.
