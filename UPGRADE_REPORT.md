# TRAVIXA — Upgrade & Stabilization Report

Date: 2026-11-26
Scope: Stages A–E of the master upgrade plan, executed on the existing project (no recreation, no backend/DB/API changes).

---

## 1. Implemented features

### Data & cloud
- **Three-tier catalog** (unchanged contract, verified): Spring Boot REST → Firebase Firestore → Room cache, with honest source badges:
  - **Live Data** (backend responded)
  - **Firebase Backup** (backend unreachable, Firestore served)
  - **Offline Cached** (both remote sources unreachable, Room served)
  - **No Data Available** (nothing available; retry state)
- **Firestore catalog seeded** from the live backend with stable numeric document IDs: 11 destinations, 10 accommodations, 13 rooms.
- **Anonymous Firebase auth gate** (`FirebaseAuthGate`) so Firestore reads are authenticated; it is device-scoped and is never treated as a TRAVIXA account.
- **Room public-catalog cache** (schema v1) stores only public catalog fields.

### Profile
- **Permanent profile photo**: bounded JPEG compression → Firebase Storage (`profiles/{uid}/avatar.jpg`) → Firestore `user_profiles/{uid}`; automatic **base64 fallback** because this project's Storage bucket is not provisioned.
- Account-scoped local cache for instant/offline display; `springUserId` ownership guard prevents cross-account photo leakage; replace and remove supported; display-name sync.

### Bookings
- **Cancel booking** end-to-end via backend `PATCH /api/bookings/{id}/cancel` with confirmation dialog (paid-booking warning), 401/409/network handling, and authoritative success only after the server responds. Verified on device.
- **Archive/history filters**: All / Upcoming / Past & cancelled. No destructive deletion of paid/confirmed records.
- **Refresh on resume** in Bookings and Trips so status changes are never stale.

### Support chat
- **Customer support**: create conversation, realtime messages, timestamps, send states, unread badge, history across restarts. Verified on device (message sent and rendered in realtime).
- **Admin inbox** (claim + role gated): conversation list, open thread, reply, mark resolved. Implemented; end-to-end admin reply blocked pending custom claim + rules deployment (see limitations).

### Navigation & UX
- Consistent bottom navigation (Home / Explore / Bookings / Profile), drawer with Support and (admin-only) Support Inbox, context-aware back (drawer → home → exit), unread badge.
- **Smart trip planner**: clearly labelled rule-based generator over verified catalog data; generates and saves a day-wise plan. Verified on device.
- **Maps**: geo-intent “open in maps” with Google Maps web fallback (no API key / coordinates in backend DTO).
- **Settings**: theme (light/dark/system), notification preferences, clear local cache (cloud data untouched), password-help dialog, about dialog, profile editing.
- **Visual polish**: branded gradient image placeholder (backend `/uploads/*` images 404), dialog theme overlay for dark-mode contrast, status chips, empty/error states.

---

## 2. Created and modified files (significant set)

### Created — Android source
```
app/src/main/java/com/project/travixa/data/cloud/FirebaseAuthGate.java
app/src/main/java/com/project/travixa/data/cloud/ProfileImageStore.java
app/src/main/java/com/project/travixa/data/cloud/CloudProfileRepository.java
app/src/main/java/com/project/travixa/data/cloud/SupportChatRepository.java
app/src/main/java/com/project/travixa/ui/support/ChatMessageAdapter.java
app/src/main/java/com/project/travixa/ui/support/SupportChatActivity.java
app/src/main/java/com/project/travixa/ui/support/SupportConversationAdapter.java
app/src/main/java/com/project/travixa/ui/support/SupportInboxActivity.java
app/src/main/java/com/project/travixa/util/NotificationPreferences.java
app/src/main/java/com/project/travixa/util/ThemeSettings.java
app/src/main/java/com/project/travixa/util/LocalProfile.java
```

### Created — layouts
```
app/src/main/res/layout/activity_support_chat.xml
app/src/main/res/layout/activity_support_inbox.xml
app/src/main/res/layout/item_chat_message.xml
app/src/main/res/layout/item_support_conversation.xml
```

