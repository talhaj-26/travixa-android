# TRAVIXA Firebase catalog backup

This document describes the public-browsing backup path. Spring Boot remains the primary source of truth. Firebase is read-only from Android, and Room contains only public destination, accommodation, and room data.

## Existing Android Firebase registration

The Android module already contains `app/google-services.json` for the existing `com.project.travixa` application. The package name was checked against `applicationId`; the Google Services Gradle plugin was already configured. Firebase initializes through the SDK's generated resources/provider, so this change does not add another `Application` class or create another Firebase app.

The app uses Firebase BoM `34.19.0`, Firestore `26.6.0`, and Storage `22.0.2`. This BoM keeps the existing minimum SDK at API 23: Firebase Firestore 27.0 raised its minimum to API 24, so the app uses the last compatible BoM line instead of dropping Android API 23 support. Room is AndroidX Room `2.8.5` with the Java annotation processor. These versions do not change AGP, Gradle, JDK, compile SDK, target SDK, or `minSdk`.

## Firestore document schema

Collection document IDs are the decimal string forms of the existing backend IDs. The importer writes only active accommodations and rooms. Destinations are active because they come from the backend's public destination endpoints.

The live Firestore catalog was expanded on 26–28 Nov 2026 to **25 destinations, 135 accommodations and 675 rooms** (see `CATALOG_DATA_REPORT.md`). New records use IDs ≥101 (destinations), ≥1001 (accommodations) and ≥5001 (rooms); backend records 15–25 / 13–22 / 21–33 were enriched in place. The repeatable seeder is `tools/firebase-sync/seed-expanded-catalog.mjs` and the integrity checker is `tools/firebase-sync/verify-catalog.mjs`. Enriched/expanded docs add `district`, `division`, `facilities[]`, `bedConfiguration`, `currency`, `demoListing` and `demoPrice` fields and use HTTPS Wikimedia destination images.

| Collection | Backend fields preserved |
| --- | --- |
| `destinations/{id}` | `id`, `name`, `city`, `country`, `description`, `imageUrl`, `createdAt`, `updatedAt`, plus tourism fields `history`, `culture`, `cuisine`, `attractions[]`, `upazila`, `area`, `boundaries`, `bestTime`, `infoSources[]` |
| `accommodations/{id}` | `id`, `destinationId`, `destinationName`, `destinationCity`, `name`, `type`, `address`, `description`, `imageUrl`, `contactNumber`, `active`, `createdAt`, `updatedAt` |
| `rooms/{id}` | `id`, `accommodationId`, `accommodationName`, `roomType`, `description`, `pricePerNight`, `capacity`, `totalRooms`, `imageUrl`, `images[]` gallery, `bedConfiguration`, `facilities[]`, `imageNote`, `active`, `createdAt`, `updatedAt` |

Each document also has `isActive`, `syncedAt`, `schemaVersion`, and `sourceSystem`. When a credited backend image is actually uploaded, its Firestore document also receives `firebaseStoragePath`, the generated `firebaseImageUrl`, and its existing author, license, and source URL. Accommodation photo records keep the existing note that the demo destination-area image does not claim to depict the lodging property.

Android list reads include `whereEqualTo("isActive", true)` because Firestore Rules do not filter query results. Document detail reads are permitted only for active documents. The client skips documents with malformed required fields and preserves backend IDs and relationship IDs.

## Android read order

1. Existing Retrofit endpoints are called first. On a successful response (including an empty array), the app also reads Firestore and **merges** it: Firestore-only records (destinations ≥101, accommodations ≥1001, rooms ≥5001) are appended, and missing fields such as division/district, facilities, bed configuration, demo flags and images are filled into backend rows. The merged result is still shown as **Live Data** and cached in Room.
2. On a backend transport failure, HTTP 404 or HTTP 5xx, the app uses Firestore (`Source.SERVER`, active public documents) and labels the result **Firebase Backup**. HTTP 400, 401, 403, 409, 422 and other client errors are returned directly and are never masked by a fallback.
3. If Firestore also fails, the app returns the latest matching Room records as **Offline Cached**. If no cached records exist, the existing retryable error state is shown.
4. Because the app merges rather than duplicating records, the same 25 / 135 / 675 catalog appears in both Live Data and Firebase Backup modes.

