# TRAVIXA — Native Android Application

TRAVIXA is a native Android tourism and hospitality application for discovering destinations,
browsing stays and rooms, making booking requests, and managing trips. It is a Java/XML Android
project that uses a separately running Spring Boot backend for authentication, booking, payment
and invoice workflows, with a Firestore-backed catalog and an offline Room cache.

## Purpose and overview

The app presents a curated catalog of Bangladesh destinations and supports the full journey from
discovery to a backend-confirmed booking and downloadable PDF invoice. Browsing works with the
backend online, with a Firestore backup, or from a local Room cache. Account, booking, payment,
invoice and support features require the Spring Boot backend.

## Verified features

- **Registration and login** through the Spring Boot token API, with session restoration and
  role-aware screens (`CUSTOMER` / `ADMIN`).
- **Destination discovery** with 25 destinations, search/filtering, real destination images and
  sourced tourism sections: history, culture, cuisine, attractions, geography and best time.
- **Accommodation and room browsing**: 135 properties and 675 room types with facilities, bed
  configuration, prices, capacity and images. Every record has a backend ID.
- **Booking workflow**: date, guest and inventory selection; the server validates dates,
  capacity, availability overlap and price. The client never sets the booking total or status.
- **Simulated payment**: a server-side demo payment endpoint confirms the booking and produces a
  stable transaction reference. No card details are collected and no real money is transferred.
- **Invoice generation**: the backend produces a PDF invoice; the app validates the `%PDF`
  signature, saves it in app-private storage and can open it with an external viewer.
- **Support chat**: customer conversations, a single automated welcome message, admin replies
  guarded by a trusted Firebase custom claim and the Spring `ADMIN` role.
- **Profile settings**: display name, theme preference and profile photo. When Firebase Storage
  is unavailable, a compressed JPEG is stored as Base64 in the owner's Firestore profile.
- **Travel tools**: trip planner, expense tracking, photo gallery and itinerary sharing screens.
- **Navigation**: bottom tabs for Home, Explore, Trips, Bookings and Profile, plus a navigation
  drawer, quick tabs on the booking form and standard Android Back behavior.
- **Catalog fallback**: Spring Boot API first, Firestore backup second, Room local cache third.

Catalog counts were verified with `tools/firebase-sync/verify-catalog.mjs`: 25 destinations,
135 accommodations and 675 rooms, with 5–6 properties per destination and exactly 5 room types
per property.

## Technology stack

- Java 11 source, Android SDK (minSdk 23, targetSdk 37), AGP 9.5.1, Gradle wrapper included.
- AndroidX: AppCompat, RecyclerView, ViewPager2, DrawerLayout, Room.
- Material Components, Glide for image loading.
- Retrofit 2 + OkHttp 3 + Gson for the Spring Boot API.
- Firebase Auth, Cloud Firestore and Firebase Storage SDKs (BoM-managed).
- JUnit 4 unit tests; Espresso instrumentation tests are present but require a writable device.

## Application architecture

```
MainActivity (5 tabs / fragments)
  ├─ Home, Explore, Trips, Bookings, Profile
  └─ Nested activities: destination → stays → rooms → booking → payment → invoice

Catalog data:  Spring Boot REST API  →  Firestore backup  →  Room cache
Account data:  Spring Boot token/session + Firebase anonymous identity for cloud features
Support data:  Firestore conversations/messages with owner or admin access
```

The app is backend-first. A successful backend response is merged with Firestore enrichment; a
backend transport failure, 404 or 5xx falls back to Firestore; if Firestore is unavailable, the
Room cache is used. A data-source badge shows `Live Data`, `Firebase Backup` or `Offline Cached`.

## Backend dependency and configuration

The authentication, booking, payment and invoice flows require the separately maintained Spring
Boot backend to be running. This repository does not contain that backend and does not provide a
public API URL. The debug build defaults to the Android emulator host endpoint
`http://10.0.2.2:8082/api/`. For a physical device, point the app at your own machine's LAN
address; that address is developer-specific and must not be published as a production endpoint.