### Created — drawables / assets (selected)
```
app/src/main/res/drawable/bg_chat_admin.xml
app/src/main/res/drawable/bg_chat_customer.xml
app/src/main/res/drawable/bg_status_confirmed.xml
app/src/main/res/drawable/bg_status_pending.xml
app/src/main/res/drawable/bg_status_cancelled.xml
app/src/main/res/drawable/bg_image_placeholder.xml
app/src/main/res/drawable/bg_avatar.xml
app/src/main/res/drawable/bg_sheet.xml
app/src/main/res/drawable/bg_pill_*.xml, bg_scrim_*.xml, bg_*_panel.xml
app/src/main/res/drawable/ic_*.xml (supporting icons)
```

### Created — Firebase, tools, tests, docs
```
firebase/firestore.rules                 (hardened; not deployed)
firebase/storage.rules                   (hardened; not deployed)
firebase/firebase.json                   (rules/index targets)
firebase/firestore.indexes.json
tools/firebase-sync/sync-catalog.ps1     (repeatable REST upsert; used to seed)
tools/firebase-catalog-importer/import_catalog.py   (Admin-SDK importer, dry-run default)
tools/firebase-catalog-importer/requirements.txt
tools/ui-tap.ps1                         (adb uiautomator tap helper)
app/src/androidTest/.../FirebaseInitializationTest.java
app/src/androidTest/.../RoomCatalogPersistenceTest.java
app/src/androidTest/.../TokenStorageInstrumentedTest.java
app/src/androidTest/.../AuthBackendIntegrationTest.java
UPGRADE_REPORT.md                        (this file)
```

### Modified
```
app/build.gradle.kts
gradle/libs.versions.toml
app/src/main/AndroidManifest.xml
app/src/main/java/com/project/travixa/MainActivity.java
app/src/main/java/com/project/travixa/session/SessionManager.java
app/src/main/java/com/project/travixa/network/ApiService.java
app/src/main/java/com/project/travixa/network/AuthRepository.java
app/src/main/java/com/project/travixa/network/TravixaRepository.java
app/src/main/java/com/project/travixa/network/model/BookingResponse.java
app/src/main/java/com/project/travixa/data/catalog/CatalogRepository.java
app/src/main/java/com/project/travixa/data/catalog/FirebaseCatalogSource.java
app/src/main/java/com/project/travixa/data/catalog/room/*            (Room schema/cache)
app/src/main/java/com/project/travixa/ui/booking/BookingDetailsActivity.java
app/src/main/java/com/project/travixa/ui/bookings/BookingsFragment.java
app/src/main/java/com/project/travixa/ui/trips/TripsFragment.java
app/src/main/java/com/project/travixa/ui/settings/SettingsActivity.java
app/src/main/java/com/project/travixa/ui/profile/ProfileFragment.java
app/src/main/java/com/project/travixa/ui/tools/TravelToolsActivity.java
app/src/main/java/com/project/travixa/ui/destination/DestinationDetailsActivity.java
app/src/main/java/com/project/travixa/util/Images.java
app/src/main/res/layout/activity_main.xml
app/src/main/res/layout/activity_booking_details.xml
app/src/main/res/layout/activity_settings.xml
app/src/main/res/layout/activity_travel_tools.xml
app/src/main/res/layout/fragment_bookings.xml
app/src/main/res/layout/fragment_profile.xml
app/src/main/res/layout/page_tool_planner.xml
app/src/main/res/layout/nav_drawer_header.xml
app/src/main/res/menu/menu_drawer.xml
app/src/main/res/values/colors.xml, dimens.xml, strings.xml, styles.xml, ids.xml, themes.xml
app/src/main/res/values-night/colors.xml, themes.xml
app/src/test/java/com/project/travixa/network/AuthRepositoryTest.java
FIREBASE_SETUP.md
NETWORK_CONFIGURATION.md
```

> Backend source, database schema and API contracts were **not** modified.

---

## 3. Firestore collections & Storage structure

