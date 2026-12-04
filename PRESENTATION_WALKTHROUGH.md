# TRAVIXA — Presentation Walkthrough (USB device)

Use the installed APK on device `62b306ca1c90`. Backend on `http://<laptop-ip>:8082/api/`
for the online flows; start it from `E:\J\java\Android` with the rebuilt JAR so `/uploads/*`
resolves correctly. Demo-data seeding is now disabled by default (no duplicate catalog rows).
Expected duration: **8–10 minutes**.

Credentials: customer `demo@travixa.com` / `Demo@12345`, admin `admin@travixa.com` /
`Admin@12345`. Firestore rules and the admin claim are deployed. All catalog records now have
backend IDs and are bookable. The UI no longer uses the word "Demo"; payments are shown as
simulated with no real money. Storage bucket creation is still blocked by billing; the Base64
profile-photo fallback is used intentionally.

## Part A — Online catalog (≈2 min)

1. **Launch** → Home. Point out the 25 hero slides and real destination photos.
   Screenshot: `screenshots/home_25_slides.png`.
2. Tap **Explore** tab → **25 DESTINATIONS**, badge **Live Data**.
   Screenshot: `screenshots/explore_live_25.png`.
3. Search **Rangamati** → open it. Show the division/district line and the sourced tourism
   panels: History & heritage, Local culture, Food & cuisine, Attraction chips, Location &
   geography, Best time and Verified sources. Screenshot: `screenshots/destination_tourism_info.png`.
4. Open **Rangamati Heritage Hotel** → show the hotel photo with its "illustrative stock
   photography, not this demo property" note, then the facilities chips and demo note.
   Screenshot: `screenshots/accommodation_hotel_image.png`.
5. **Choose a room** → 5 room cards with real bedroom images, bed, facilities and the
   *indicative demo price* note. Screenshot: `screenshots/room_gallery_cards.png`.

## Part B — Booking + demo payment (≈3 min)

6. Back to Explore → search **Saje** → **Sajek Valley** → **Hilltop Resort** →
   **Choose a room** → select **Hill View Villa** → **Continue to booking**.
7. On the booking form, show the **room image carousel**: it advances automatically every 4 s,
   supports manual swiping and has indicator dots. Point out room type, capacity, bed,
   facilities, price and the disclosure note. Screenshots: `booking_carousel_1.png`,
   `booking_carousel_2.png`, `booking_carousel_manual_swipe.png`.
8. Show dates, guest/room steppers and the server-confirmed estimate note; tap **Request booking**.
9. Demo payment screen: reference, **amount from server**, tap **Pay with demo payment**.
   Show **CONFIRMED** + transaction reference. Emphasise *no real money is charged*.
   Screenshot: `screenshots/booking_payment_confirmed_final.png`.
10. **Bookings** tab → show the confirmed booking, open details, then **Cancel booking** →
    confirm → status **CANCELLED** preserved in history.
   Screenshots: `screenshots/bookings_history.png`, `booking_details.png`.

> Every room is a backend record and can be booked. On the booking form, the toolbar icons
> jump directly to Home, Explore, Bookings or Profile without adding another MainActivity.
> Payment and Invoice intentionally have no bottom bar.

> **Navigation demo:** while on destination details, stay details or room selection, tap the
> bottom **Bookings** tab: it returns to the existing MainActivity task, keeps the Bookings list
> state and clears the nested screens. Switching Explore → Bookings preserves loaded data, and
> Android Back from a non-Home tab returns Home. Screenshots: `nested_bottom_nav_destination.png`,
> `nested_bottom_nav_rooms.png`, `booking_with_quick_nav.png`.

## Part C — Account, chat and settings (≈2 min)

11. **Profile** tab → signed-in user, avatar (base64/cloud fallback), **Settings** →
    Change photo / theme (Dark → Light). Screenshots: `profile_photo_persisted.png`,
    `settings_dark_theme.png`.
12. Open drawer → **Support** → send the first message. Point out the single automated
    **welcome message** from TRAVIXA Support (not a human reply). Send another message and
    force-stop/relaunch: the welcome still appears exactly once.
    Screenshot: `support_welcome_message.png`.
13. **Sign out** → Bookings shows the sign-in gate and the drawer hides Support/Logout.
    Screenshot: `guest_booking_gate.png`. Sign back in with the demo account.
14. **Admin path:** sign out, sign in as `admin@travixa.com` / `Admin@12345`, open drawer →
    **Support inbox** (visible only with Spring ADMIN role + Firebase `admin` claim), open the
    demo conversation and send a reply. Sign back in as the demo customer to show the reply in
    the customer thread. Screenshots: `admin_support_inbox.png`, `admin_reply_sent.png`,
    `customer_sees_admin_reply.png`.

## Part D — Resilience (≈2 min, optional live demo)

15. **Firebase Backup:** stop the backend process, force-stop/relaunch the app, open Explore.
    After the backend timeout (~30 s) it shows **25 DESTINATIONS** with images, tourism sections
    and a **Firebase Backup** badge. Screenshot: `explore_firebase_backup_final.png`.
16. **Offline Cached:** with Wi-Fi/data disabled (`svc wifi disable` + `svc data disable` on the
    device), force-stop/relaunch → Explore shows **Offline Cached** and 25 cached destinations
    with images. Screenshot: `explore_offline_cached_final.png`.
17. Restore Wi-Fi/data and the backend for the final state.

## Talking points / honest caveats

- Catalog expansion is seeded into Firestore; the Spring backend source, API and package
  `com.project.travixa` were preserved unchanged.
- Accommodations/rooms are clearly labelled illustrative demo data; facilities, availability
  and prices are not verified commercial information.
- Profiles and support chat use Firestore; the avatar uses the base64 fallback because the
  Storage bucket is not provisioned.
- Hardened **Firestore rules are deployed and verified**. Storage rules are authored but not
  deployed because the bucket does not exist; Storage requires the Blaze plan, which the owner
  chose not to enable. The Base64 avatar fallback is intentional.
- The admin claim is granted to the canonical admin UID and to this presentation device's UID,
  so both customer and admin demos work here. Do not ship a device UID with an admin claim in a
  real release; grant claims only through the Admin SDK.
- Destination tourism text is curated from the linked Wikipedia articles; where a fact was not
  available, the app says so instead of inventing one.
- Room/accommodation photos are permitted Wikimedia stock images clearly marked as illustrative,
  not claims about the demo properties.
- Maps use the device geo-intent fallback (no Maps API key). FCM/OAuth are not configured.

## If the laptop backend is unavailable

Skip Part B. Parts A (Firebase Backup), C (profile/chat/settings) and D (Offline Cached) still
work. The Firestore catalog holds all 25 destinations, 135 stays and 675 rooms.
