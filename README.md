<picture>
  <source media="(prefers-color-scheme: dark)" srcset="https://gist.githubusercontent.com/anpaiss/78cf5eb76ad50594402b9778008a00a8/raw/KarooAxsRatio-card-dark.svg">
  <img alt="Downloads and latest release" src="https://gist.githubusercontent.com/anpaiss/78cf5eb76ad50594402b9778008a00a8/raw/KarooAxsRatio-card-light.svg">
</picture>

# Ride HUD for Karoo

*Formerly AXS Ratio: same app, new name. An update installs over it and keeps your settings.*

> **Stable 1.2.0** — install the APK from the [latest release](../../releases/latest).

A lightweight extension for the Hammerhead Karoo that draws small, always-visible
metric tiles in the four corners of the ride screen, on top of whatever page you
are viewing. It was born to keep the current **rear gear** of an electronic
groupset in sight at all times, and grew to show a handful of other live ride
metrics.

## Screenshots

On-device, over the map page — the four tile styles (Vivid, Outline, Pastel,
Ink) and the settings screen:

<p>
  <img src="docs/screenshot-vivid.png" width="19%" alt="Vivid style on the map page">
  <img src="docs/screenshot-outline.png" width="19%" alt="Outline style on the map page">
  <img src="docs/screenshot-pastel.png" width="19%" alt="Pastel style on the map page">
  <img src="docs/screenshot-ink.png" width="19%" alt="Ink style on the map page">
  <img src="docs/screenshot-settings.png" width="19%" alt="Settings screen">
</p>

## What it shows

Each metric can be placed in one of the four corners (Top-left, Top-right,
Bottom-left, Bottom-right) or turned off. Picking a corner that is already taken
moves the previous metric to *Off*.

| Metric        | Notes |
|---------------|-------|
| **Gear**      | Current rear gear/cog, as the Karoo reads it from an electronic groupset. Tile turns black for cogs ≥ 10. |
| **HR**        | Heart rate, with the tile colored by HR zone (see below). |
| **Power**     | Watts. |
| **Cadence**   | RPM. |
| **Speed**     | km/h. |
| **Grade**     | Elevation grade, signed (e.g. `+4%`). |
| **Temp**      | Temperature in °C. |
| **To next turn** | Distance to the next navigation turn (`m` / `k`). |

### HR zone colors

| Zone | Color  |
|------|--------|
| 1    | Grey   |
| 2    | Blue   |
| 3    | Green  |
| 4    | Orange |
| 5    | Red    |

## Tile styles

Four presets (Settings → **Appearance** → **Tile style**) control how the tiles
look. Every text/background pairing keeps a WCAG contrast ratio of **at least
4.5:1**, and light text gets a subtle shadow — so values stay readable even in
direct sunlight on the transflective display.

Each preview below shows the same tiles over a light map and a dark background.
Columns, left to right: default tile (gear 5), gear ≥ 10, then HR zones 1–5.

**Vivid** *(default)* — the classic colored tiles. HR zones 2 and 5 use darker
blue/red so the white text stays readable.

<img src="docs/style-vivid.svg" width="616" alt="Vivid style tiles">

**Outline** — black tiles, white text at maximum contrast; the HR zone is shown
by the colored border. The best pick for direct sunlight.

<img src="docs/style-outline.svg" width="616" alt="Outline style tiles">

**Pastel** — soft pastel zone backgrounds with black text: the quiet,
high-contrast option.

<img src="docs/style-pastel.svg" width="616" alt="Pastel style tiles">

**Ink** — black tiles with the value drawn in the zone color.

<img src="docs/style-ink.svg" width="616" alt="Ink style tiles">

Measured contrast ratios per tile (WCAG AA requires 4.5:1):

| Tile | Vivid | Outline | Pastel | Ink |
|---|---|---|---|---|
| Default (gear, power, …) | 6.7:1 | 19:1 | 11.5:1 | 6.7:1 |
| Gear ≥ 10 | 21:1 | 19:1 | 21:1 | 21:1 |
| HR zone 1 (grey) | 7.8:1 | 19:1 | 13.9:1 | 7.8:1 |
| HR zone 2 (blue) | 4.6:1 | 19:1 | 12.0:1 | 6.7:1 |
| HR zone 3 (green) | 7.6:1 | 19:1 | 12.8:1 | 7.6:1 |
| HR zone 4 (orange) | 9.7:1 | 19:1 | 14.2:1 | 9.7:1 |
| HR zone 5 (red) | 5.0:1 | 19:1 | 9.8:1 | 5.7:1 |

Switching style while **Preview** is running restarts the preview cycle, so you
can compare styles with all the HR zones simulated.

## What's new in 1.2.0

**AXS Ratio is now Ride HUD.** Same app, same settings, a name that says what it does: small tiles with the numbers you choose, in the corners of every ride page. Updating keeps everything. It has a new icon too.

- **mph, °F, feet and miles** when the Karoo's profile is set to imperial: speed, temperature and the distance to the next turn.
- **The left tiles leave the radar bar visible**: they start past the radar strip on the left edge, as the popups do.
- **Fixes**
  - The grade never shows "-0%", and decimals use a dot whatever the language.
  - Gears and heart-rate zone are rounded instead of cut.
  - Live values no longer flash over the preview in the settings; turning the overlay off ends the preview too.
  - A corner borrowed from another metric no longer redraws the overlay twice.