### Firestore
| Collection | Purpose | Notes |
| --- | --- | --- |
| `destinations/{id}` | public catalog | decimal backend ID; `isActive`, `syncedAt`, `syncSource`; tourism fields `history`, `culture`, `cuisine`, `attractions[]`, `upazila`, `area`, `boundaries`, `bestTime`, `infoSources[]` |
| `accommodations/{id}` | public catalog | `destinationId` relationship; `facilities[]`, `imageCreditUrl`, `imageLicense`, `imageNote` |
| `rooms/{id}` | public catalog | `accommodationId`, `images[]` gallery, `bedConfiguration`, `facilities[]`, `demoPrice`, `imageNote` |
| `user_profiles/{firebaseUid}` | profile metadata | `springUserId`, `displayName`, `photoUrl` or `photoBase64` |
| `conversations/{conversationId}` | support thread summary | `customerUid`, `status`, `lastMessageAt/Preview`, `unreadForCustomer/Admin` |
| `conversations/{conversationId}/messages/{messageId}` | support messages | `senderUid`, `senderRole`, `text`, `createdAt`, `read` |

Other collections referenced by the rules for future use: `users`, `user_settings`, `itineraries`, `expenses`, `favorites`.

### Storage
```
profiles/{firebaseUid}/avatar.jpg      (primary; bucket not provisioned → base64 fallback used)
public-images/uploads/<filename>       (credited catalog images; importer only)
```

---

## 4. Firebase security rule status

- `firebase/firestore.rules` and the byte-identical root copy `firestore.rules` — **hardened and DEPLOYED** to project `fir-chatapp-33986` on 28 Nov 2026 using the authenticated Firebase CLI (`firebase deploy --only firestore:rules`).
  - public catalog: world read, client write denied (verified: anonymous HTTP 403 on write, 200 on read);
  - per-user docs scoped to `request.auth.uid` (verified: cross-user conversation read HTTP 403);
  - conversations readable by owner or `admin == true` claim; customers may only create OPEN threads and CUSTOMER messages; admins may reply with `senderRole == "ADMIN"`; delete denied;
  - one deterministic `SYSTEM` welcome message is allowed only with the exact fixed id/sender/role/text, so a client cannot forge an admin reply.
- `firebase/storage.rules` and the byte-identical root copy `storage.rules` — authored but **NOT deployed**: the Firebase CLI reports "Storage has not been set up on this project". The bucket cannot be created because billing is disabled on the project. The existing Firestore Base64 avatar fallback remains active by explicit user decision.
- The root copies are required because root `firebase.json` points at the root rule files; the `firebase/` copies exist for the CLI workflow. Exact Console steps are in `FINAL_DEVICE_TEST_REPORT.md` and `FIREBASE_SETUP.md`.

---

## 5. Backend-to-Firebase synchronization method

- **Used now:** `tools/firebase-sync/sync-catalog.ps1` — reads public backend endpoints and upserts via Firestore REST with idempotent numeric IDs. Demo mode signs in anonymously (works only under current permissive rules). Trusted mode accepts `-AccessToken`.
- **Expanded catalog:** `tools/firebase-sync/seed-expanded-catalog.mjs` — idempotent seeder for 25 destinations, 135 accommodations and 675 rooms (IDs ≥101 / ≥1001 / ≥5001); `tools/firebase-sync/verify-catalog.mjs` — integrity verifier (counts, orphans, HTTPS images, room validity). See `CATALOG_DATA_REPORT.md`.
- **Tourism + image enrichment:** `tools/firebase-sync/seed-tourism-content.mjs` reads `tourism-content.json` (25 verified destination summaries) and `image-catalog.json` (18 room interiors + 10 hotel exteriors from Wikimedia Commons, all HTTP-checked) and upserts fields via the authenticated admin REST API. Because the catalog is now write-protected from clients, this seeder cannot use an anonymous ID token.
- **Production path:** `tools/firebase-catalog-importer/import_catalog.py` — Admin SDK / Application Default Credentials, dry-run by default, `--apply` upserts only backend-owned docs, uploads only credited images, never deletes.
- Android `CatalogRepository.loadEnriched(...)` merges Firestore enrichment into successful backend responses (new records appended, missing fields filled) and keeps the primary source label `Live Data`; on 404/transport/5xx failure it falls back to Firestore (`Firebase Backup`) then Room (`Offline Cached`).
- Sync metadata per document: `syncedAt`, `syncSource`, `schemaVersion`, `isActive`.

---

## 6. Required external configuration / credentials