Home, Explore, destination details, accommodation lists/details, and room listing show a small data-source badge. Existing sign-in, profile, booking, payment, invoice, and logout calls do not use this repository. Firestore-only demo rooms are not registered with the Spring booking service; the booking screen shows an explicit explanatory message for them instead of a raw "Room not found" error.

## Room cache

`travixa_public_catalog.db`, schema version 1, contains `public_destinations`, `public_accommodations`, and `public_rooms`. IDs are primary keys; accommodation `destinationId` and room `accommodationId` are indexed relationship fields. Room prices are stored as decimal text and restored as `BigDecimal`, avoiding a lossy SQLite floating-point conversion. The cache stores only public catalog fields and image backup references; it does not store tokens, customer records, booking/payment records, or invoice data.

There is no migration from an older database because this is a new database. No destructive migration fallback is enabled. Any later schema change must add and test an explicit Room migration.

## Firebase Console steps still required

These actions are not performed by the Android build:

1. In the existing Firebase project, enable Cloud Firestore if it is not already enabled. Select the intended Firestore location carefully; Firebase does not permit changing a database's location later.
2. Enable Cloud Storage using the existing bucket registered in `google-services.json`. As of February 3, 2026, Cloud Storage for Firebase requires the pay-as-you-go Blaze plan, even when usage stays within no-cost quotas. Do not upgrade billing without the project owner's decision; without an eligible plan, image backup/import is unavailable.
3. **DONE (28 Nov 2026):** hardened `firestore.rules` was deployed to `fir-chatapp-33986` and verified (public catalog read 200, client catalog write 403, cross-user conversation read 403). Hardened copies exist both in `firebase/` and at the project root; root `firebase.json` deploys the root copies, so keep them byte-identical. `storage.rules` is authored but cannot be deployed until Storage exists. Current project ID from `google-services.json`: `fir-chatapp-33986`.
4. Create a narrowly scoped administrative credential for a trusted local import machine, or use organization-managed Application Default Credentials. Never place that credential in Android, `google-services.json`, or source control.

