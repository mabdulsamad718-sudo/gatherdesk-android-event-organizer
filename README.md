# GatherDesk

GatherDesk is a standalone, offline-first Android event management and pass studio application built with Kotlin, Jetpack Compose, Material Design 3, and Room. It enables organizers anywhere in the world to create and manage multiple independent events, customize branded event passes, scan QR tickets at check-in gates, import/export attendee rosters, and maintain an auditable financial ledger without requiring external servers or developer accounts.

## Key Features

- **Multi-Event Workspace**: Create, edit, switch, and delete independent events with isolated attendees, passes, payments, expenses, refunds, guidelines, and activity logs.
- **International Defaults & Localization**:
  - 14 built-in currencies (`USD`, `EUR`, `GBP`, `CAD`, `AUD`, `PKR`, `INR`, `AED`, `SAR`, `SGD`, `MYR`, `JPY`, `CHF`, `ZAR`) stored in integer minor units.
  - Configurable IANA timezones, `12h` / `24h` clock formats, and `YYYY-MM-DD`, `DD/MM/YYYY`, or `MM/DD/YYYY` date formatting.
  - International phone normalization via configurable default dialing codes (`+1`, `+44`, `+92`, etc.).
  - Supports both **Paid** and **Free** events.
- **Interactive Pass Customization Studio**:
  - **7 Pass Templates** across **Horizontal** and **Vertical** orientations (`Classic`, `Luxury`, `Minimal`, `Classic Vertical`, `Luxury Vertical`, `Modern Vertical`, `Premium Event Ticket`) with **5 size presets** (`Standard 2.4:1`, `Wide Ticket 2.6:1`, `Compact Landscape 1.85:1`, `Portrait Badge 2:3`, `Lanyard Tall 5:8`) and optional perforation marks.
  - **9 Color Themes** (`Ivory & Gold`, `Off-White & Forest`, `Cream & Champagne`, `Burgundy & Gold`, `Maroon & Gold`, `White & Charcoal`, `Navy & Gold`, `Sage & Ivory`, `Black & Gold`) plus custom hex overrides (`surface`, `accent`, `text`, `secondary`, `badge`).
  - **Drag-and-Drop & Inspector Editor**: Tap or drag pass elements directly on the live preview canvas, fine-tune X/Y/Width/Height sliders with safe layout clamping, customize typography (Serif, Sans-Serif, Monospace, weight, size, alignment), toggle element visibility, adjust z-order, and use **Undo / Redo / Reset Layout**.
- **Optional QR Code & Gate Check-In Scanner**:
  - Toggle QR codes on or off per event, choose `Attendee Token`, `Pass ID`, or `Custom Base URL` payloads, and select from 4 QR frame styles.
  - Scan passes via CameraX + ML Kit Barcode Scanning or manual token entry with atomic single-entry check-in locking and live arrival timestamps.
- **Custom Event Logo Upload**:
  - Upload any custom event logo using Android's zero-permission Photo Picker (`PickVisualMedia`) with transparent PNG alpha and aspect-ratio preservation.
  - Optional GatherDesk pass watermark is **disabled by default**.
- **Customizable Event Guidelines**:
  - Create, edit, reorder, and toggle event rules/guidelines with selectable numbering styles (`1.`, `•`, `01.`, `None`), font sizing, alignment, closing notes, and placement on the pass front, pass back, or a dedicated PDF guidelines sheet.
- **Attendee Management & Excel/CSV Pipelines**:
  - Configurable `AttendeeFieldPolicy` (Required, Optional, or Hidden) for email, phone, organization, registration ID, role/department, category/group, and track/tier.
  - Downloadable XLSX/CSV templates, smart column mapping, bulk import, and filtered roster exports.
- **Export, Printing & Auditable Ledger**:
  - Export passes as high-resolution PNG images, single or duplex 2-side PDFs, and print directly via Android `PrintManager`.
  - Append-only financial ledger for payments, refunds, and expenses, plus SHA-256 JSON backups and integrity verification.

## Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3, Navigation Compose
- **Local Persistence**: Room (SQLite with migrations), DataStore Preferences
- **Camera & QR**: CameraX, ML Kit Barcode Scanning, ZXing Core
- **Import / Export & Printing**: Apache POI (XLSX), Android `PdfDocument`, Android `PrintManager`
- **Testing**: JUnit 4, Robolectric, Compose UI Test

## Getting Started

1. Clone the repository and open it in Android Studio (or build from the command line with Gradle and Android SDK installed).
2. Run unit and Robolectric tests:
   ```bash
   gradle :app:testDebugUnitTest
   ```
3. Build a debug APK:
   ```bash
   gradle :app:assembleDebug
   ```
4. Install on a device or emulator and configure your first event from **Event Setup** (event title, code, venue, schedule, currency, logo, attendee fields, and pass design).