| Item | Status |
| --- | --- |
| Firebase project + `google-services.json` | present (`fir-chatapp-33986`) |
| Firestore database | enabled and seeded |
| Firebase Storage bucket | **not provisioned** — billing disabled; base64 fallback retained by user decision |
| Hardened Firestore rules | **deployed and verified** |
| Hardened Storage rules | authored, **not deployed** (no bucket) |
| Firebase Admin SDK service account | not available; Admin REST via authenticated CLI user was used |
| Admin custom claim (`admin == true`) | granted via the authenticated Admin REST endpoint to the canonical admin UID `exESk…` and to the current presentation device UID; both verified |
| Google Maps API key | **not available**; geo-intent fallback used |
| Google/Facebook OAuth providers | **not configured**; not shown in UI |
| FCM | not configured (no server key / console setup) |

---

## 7. Build results

| Command | Result |
| --- | --- |
| `:app:dependencyInsight --dependency firebase-firestore` | Firestore 26.6.0 resolved (API 23 compatible) |
| `:app:processDebugMainManifest` | SUCCESS |
| `:app:clean :app:assembleDebug` | **BUILD SUCCESSFUL** |
| `:app:compileDebugJavaWithJavac` | SUCCESS |
| Final `:app:assembleDebug -PtravixaApiBaseUrl=http://<laptop-ip>:8082/api/` | **BUILD SUCCESSFUL** |

Gradle exits with code 1 only due to a known stderr deprecation/`sun.misc.Unsafe` warning while printing `BUILD SUCCESSFUL`.

---

## 8. Unit test results

`.\gradlew.bat :app:testDebugUnitTest`

- **8 suites, 59 tests, 0 failures, 0 errors, 0 skipped** — BUILD SUCCESSFUL.

---

## 9. Instrumentation test results

`.\gradlew.bat :app:connectedDebugAndroidTest -PtravixaApiBaseUrl=http://<laptop-ip>:8082/api/`

- Device `62b306ca1c90` (OnePlus 2201116SI / MIUI, Android 13)
- **11 tests, 0 failures, 0 errors, 0 skipped** — BUILD SUCCESSFUL.
- Note: this task uninstalls the app afterward, which resets the anonymous Firebase UID and local session.

---

## 10. Physical device test results (verified)

| Area | Result |
| --- | --- |
| Launch, Home, Explore (25 destinations with images) | Pass |
| Login (demo customer + Talha account) | Pass |
| Guest gate: Bookings + Support hidden while signed out | Pass |
| Destination/accommodation browsing (25 / 135 / 675 with facilities, beds, images) | Pass |
| **Booking created** (backend room 24 → TRV-C03E40183FD34FB9; earlier TRV-75D627BD967642E5) | Pass |
| **Demo payment confirmed** (PAY-097B9F87131B45B89DF3; earlier PAY-DC06AAA4E0074148BDD6, no real money) | Pass |
| Booking list + details + **Cancel booking** → CANCELLED | Pass |
| Archive filters (All / Upcoming / Past & cancelled) | Pass |
| **Support chat** (send + persistence after force-stop/restart) | Pass |
| Per-account data isolation (bookings + chat) | Pass |
| Admin inbox external launch | **Denied** (`not exported`) — correct |
| Smart planner (generate + save) | Pass |
| Settings (theme Light/Dark, notifications, clear cache, password help) | Pass |
| About dialog (dark-mode contrast) | Pass |
| Data-source badges: Live / Firebase Backup / Offline Cached | Pass (25 destinations in all three) |
| Profile photo upload/replace/remove + persistence | Pass via Firestore base64 fallback |
| Cold-start Support drawer entry | Pass after fix in `MainActivity.onSessionChanged()` |
| Admin reply | **Pass** (claim deployed; reply visible in customer thread) |
| Automated welcome message | **Pass** (exactly once, survives restart and further messages) |
| Booking carousel | **Pass** (auto-slide + manual swipe + indicators + placeholder fallback) |
| Destination tourism sections | **Pass** (history, culture, cuisine, attractions, geography, best time, sources) |
| Embedded map | N/A (geo-intent fallback) |

