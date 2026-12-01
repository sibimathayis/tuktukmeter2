# TukTukMeter

A passenger-side taxi fare estimator for Australia. Press **Start meter** when you get into a taxi: the app records your GPS start location, then reads your location every second (configurable from 1 to 5 seconds), works out speed and distance, and shows the estimated fare as you go.

New South Wales is supported today. Other states and territories will follow.

## How the fare is worked out

The meter follows the rules a NSW taxi meter uses for rank and hail fares:

- A **hiring charge** (flagfall) at the start of the trip, plus a **peak hiring charge** in the urban area for trips starting between 10pm and 6am on Friday and Saturday nights and the night before a public holiday.
- A **distance rate** per kilometre while the taxi is moving at 26 km/h or more, with one rate for the first 12 km and another after that.
- **Waiting time** per minute while the taxi is moving slower than 26 km/h.
- **Night rates** for trips starting between 10pm and 6am, and in the country area a **holiday rate** on Sundays and public holidays.
- Optional extras: the Passenger Service Levy, tolls (added by hand during the trip), the maxi cab loading and the card surcharge.

The tariff is fixed when the trip starts, just as the Order requires ("a journey commencing between...").

### Current NSW fares

Source: [Point to Point Transport (Fares) Order 2026](https://legislation.nsw.gov.au/view/pdf/asmade/sl-2026-201), effective 1 June 2026. Passenger summary: [Transport for NSW, rank and hail taxi fares and charges](https://transportnsw.info/travel-info/ways-to-get-around/taxi-hire-vehicle/rank-hail-taxi-fares-charges).

| | Urban area | Country area |
|---|---|---|
| Hiring charge | $5.17 | $5.29 |
| Peak hiring charge | $2.65 | none |
| Distance rate (first 12 km / after) | $2.61 / $2.37 | $2.49 / $3.41 |
| Night distance rate, 10pm to 6am | $3.10 / $2.82 | $2.97 / $4.07 |
| Holiday distance rate, Sun and public holidays 6am to 10pm | none | $2.97 / $4.07 |
| Waiting time, under 26 km/h | $1.13 per minute | $1.081 per minute |

Extras: Passenger Service Levy $1.32, tolls at cost, maxi cab up to 150% of the fare, card surcharge up to 5%.

Booked taxi fares are not regulated in NSW, so the app's estimate is the maximum for a taxi hailed in the street or taken from a rank. The fares Order is usually updated each year, so check the source before relying on the figures.

## Project layout

```
app/src/main/java/au/sibimathew/tuktukmeter/
  fare/             Pure Kotlin fare rules (no Android code)
    FareRegion.kt     FareRegion interface, AustralianState, FareRegions registry
    Tariff.kt         DistanceRate, AppliedTariff, FareSource
    FareBreakdown.kt  Itemised fare in cents, options, formatting
    PublicHolidays.kt NSW public holiday calendar
    nsw/              NSW Urban and Country regions
  meter/            Pure Kotlin meter: turns GPS fixes into speed, distance and fare
  MeterService.kt   Foreground service that reads GPS while the meter runs
  MeterRepository.kt Trip state shared by the service and the UI
  MeterSettings.kt  Settings (fare area, GPS interval, extras)
  ui/               Jetpack Compose screens
```

### Adding a state or territory

1. Create a package under `fare/`, for example `fare/vic/`.
2. Implement `FareRegion` for each fare area, with its `FareSource`, `RegionExtras` and a `PublicHolidayCalendar`.
3. Add the regions to `FareRegions.all`.
4. Add unit tests alongside `NswFareRegionsTest`.

The meter, UI and settings pick up new regions automatically.

## GPS handling

- Fixes with an accuracy worse than 50 m are skipped, and the next good fix covers the gap.
- Jumps faster than about 250 km/h between fixes are treated as glitches and dropped.
- While stopped, small movements within the GPS accuracy radius are treated as drift, not distance.
- After a long gap with no fixes (for example a tunnel), the average speed over the gap decides whether the gap is charged as distance or waiting time.

## Building and testing

Open the project in Android Studio, or run:

```
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The app needs Android 8.0 (API 26) or later, location permission, and notification permission on Android 13 and later (for the meter's ongoing notification).

## Disclaimer

TukTukMeter gives an estimate only. The taxi's own meter is the official fare.
