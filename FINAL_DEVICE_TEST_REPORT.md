# TRAVIXA — Final Physical Device Test Report

**Date:** 28 Nov 2026
**Device:** `62b306ca1c90` — OnePlus 2201116SI / MIUI, Android 13, 1080×2400, density override 352
**ADB:** `E:\J\java\Android\Sdk\platform-tools\adb.exe`
**Backend:** Spring Boot jar, port 8082, working directory `E:\J\java\Android`, LAN `<laptop-ip>`
**Final APK:** `E:\J\java\Android\Project\app\build\outputs\apk\debug\app-debug.apk`
(15,753,916 bytes, clean build 28 Nov 2026 09:02)

## Topic status summary (8 requested topics)

| # | Topic | Status |
| --- | --- | --- |
| 1 | Firebase security & admin authorization | **Complete** — Firestore rules deployed and verified; admin claim granted; admin/customer isolation verified |
| 2 | Firebase Storage | **App complete; bucket blocked** — billing disabled; base64 fallback kept by user decision |
| 3 | Destination tourism information | **Complete** — 25 destinations with sourced sections |
| 4 | Accommodation & room images | **Complete** — content-matched permitted images with disclosure notes |
| 5 | Room booking image slideshow | **Complete** — auto-slide, manual swipe, indicators, fallback |
| 6 | Support automatic welcome message | **Complete** — once per conversation, restart-safe |
| 7 | Final device verification | **Complete** |
| 8 | Docs, unit tests, final APK | **Complete** |

## Verified device checks

### Catalog and UI
- Home carousel shows **25 slides**; Explore shows **25 DESTINATIONS** with real images.
- Rangamati (Firestore-only destination) shows division text, **5 stays**, facilities chips
  (Wi-Fi, Air Conditioning, Restaurant, Room Service, Parking, 24-hour Front Desk) and
  **5 room types** with image, bed configuration, facilities and indicative prices.
- Accommodation details hide the demo note when the description already discloses "demo" and
  hide the unverified contact row for demo listings.
- Hotel images served by the backend `/uploads/*.jpg` now render (HTTP 200 `image/jpeg`).
- Backend-online list merges Firestore enrichment: 25 destinations / 135 stays / 675 rooms.
- **Tourism sections verified** on Rangamati and Sajek in both Live Data and Firebase Backup:
  history, culture, cuisine, attraction chips, upazila, area, boundaries, best time and a
  `VERIFIED SOURCES` footer. Missing sections are hidden; unavailable cuisine says so explicitly.
- **Content-matched images verified:** accommodation hero images are Wikimedia hotel photos with
  a visible "illustrative stock photography, not this demo property" note; room cards use real
  bedroom interiors, not destination photos.

### Room booking slideshow
- Booking screen now shows a 180dp full-width `ViewPager2` with three images per room.
  Auto-advance every 4 s was verified by two screenshots 5 s apart showing different room photos
  and a moved indicator dot. A manual left swipe changed the image immediately. Room type,
  accommodation, capacity, bed, facilities, price, image disclosure note and server-confirmed
  estimate text all render below the carousel. A missing image list falls back to a single
  placeholder slide.

### Booking and payment (confirmed)
1. Signed in as **demo@travixa.com** (also verified Talha Jubayer / talhaj@travixa.com).
2. Sajek Valley → Hilltop Resort → **Hill View Villa** (backend-known room 24) → dates
   29 Nov–1 Dec 2026 → 1 guest / 1 room → estimate BDT 12,000.00.
3. Final re-test produced booking reference **TRV-C03E40183FD34FB9**, server total BDT 12,000.00
   (earlier pass: TRV-75D627BD967642E5).
4. Demo payment produced transaction **PAY-097B9F87131B45B89DF3** (earlier:
   PAY-DC06AAA4E0074148BDD6), status **CONFIRMED**,
   "Demo payment successful" (no real money).
5. Bookings list showed the confirmed booking; details showed customer Talha Jubayer,
   dates, nights, guests, rooms and server total.
6. `Cancel booking` dialog explained no automatic refund; after confirmation the server
   changed the status to **CANCELLED** and the list/detail reflected it.
7. A Firestore-only demo room correctly returns the explanatory "not connected to the booking
   service" message instead of a raw "Room not found with id …" error.