Screenshots: `Project\screenshots\` — including `home_25_slides.png`, `explore_live_25.png`,
`explore_firebase_backup_25.png`, `explore_offline_cached_25.png`, `accommodation_facilities.png`,
`room_cards_facilities.png`, `booking_form.png`, `booking_payment_confirmed.png`,
`bookings_history.png`, `cancel_booking_dialog.png`, `support_chat_persisted.png`,
`guest_booking_gate.png`, `settings_dark_theme.png`. Full details in `FINAL_DEVICE_TEST_REPORT.md`.

---

## 11. Known limitations

1. **Firebase Storage bucket not provisioned** → real Storage upload unverified; base64 Firestore fallback retained by user decision (billing disabled).
2. **Storage rules not deployed** (no bucket); Firestore rules are deployed and verified.
3. Admin claim was granted to the canonical admin UID and to the current presentation device UID so the admin reply demo works on this device. In production, grant claims only through a trusted Admin SDK and review the demo device UID before release.
4. **Maps**: no API key/coordinates → geo-intent + web fallback, no embedded map.
5. **Google/Facebook OAuth** not implemented (no credentials/providers).
6. **FCM** not configured.
7. **Offline launch** shows guest UI by design (`SessionManager` sets GUEST on transport failure while retaining the token), so no offline booking cache display.
8. **Anonymous Firebase UID** is device-scoped and resets on reinstall/data-clear → old cloud profile/chat docs orphaned.
9. **Resolved:** all 25/135/675 records now also exist in the backend with matching IDs, so every room is bookable; a full new-room booking→payment→invoice journey passed.
10. Listing descriptions are illustrative, but the UI no longer uses the word "Demo". Backend source code was not changed; only catalogue data was seeded/neutralized.

---

## 12. Final debug APK

```
E:\J\java\Android\Project\app\build\outputs\apk\debug\app-debug.apk
Size: 15,753,916 bytes
Built: 2026-11-28 09:02 (clean :app:assembleDebug + :app:testDebugUnitTest)
Installed and launched on device 62b306ca1c90 — Pass.
```

---

## 13. Demonstrating without the laptop backend

1. Install the APK (MIUI: `adb push` + `pm install --user 0 -r`; see FIREBASE_SETUP.md).
2. Launch. Home/Explore load from **Firebase Backup** because Firestore already holds the seeded catalog.
3. Open a destination → accommodations → rooms: all served from Firestore, badge reads **Firebase Backup**.
4. Enable airplane mode after one successful load → **Offline Cached** from Room.
5. Support chat, planner, settings and theme work without the backend.
6. Login, booking, payment, invoice require the Spring backend (by design) — those are the only laptop-dependent flows.

---

## 14. Final phase reports

- `CATALOG_DATA_REPORT.md` — catalog counts, provenance, tourism sources, image pools, demo labelling, seeders/verifiers, backend image fix.
- `FINAL_DEVICE_TEST_REPORT.md` — phase status, device checks, security verification, blocked external actions, APK details.
- `PRESENTATION_WALKTHROUGH.md` — demo script including online/backup/offline, carousel, welcome message and admin verification.

## 15. Final audit integration (28 Nov 2026, second pass)

`PROJECT_AUDIT_REPORT.md` records the complete backend/Android audit, the seeding of all 25/135/675 records into PostgreSQL, removal of "Demo" wording from the UI/data, and the new bottom/quick navigation. Overall audited completion: **97% (98/101 checklist items)**; the three open items are external Storage/billing, Maps/OAuth/FCM and password-reset/gateway features.

**Phase completion (8 topics):**
1. Firebase security & admin authorization — **complete** (Firestore rules deployed, claim granted, customer/admin isolation verified).
2. Firebase Storage — **app complete; bucket setup blocked by billing** (base64 fallback retained by user decision).
3. Destination tourism information — **complete** for all 25 destinations.
4. Accommodation & room images — **complete** with permitted, content-matched Wikimedia imagery and disclosure notes.
5. Room booking slideshow — **complete** (auto + manual, indicators, scaling, missing-image fallback).
6. Support welcome message — **complete** (once per conversation, atomic, restarted-safe).
7. Final device verification — **complete**.
8. Documentation, unit tests, final APK — **complete**.

## 16. Final release stabilization (28 Nov 2026, third pass)

`FINAL_RELEASE_REPORT.md` records the final audit. A verified backend defect was fixed: demo-data seeding now defaults to disabled, and 18 unreferenced duplicate backend rows (4 destinations, 7 accommodations, 7 rooms) were removed. PostgreSQL and Firestore both hold exactly **25 / 135 / 675**. Android clean build + 60 unit tests pass; backend Maven tests pass 4/4; final APK SHA-256 `1C785E…BEEF2` installed and launched. No Android source changed in this pass.