Configure the backend URL in one of three ways, without editing source code:

1. Add to `local.properties` (gitignored):
   ```properties
   travixaApiBaseUrl=http://<your-backend-host>:8082/api/
   ```
2. Pass a Gradle property:
   ```bash
   ./gradlew :app:assembleDebug -PtravixaApiBaseUrl=http://<your-backend-host>:8082/api/
   ```
3. Set the environment variable `TRAVIXA_API_BASE_URL`.

Release builds require an `https://` URL ending in `/api/` and fail validation otherwise.

## Firebase setup

`app/google-services.json` is included for the existing Firebase project used during
development. It is public client configuration, not a service account. To use a different
Firebase project, replace that file with your own Android app configuration for package
`com.project.travixa`.

Firestore and Storage rule files are provided at the repository root and in `firebase/`. The
root copies are the ones deployed by `firebase.json`; keep both copies identical. Deploy only
rules you have reviewed, for example:

```bash
firebase deploy --only firestore:rules
```

Firebase Storage is **not provisioned** in the development project, so the app retains the
Firestore Base64 fallback for profile photos. Do not enable billing or change the storage
architecture unless you intentionally choose to adopt Storage.

## Android Studio setup and build

1. Install Android Studio with Android SDK platform 37 and build tools.
2. Open this directory as an existing Android project.
3. Let Gradle sync download the wrapper dependencies.
4. Provide `local.properties` with your SDK path and, optionally, `travixaApiBaseUrl`.

Command-line checks:

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Instrumentation tests exist but may be blocked by device install restrictions; they are not part
of the default verification run.

## Running the app

- **Emulator:** start the backend on the host, then run the `debug` configuration. The default
  `10.0.2.2` host alias reaches the host machine's backend.
- **Physical device:** set `travixaApiBaseUrl` to a LAN address reachable from the device, build,
  then install the APK or press Run in Android Studio. The backend must be running separately.
- Browsing, Firestore backup and Room cache work without the backend; login, booking, payment and
  invoice require it.

## Demo payment disclaimer

Payments are simulated by the backend (`DEMO` method, `SUCCESS` status). No card details are
collected, no money is charged, and the generated invoice is labelled accordingly. This is not a
real payment gateway.

## Current limitations

- No public backend is bundled or configured; backend-dependent features need a local server.
- Firebase Storage is not provisioned; profile images use the Base64 fallback.
- Google Maps, social OAuth and FCM are not configured; map links use a geo-intent fallback.
- Password reset is unavailable because the backend does not expose a reset endpoint.
- The admin custom claim used for presentation is device-specific and must not be used in
  production.
- The backend invoice PDF retains the server's simulated-payment banner.

## Repository structure

```
app/src/main/java/com/project/travixa/   Java source (data, network, session, ui, util)
app/src/main/res/                        layouts, drawables, menus, values
app/src/main/AndroidManifest.xml         activities, permissions, FileProvider
app/google-services.json                 Firebase Android client configuration
firebase/                                Firebase rule copies
firestore.rules / storage.rules          Root rule files used by firebase.json
tools/firebase-sync/                     catalog seed/verify scripts
tools/firebase-catalog-importer/         Admin SDK importer (dry-run by default)
tools/backend-sync/                      optional PostgreSQL catalog seed helper
screenshots/                             genuine app screenshots
*.md                                    setup, audit and release documentation
```

## Screenshots

Genuine screenshots captured from the application are included:

| Home / catalog | Tourism information |
| --- | --- |
| ![Home](screenshots/home_final_audit.png) | ![Destination details](screenshots/destination_tourism_info.png) |

| Booking and payment | Invoice |
| --- | --- |
| ![Payment confirmed](screenshots/booking_payment_confirmed_final.png) | ![Invoice](screenshots/invoice_generated_final.png) |