### Firebase login, chat and data store
- Guest state: Bookings shows **"Sign in to continue"**; drawer hides Support and Logout.
- Demo customer login succeeded; bookings showed only that account's own record
  (**TRV-403DD364A1F64718** Ocean View Hotel), not Talha's — per-user isolation observed.
- Support chat: message sent and rendered; after force-stop/restart both messages were still
  present (Firestore `conversations/{id}/messages`).
- Explicit external launch of the admin inbox was denied by Android:
  `SecurityException: Permission Denial … not exported from uid 10314`.
- Drawer hides "Support inbox" for a non-admin customer.
- Firestore REST audit: 25 destinations, 135 accommodations, 675 rooms, conversations
  (with messages), 3 user profiles.
- **Hardened Firestore rules are deployed**: anonymous client write to `destinations/101`
  returned HTTP 403; reading another user's conversation returned HTTP 403; public catalog
  read returned HTTP 200.
- **Admin claim verified:** granted to the canonical admin UID via the authenticated Admin REST
  endpoint, then `admin@travixa.com` / `Admin@12345` could open the Support inbox, see both
  conversations and send a reply ("Verified admin reply from TRAVIXA team"). The reply was
  visible in the demo customer's thread.
- For the presentation device, the Firebase `admin` claim was also granted to the device's
  anonymous UID (`szTNF…`) through the Admin REST endpoint so the admin inbox can be opened
  after signing in as `admin@travixa.com`. Both UIDs with the claim are listed in the final
  `firebase auth:export` check. Ordinary customers still fail the Spring `ADMIN` role check,
  and the inbox remains `exported=false`.
- **Welcome message:** first customer message created exactly one `SYSTEM` message with the
  required text. Sending a second message and force-stopping/restarting the app still showed
  one welcome bubble; Firestore shows a single deterministic `welcome_<conversationId>` doc.
  Admin replies render as support-side bubbles, not as "You".

### Profile and settings
- Theme Light → Dark → Light applied immediately; "Current theme" text updated.
- Profile photo selected from device gallery, saved via Firestore fallback with the explicit
  message "saved to your cloud profile (Firestore backup)"; avatar rendered and persisted
  after app restart; "Remove photo" action appeared.
- Settings rendered: Appearance, notification toggles with FCM caveat, Clear local cache,
  Password & account help, Privacy details.
- **Bug found and fixed:** on a cold start the Support drawer entry stayed hidden because
  session validation finished after `onResume`. `MainActivity.onSessionChanged()` now refreshes
  the support entry, and `refreshSupportEntry()` removes the previous unread listener before
  re-subscribing. Verified after reinstall: Support is visible again after cold start.

### Data-source fallback scenarios
| Scenario | Action | Result |
| --- | --- | --- |
| A — backend online | Backend running, app relaunched | `Live Data`, 25 destinations, images, merged facilities/rooms |
| B — Firebase backup | Backend process stopped, app relaunched | `Firebase Backup`, **25 destinations** with images after backend timeout (~30 s) |
| C — offline cache | Wi-Fi/data disabled (`svc wifi disable`, `svc data disable`), app relaunched | `Offline Cached`, **25 destinations** with images from Room + Glide disk cache |
| D — security | Guest gating, per-account data, non-exported admin inbox | Pass (see above) |

Network/backend were restored after the tests; final APK was installed and launched with
`Live Data` working.

### Build and tests
- `:app:clean :app:assembleDebug :app:testDebugUnitTest -PtravixaApiBaseUrl=http://<laptop-ip>:8082/api/`
  → **BUILD SUCCESSFUL** (45/45 tasks executed).
- Unit tests: 8 suites, 59 tests, 0 failures.
- Catalog verifier: `node tools/firebase-sync/verify-catalog.mjs` → 25 / 135 / 675, no orphans,
  no invalid rooms, all images HTTPS.
- Final APK installed with MIUI flow (`install_non_market_apps=1`, `adb push`, `pm install --user 0 -r`)
  and launched to `com.project.travixa/.MainActivity`.