## What's new in 1.1.2

- **Bug fix, reported on Reddit: the To next turn tile always showed 0 m.** The
  Karoo sends the distance to the next turn together with other navigation values
  (navigation state, rerouting, on route), and the app read the first value of the
  group instead of the distance. Now every tile reads its own value: To next turn
  shows the same distance as the Karoo's turn banner.

## What's new in 1.1.1

- Ships a Karoo **extension manifest**, so the app can be listed in the Karoo
  Extension Library and offer updates from there. No functional change.

## What's new in 1.1

- **Four selectable tile styles** — Vivid, Outline, Pastel, Ink — under the new
  **Appearance** setting. Every pairing is WCAG AA compliant; this fixes the
  hard-to-read HR zone 2 (blue) and zone 5 (red) tiles reported on 1.0.
- Light text gets a subtle **shadow** for readability in direct sunlight.
- Switching style during **Preview** restarts the preview cycle.
- The overlay service **restarts automatically after an APK update** — no more
  opening the app (or rebooting) to bring the tiles back.

## What's new in 1.0

- First **stable** release.
- Tiles now hide while the **screen is off** (battery save mode).
- From 0.99: tiles are shown **only while a ride is recording** (never over
  system screens, hidden on pause; **Preview** still forces them visible), and
  opening the app restarts the overlay service after an APK update.

## Install

1. Download `RideHUD.apk` from the [latest release](../../releases/latest).
2. Sideload it onto the Karoo (e.g. `adb install -r RideHUD.apk`, or copy and
   open it on the device).
3. Open **Ride HUD** from the app list.
4. Grant the **overlay** ("Display over other apps") permission when prompted.
5. Tap **Enable Overlay**, then assign each metric to a corner.
6. Use **Preview** to cycle through placed metrics and check positioning.

The overlay runs as a foreground service and re-starts on boot, so it stays up
across rides. Tiles are visible only while a ride is recording (or during
Preview), so they never get in the way on system screens.

> From 1.0.1 the APK is **release-signed**. Updating from 1.0 or any beta
> (debug-signed) requires a one-time uninstall/reinstall — overlay settings
> will need to be set again.

From 1.1.1 the APK declares the `manifest.json` of the latest release as its `MANIFEST_URL`
(`https://github.com/anpaiss/RideHUD/releases/latest/download/manifest.json`; APKs before the rename point to
the old repository name, which GitHub forwards here), and every release carries that file next to the APK: that
is what lets the Karoo Extension Library list the app and offer updates.

### Publishing a release (maintainer notes)

1. Bump `versionCode` (must increase — it is what the Karoo compares to offer an
   update) and `versionName` in `app/build.gradle.kts`.
2. `./gradlew assembleRelease` with the release keystore in `local.properties`
   (`signing.*`). The build also writes `app/manifest.json` with the same version
   and code.
3. Create the GitHub release for tag `vX.Y.Z` (not a pre-release: `latest` only
   resolves to stable releases) and attach **both** files, `RideHUD.apk` and
   `manifest.json`, with exactly those names — both URLs are fixed.

## Build from source

Requires JDK 17+ (the Android Studio bundled JBR works) and the Android SDK.

```bash
./gradlew assembleDebug
# output: app/build/outputs/apk/debug/app-debug.apk
```

Built against the [Hammerhead `karoo-ext`](https://github.com/hammerheadnav/karoo-ext)
SDK. `minSdk 23`, `targetSdk 34`.

## Status

Personal project, shared as-is. Feedback and issues welcome.

<!-- battery:karooaxsratio -->
## Battery use

**< 0.1 % of the Karoo's battery use**, measured with Android's battery statistics (provisional, Karoo 3, 4 November 2026). How it was measured, and why the number is provisional: [the battery measurements of the extensions](https://lagorai.bike/blog/karoo-extensions-battery-use/).
<!-- /battery:karooaxsratio -->

## Is it safe?

- The code is all here, open source.
- `KarooAxsRatio.apk` 1.1.2 has SHA-256 `6610145b363d25d911a48e17cde7b8cc77fd143687f40efe42123d63b5372924`; compare it with the file you downloaded (`certutil -hashfile KarooAxsRatio.apk SHA256` on Windows, `sha256sum KarooAxsRatio.apk` elsewhere).
- `KarooAxsRatio.apk` 1.1.2 on [VirusTotal](https://www.virustotal.com/gui/file/6610145b363d25d911a48e17cde7b8cc77fd143687f40efe42123d63b5372924): none of the 67 antivirus engines flag it.

## Support

Ride HUD is free and open source, and will stay that way. If it made a ride better, you can [buy me a coffee on Ko-fi](https://ko-fi.com/anpaiss): it pays for the small things, a development board, a 3D-printed case, a few hours of testing on the trails.

## License

MIT License — see [LICENSE](LICENSE) for details.

Built with [karoo-ext](https://github.com/hammerheadnav/karoo-ext) by Hammerhead, licensed under the Apache License 2.0.

Ride HUD is an independent project, not affiliated with or endorsed by SRAM or Hammerhead. Hammerhead and Karoo are trademarks of SRAM, LLC.

If you build on this code, or on its ideas, a mention is much appreciated: a link to this repository is enough.