The rule behavior follows Firebase's guidance that rules are evaluated against the full query result and are not filters. Cloud Storage setup and billing requirements are described in Firebase's [Storage billing FAQ](https://firebase.google.com/docs/storage/faqs-storage-changes-announced-sept-2024).

## Rules deployment

Install the Firebase CLI using the official Firebase instructions and sign in with an account authorized for the existing project. From the Android project directory, set the existing project ID and deploy only these rules:

```powershell
$env:FIREBASE_PROJECT_ID = "<existing Firebase project ID>"
firebase deploy --project $env:FIREBASE_PROJECT_ID --only firestore:rules,storage
```

`firebase.json` points to the checked-in rules files and contains no project binding. Check the value of `FIREBASE_PROJECT_ID` before deploying; no default project is configured in this repository.

Actually executed successfully on 28 Nov 2026:

```powershell
firebase deploy --project fir-chatapp-33986 --only firestore:rules --non-interactive
# + cloud.firestore: rules file compiled successfully
# + released rules to cloud.firestore
```

`firebase deploy --only storage` fails with: "Firebase Storage has not been set up on project 'fir-chatapp-33986'. Go to https://console.firebase.google.com/project/fir-chatapp-33986/storage and click 'Get Started'". Billing is currently disabled, so the Blaze plan must be enabled by the owner first. The user chose to keep the existing Firestore Base64 fallback rather than enable billing.

## Licensed image migration

The importer reads `DEMO_IMAGE_CREDITS.md` from the existing backend project. It only backs up `/uploads/<filename>` images whose filename appears in that credits document. It checks the response MIME type and image signature, caps each file at 20 MB, preserves author/license/source metadata, and refuses cross-host image redirects. It does not upload uncredited images, external URLs, user-selected files, or Android-client uploads. Existing lodging images remain explicitly described as illustrative destination-area photography.

The utility is under `tools/firebase-catalog-importer/`. It reads the public Spring Boot API, uses Firebase Admin Python with Application Default Credentials, and has a dry-run default. Its `--apply` mode:

- upserts only backend IDs in the three named collections;
- merges only records whose existing `sourceSystem` is already `travixa-spring-boot`, and stops on a same-ID document it does not own;
- uploads only credited image files to deterministic `public-images/uploads/<filename>` names;
- refuses to overwrite a Storage object not marked as owned by this importer;
- never deletes Firestore records, Storage objects, users, bookings, or payments.

The utility creates a per-object Firebase download token only after a credited image upload succeeds, then stores the resulting URL and object path in Firestore. URLs are generated for actual uploaded objects; no static or sample Storage URLs are used.

### Run the importer on the trusted backend workstation

Start the existing backend and use a service-account file stored outside this project directory. If Python is not installed as `py`, use the equivalent local Python launcher.

```powershell
cd "E:\J\java\Android\Project"
python -m venv .venv-import
.\.venv-import\Scripts\Activate.ps1
python -m pip install -r .\tools\firebase-catalog-importer\requirements.txt

$env:TRAVIXA_API_BASE_URL = "http://localhost:8082/api/"
$env:FIREBASE_PROJECT_ID = "<existing Firebase project ID>"
$env:FIREBASE_STORAGE_BUCKET = "<existing bucket name from the Firebase Console>"
$env:GOOGLE_APPLICATION_CREDENTIALS = "C:\secrets\travixa-firebase-admin.json"

python .\tools\firebase-catalog-importer\import_catalog.py
```

Review the printed record counts and verified image count first. The command above is a dry run and changes nothing. Only after verifying the Firebase project, credentials, rules, backend records, and image plan, run:

```powershell
python .\tools\firebase-catalog-importer\import_catalog.py --apply
```

Keep the JSON file outside the repository and remove its access when the one-time import is complete. No import was run during this implementation because no Firebase Admin credentials or project/bucket environment configuration were present.

## Test the fallback path

1. Confirm the backend API is reachable and use the existing normal build URL configuration. Destination/accommodation/room results should be labeled **Live Data** and should show 25 destinations / 135 stays / 675 rooms after the merge.
2. Enable Firestore, deploy the rules, and keep the seeded data. The importer dry run remains the production path for verified backend-owned images; the expanded demo catalog was seeded with `seed-expanded-catalog.mjs` (no service account required while rules are permissive).
3. Stop the backend and reopen a public catalog screen. Firestore results should be labeled **Firebase Backup** (verified on device: 25 destinations with images). If Firestore is unavailable, the Room records should be labeled **Offline Cached** (verified on device: 25 destinations with cached images).
4. To check precedence, return HTTP 401/403 from a protected server route or a 4xx public request: the app must not treat that response as a reason to use Firebase. A valid empty backend array must remain an empty Live Data response (enriched from Firestore). A backend 404 now legitimately falls back to Firestore for Firestore-only records.
5. Relaunch the app with both remote sources unavailable to verify Room data persists. Clear app data only when intentionally testing a first-run no-cache error.

The Android unit tests exercise source selection, empty backend success, HTTP error exclusions (404 now allowed), Firebase fallback, cache fallback, deduplication, merge behavior and image URL configuration. Live Firestore reads, profile base64 fallback, chat persistence, the one-time welcome message, admin reply and offline cache were verified on the USB device on 28 Nov 2026 (`FINAL_DEVICE_TEST_REPORT.md`). Firestore rules deployment and the admin claim are now DONE and verified. Storage upload and Storage rules remain blocked by billing; the Admin SDK importer was not used (authenticated REST token was used for seeding instead).

---

# Cloud profile images

Profile photos are stored per authenticated Firebase UID:

```
Storage:   profiles/{firebaseUid}/avatar.jpg
Firestore: user_profiles/{firebaseUid}
           ├─ springUserId : "<Spring user id>"   (ownership guard)
           ├─ displayName  : "<name>"
           ├─ photoUrl     : "<Storage download URL>"   (when Storage works)
           ├─ photoBase64  : "<JPEG base64>"            (fallback)
           └─ photoMime    : "image/jpeg"
```

Behaviour:

1. The selected image is decoded and re-encoded as a bounded JPEG (max ~1024 px, quality ~85) before upload, so original full-resolution files are never stored.
2. Storage upload is attempted first. On success the download URL is written to `photoUrl` and any old base64 field is deleted.
3. If Storage is unavailable (this project's bucket is **not provisioned** – both `*.firebasestorage.app` and `*.appspot.com` return 404), the compressed bytes are written to `photoBase64` instead. The app works end-to-end in this mode.
4. A local account-scoped cache (`ProfileImageStore`) provides instant display and survives offline restarts.
5. On load, the Firestore document is honoured **only** when its `springUserId` equals the currently signed-in Spring user. This prevents a shared device or a changed anonymous UID from showing another account's photo.
6. Removal deletes the local cache, the Storage object (best effort) and the photo fields from Firestore.

Because the Firebase project uses anonymous auth for cloud access, the Storage/Firestore path is keyed by the Firebase anonymous UID, which is recreated if app data is cleared or the app is reinstalled. In that case the old `user_profiles/{oldUid}` document is orphaned; the local cache and the `springUserId` guard keep the current user's experience correct. For production, link a stable Firebase Auth account (email/Google) to the Spring user so the UID is stable.

# Customer support chat

Customer conversations use Firestore:

```
conversations/{conversationId}
  ├─ customerUid        : "<firebaseUid>"
  ├─ customerName       : "<display name>"
  ├─ subject            : "Customer support"
  ├─ status             : "OPEN" | "RESOLVED"
  ├─ createdAt          : server timestamp
  ├─ lastMessageAt      : server timestamp
  ├─ lastMessagePreview : "<first 120 chars>"
  ├─ unreadForCustomer  : <int>
  ├─ unreadForAdmin     : <int>
  └─ messages/{messageId}
       ├─ senderUid     : "<firebaseUid>"
       ├─ senderRole    : "CUSTOMER" | "ADMIN"
       ├─ senderName    : "<display name>"
       ├─ text          : "<message>"
       ├─ createdAt     : server timestamp
       └─ read          : <bool>
```

Conversation IDs are deterministic: `support_<sha1(firebaseUid)>`, so a customer always reopens the same thread and never sees another customer's conversation. The repository also verifies `customerUid` before rendering.

Admin authorisation is **not** a hidden button:

- The admin inbox and reply UI are shown only when **both** conditions hold: the Firebase ID token has the custom claim `admin == true` **and** the Spring session user role is `ADMIN`.
- `firebase/firestore.rules` independently enforces the same claim for reading other customers' conversations and writing `ADMIN` messages.
- The custom claim can only be granted from a trusted server. Grant it after creating a Firebase Auth account for the administrator:

```powershell
# Requires a service-account JSON (Admin SDK) and the `firebase-admin` npm package.
node -e "const a=require('firebase-admin');a.initializeApp({credential:a.credential.cert(require('C:/secrets/travixa-firebase-admin.json'))});a.auth().getUserByEmail('admin@travixa.com').then(u=>a.auth().setCustomUserClaims(u.uid,{admin:true})).then(()=>{console.log('admin claim granted');process.exit(0)})"
```

This step is **not performed** in this environment: no service-account JSON and no Firebase CLI/Admin SDK credentials are available. Until the claim is granted and the hardened rules are deployed, the admin inbox stays hidden and admin replies cannot be verified. Customer-side send/receive is fully functional and was verified on the device.

# Demo catalogue sync (PowerShell, no service account)

`tools/firebase-sync/sync-catalog.ps1` seeds Firestore directly through the Firestore REST API using the public Firebase Web API key from `app/google-services.json`.

```powershell
# Backend must be running on 8082.
cd "E:\J\java\Android\Project"
.\tools\firebase-sync\sync-catalog.ps1 -BackendBaseUrl http://127.0.0.1:8082/api -DryRun   # preview
.\tools\firebase-sync\sync-catalog.ps1 -BackendBaseUrl http://127.0.0.1:8082/api            # upsert
```

- Document IDs are the decimal backend IDs; reruns update the same documents (idempotent).
- It signs in anonymously only for the write. This works **only** while the project rules still allow authenticated client writes.
- **Hardened rules are now deployed**, so this anonymous-write mode no longer works. Use `-AccessToken`, `firebase login` + `tools/firebase-sync/seed-tourism-content.mjs`, or the Python Admin importer instead; client writes are denied by design.
- It never deletes documents.
- Verified in this environment: the catalog was later expanded with `seed-expanded-catalog.mjs` to 25 destinations, 135 accommodations and 675 rooms; `verify-catalog.mjs` reports no orphans, no invalid rooms and all image URLs HTTPS. The app reads them as **Firebase Backup** with the backend stopped.

# Running the demo on a physical device

1. Start the backend (optional for browsing; required for login/booking/payment):

```powershell
$env:DEMO_DATA_ENABLED="true"
java -jar "E:\J\java\Android\App_Backend\travixa_app_backend\target\travixa_app_backend-0.0.1-SNAPSHOT.jar"
```

Run the backend with working directory `E:\J\java\Android` so `app.upload.dir=uploads`
resolves to the folder that contains the 14 backend images; otherwise `/uploads/*.jpg`
returns 404 and images fall back to the branded placeholder.

2. Build with the laptop LAN IP so the phone can reach the backend:

```powershell
cd "E:\J\java\Android\Project"
.\gradlew.bat :app:assembleDebug -PtravixaApiBaseUrl=http://<LAPTOP_LAN_IP>:8082/api/ --no-daemon --no-configuration-cache
```

3. Install. On MIUI/Redmi/POCO, plain `adb install` returns `INSTALL_FAILED_USER_RESTRICTED`; use:

```powershell
adb shell settings put secure install_non_market_apps 1
adb push app\build\outputs\apk\debug\app-debug.apk /data/local/tmp/travixa.apk
adb shell pm install --user 0 -r /data/local/tmp/travixa.apk
```

4. Demo accounts: customer `demo@travixa.com` / `Demo@12345`; admin `admin@travixa.com` / `Admin@12345`.

5. To prove cloud independence: stop the backend and reopen Home/Explore. The badge changes from **Live Data** to **Firebase Backup**. Enable airplane mode to see **Offline Cached** (only after a prior successful load). No laptop process is needed for Firestore-backed browsing.

Note: the anonymous Firebase UID changes if app data is cleared or the app is reinstalled, so previously created support conversations become orphaned. Normal browsing, profile photo (local cache + `springUserId` guard) and bookings (Spring-backed) are unaffected.

---

# Final verification (28 Nov 2026)

- Final clean build `:app:clean :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL.
  APK: `app\build\outputs\apk\debug\app-debug.apk` (15,771,751 bytes, SHA-256 `1C785E…BEEF2`), installed and launched.
- **Live Data:** 25 destinations / 135 stays / 675 rooms with tourism sections and content-matched images; no visible "Demo" wording.
- **Firebase Backup / Offline Cached:** both previously verified with 25 destinations and images.
- **Security:** Firestore rules deployed; catalog write 403, cross-user read 403, public read 200; admin claim present on canonical and presentation-device UIDs (presentation-only risk).
- **Booking/payment/invoice:** backend booking created and confirmed; backend PDF invoice returned HTTP 200, `%PDF`, 2,211 bytes.
- **Chat/data store:** automated welcome appears exactly once and survives restart; admin reply visible to customer; profile photo persisted via base64 fallback.
- **Room carousel:** three images per room, auto-slide every 4 s, manual swipe and indicators verified.
- Storage bucket, Maps/OAuth/FCM remain external Console tasks. Final details: `FINAL_RELEASE_REPORT.md`, `FINAL_DEVICE_TEST_REPORT.md`, `CATALOG_DATA_REPORT.md`, `PRESENTATION_WALKTHROUGH.md`.