### Final integration pass (second pass, 28 Nov 2026)
- Backend catalog seeded to 25/135/675 with matching IDs; all rooms bookable.
- Full journey on a newly seeded room: Rangamati (101) → Rangamati Heritage Hotel (1111) → Standard Room (5551) → booking `TRV-C668840090D44B21` → payment `PAY-C80A6A7EB20C48D4A866` → invoice `INV-09D0D11E1E7640949E81.pdf`. PostgreSQL row shows `CONFIRMED`, `SUCCESS`, BDT 8,000.00.
- Bottom navigation verified on destination details, accommodation list/details and room selection; toolbar quick tabs verified on booking form; Payment and Invoice have no bottom bar.
- Tab switching from a nested screen returned to one MainActivity, preserved Bookings list state, and Android Back returned to Home.
- No "Demo" wording observed on booking, payment or invoice screens.

### Final release pass (28 Nov 2026, third pass)
- Backend demo initialization disabled by config; 18 duplicate unreferenced rows removed; PostgreSQL and Firestore both show 25 / 135 / 675.
- Backend rebuilt with `mvnw test package`: 4/4 tests pass; API smoke: destinations 200 (25), accommodations 200 (135), room 5551 200; zero API "demo" words.
- Invoice REST check: HTTP 200, `application/pdf`, 2,211 bytes, `%PDF` magic, invoice number assigned.
- Security REST re-check: public catalog read 200, client catalog write 403, cross-user conversation read 403, Storage bucket 404.
- Final APK rebuilt (same SHA-256 as prior verified build), installed and launched; Explore shows 25 destinations with `Live Data`; UI dump has 0 "demo" occurrences.
- Instrumentation tests intentionally not run (would uninstall app/reset session/admin access).

## Blocked / not verifiable in this environment

| Item | Status / exact external action required |
| --- | --- |
| Deploy hardened Firestore rules | **DONE** (`firebase deploy --project fir-chatapp-33986 --only firestore:rules`). Verified by REST: write 403, cross-user read 403, public read 200. |
| Admin claim | **DONE** for canonical admin UID; verified admin reply end-to-end. Future claims must be granted with Admin SDK, never from the client. |
| Deploy Storage rules | BLOCKED: run `firebase deploy --only storage` after the bucket exists. CLI currently says "Firebase Storage has not been set up on project 'fir-chatapp-33986'". |
| Firebase Storage bucket | BLOCKED: project billing is disabled. Owner must open https://console.firebase.google.com/project/fir-chatapp-33986/storage, click Get Started, enable the Blaze plan (billing account), then create the default bucket `fir-chatapp-33986.firebasestorage.app`. User chose to keep the Firestore Base64 fallback instead of enabling paid billing. |
| Maps, OAuth, FCM | Supply Google Maps API key / OAuth providers / FCM server configuration in Firebase Console and app config. |

Instrumentation tests were **not rerun** in this final pass because `connectedDebugAndroidTest`
uninstalls the app and resets the anonymous Firebase UID/session; the previous run passed
11/11 tests and the final manual device walkthrough covered the same critical flows.

## Screenshots

Organized under `Project\screenshots\`. New walkthrough captures:
`home_25_slides.png`, `home_final_launch.png`, `explore_live_25.png`,
`explore_firebase_backup_25.png`, `explore_offline_cached_25.png`,
`destination_bandarban.png`, `stays_rangamati_5.png`, `accommodation_facilities.png`,
`room_cards_facilities.png`, `booking_form.png`, `booking_payment_confirmed.png`,
`bookings_history.png`, `booking_details.png`, `cancel_booking_dialog.png`,
`profile_photo_upload.png`, `profile_photo_persisted.png`, `settings_dark_theme.png`,
`support_chat_persisted.png`, `guest_booking_gate.png`, `demo_customer_login.png`.

Added for this upgrade: `destination_tourism_info.png`, `accommodation_hotel_image.png`,
`room_gallery_cards.png`, `booking_carousel_1.png`, `booking_carousel_2.png`,
`booking_carousel_manual_swipe.png`, `support_welcome_message.png`,
`admin_support_inbox.png`, `admin_reply_sent.png`, `customer_sees_admin_reply.png`,
`booking_payment_confirmed_final.png`, `explore_firebase_backup_final.png`,
`explore_offline_cached_final.png`, `home_final_approved.png`.
Earlier captures (planner, about dialog, drawer, etc.) remain in the same folder.
