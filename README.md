# Bitola Bus (unofficial)

A fast, modern Android app for Bitola's city buses: live map, lines, stops, arrival alerts and a home-screen widget.
Брза, модерна апликација за градските автобуси во Битола.

> **Unofficial.** Not affiliated with the operator or with bitolacitybus.mk. It uses the same public data their
> website uses. Bus positions are **estimates** (see [How live positions work](#how-live-positions-work)).

## Download

**[⬇ Download the latest APK](../../releases/latest)** (Android 7.0+)

1. Download `BitolaBus-x.y.apk` from the latest release on your phone.
2. Open it. If asked, allow your browser or file manager to *install unknown apps*.
3. Tap **Install**. Play Protect may warn that the developer is unknown; that's normal for apps outside the Play Store.

Updates install over the previous version and keep your favourites.

## Features

- **Live map**: estimated bus positions, route lines, every stop, satellite view.
- **Nearest stop**: the closest stop to you, with the next departures for each line, right on the map.
- **Lines**: timeline of stops with where the bus is now, today's operating hours, next departures per stop.
- **Holidays & seasons**: no departures shown on non-working days, seasonal timetables applied automatically, and upcoming holidays listed per line. Movable holidays (Easter, Ramazan Bayram) are recomputed each year.
- **Stops**: search, favourites, distance from you, live arrivals and the full timetable.
- **Arrival alerts**: "notify me when line 4 is 5 min from my stop". Works with the screen off.
- **Home-screen widget**: next departures from a stop of your choice. Tap it to open the stop.
- **English and Macedonian**: follows your phone, with an EN/МК switch on the map. English mode shows stop names and map labels in Latin letters, and search works in either alphabet.
- Dark "glass" design, adaptive and themed icon.

## How live positions work

The API has **no GPS**. `/activeBuses` only returns, per route-direction, `nextStop` + `timeToNextStop` (seconds).
`domain/Positioning.kt` orders the stops, snaps them to the route polyline, and places the bus between
the previous and next stop by `1 - secondsLeft / segmentSeconds`. The countdown ticks locally every second between 5 s polls.
It's an estimate, and the backend only exposes one bus per route-direction.

## Build it yourself

Requirements: Android Studio (Ladybug or newer), JDK 17–21.

1. **Map key**: create a free key at [MapTiler Cloud](https://cloud.maptiler.com/). Under *Allowed User-Agent header*,
   restrict it to `mk.bitola.bus`. Add it to `local.properties` (git-ignored):
   ```properties
   maptiler.key=YOUR_KEY
   ```
2. **Open** the folder in Android Studio and let Gradle sync, then run on a device (minSdk 24).
3. **Release build (optional)**: copy `keystore.properties.example` to `keystore.properties` and point it at your
   keystore. Without one, release builds fall back to the debug key (fine for testing, not for sharing).
   Build with *Build → Select Build Variant → release*, then *Build → Build APK(s)*.

Release builds use R8, and Compose is much faster there than in debug builds. Test performance in release.

## Where things are

| Path | What |
|---|---|
| `data/Api.kt` | All network calls (the only file to fix if their API changes) |
| `domain/` | Route snapping + interpolation, time, location and sorting helpers |
| `ui/AppViewModel.kt` | Polling, live bus state, favourites |
| `ui/App.kt` | Navigation. The map lives *under* the NavHost so tab switches don't rebuild it |
| `ui/MapScreen.kt` | MapLibre map (MapTiler tiles), bottom sheet, stop popups |
| `ui/NearestStop.kt` | "Nearest stop" card |
| `alerts/` | Arrival-alert foreground service |
| `widget/` | Home-screen widget + stop picker |

## How holidays and seasons are interpreted

The operator's data lists national holidays as *non-working days* (no service), religious holidays separately
(shown as "may not run"), and seasonal timetables dated 2024. The app treats seasons as yearly (month/day only),
treats a season's day list as the whole week for that period, and recomputes Easter-based feasts and
Ramazan Bayram for the current year. See `domain/ServiceCalendar.kt` and its unit tests.

## License

[MIT](LICENSE)
