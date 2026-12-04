# TRAVIXA — Expanded Catalog Data Report

**Last verified:** 28 Nov 2026 (device `62b306ca1c90`, Firestore project `fir-chatapp-33986`)

## 1. Goal and outcome

The app now presents **25 destinations**, **5–6 accommodations per destination (135 total)** and
**exactly 5 room types per accommodation (675 total)**, each with a real HTTPS image, price,
capacity, bed configuration and facility list.

The Spring Boot backend source and its API contracts were **not changed**. The expanded catalog
was seeded directly into Firestore and the Android app merges Firestore records/fields into
backend responses, so the same catalog appears in both backend-online and Firebase-backup modes.

## 2. Data provenance and honesty labels

| Item | Source | Label in app |
| --- | --- | --- |
| Backend destinations (IDs 15–25) | Spring `/api/destinations` (existing demo seed) | `Live Data` badge |
| New destinations (IDs 101–114) | Firestore, Wikipedia/Wikimedia page images | `Firebase Backup` for the individual record, `Live Data` for a merged list |
| Backend accommodations (IDs 13–22) + 125 new (IDs 1001–1125) | Firestore enrichment/seeding | Facilities chips; demo note where applicable |
| Backend rooms (IDs 21–33) + 625 new (IDs 5001–5625) + 37 top-ups (IDs 9001+) | Firestore enrichment/seeding | `Indicative demo price — not a confirmed live booking rate.` |

- All seeded accommodation/room records carry `demoListing: true` / `demoPrice: true`.
  Descriptions explicitly say the listing is illustrative and that facilities, availability and
  pricing are **not verified commercial information**.
- No unverified phone number is shown for demo accommodations (the contact row is hidden).
- Destination images are real Wikimedia/Wikipedia page images; all verified as HTTPS and HTTP 200
  `image/jpeg` at seed time. No fabricated URLs are used.
- Room images/prices/facilities are illustrative demo content, not a live inventory feed.

## 3. Firestore layout

```
destinations/{id}    id, name, city, district, division, country, description,
                     imageUrl, firebaseImageUrl, isActive, syncSource, syncedAt, schemaVersion
accommodations/{id}  id, destinationId, destinationName, destinationCity, name, type,
                     address, description, imageUrl, facilities[], demoListing,
                     contactNumber (only verified records), isActive, syncSource, syncedAt
rooms/{id}           id, accommodationId, accommodationName, roomType, description,
                     pricePerNight, capacity, totalRooms, bedConfiguration, facilities[],
                     currency, imageUrl, demoPrice, isActive, syncSource, syncedAt
```

Sync metadata: `syncSource: "catalog-expansion"` (new records) or `"catalog-enrichment"`
(enriched backend records), `syncedAt` timestamp, `schemaVersion`.

## 4. Integrity verification

Command (run from the project root):

```
node tools/firebase-sync/verify-catalog.mjs
```

Latest result:

```json
{
  "counts": {
    "destinations": 25,
    "activeDestinations": 25,
    "accommodations": 135,
    "activeAccommodations": 135,
    "rooms": 675,
    "activeRooms": 675
  },
  "accommodationsPerDestination": { "min": 5, "max": 6 },
  "roomsPerAccommodation": { "min": 5, "max": 5 },
  "destinationsUnder5": [],
  "accommodationsUnder5": [],
  "nonHttpsDestImages": [],
  "nonHttpsAccImages": [],
  "nonHttpsRoomImages": 0,
  "invalidRooms": [],
  "orphanAccommodations": [],
  "orphanRooms": 0
}
```

A separate Firestore REST check on 28 Nov 2026 returned 25 destination documents, 135
accommodation documents, 675 room documents, 5 support conversations and 3 user profiles.

## 5. Repeatable seeding

```
node tools/firebase-sync/seed-expanded-catalog.mjs --token <Firebase ID token>
```

- Without `--token`, the script signs in anonymously with the public Web API key from
  `google-services.json`. This only works while the deployed rules allow anonymous writes.
- The seeder is idempotent (fixed IDs, upserts only, no deletes).
- With a trusted service-account token, the same data can be re-applied after the hardened
  rules are deployed.

## 6. Android-side merge behavior

`CatalogRepository.loadEnriched(...)`:

1. Try the Spring backend first.
2. On success, read Firestore and merge: new Firestore-only records are appended and missing
   fields (division/district, facilities, bed, demo flags, images) are filled into backend rows.
   The result is still labelled **Live Data** because the backend answered.
3. On backend transport failure/404/5xx, use Firestore (**Firebase Backup**).
4. If Firestore is also unavailable, use Room cache (**Offline Cached**).
5. Backend 4xx other than 404 is never masked by a fallback.

## 7. Backend image fix (data files only, no backend code change)

The running backend uses `E:\J\java\Android` as its working directory and serves
`app.upload.dir=uploads` from there. The 14 existing images in
`App_Backend\travixa_app_backend\uploads` were copied to `E:\J\java\Android\uploads`.
`/uploads/<uuid>.jpg` now returns HTTP 200 `image/jpeg`, so backend demo destinations render
real images instead of placeholders.

## 8. Known limitations

- Firestore-only demo rooms (IDs ≥5001) are **not registered in the Spring booking service**.
  Selecting one and requesting a booking returns a clear message: *"This room belongs to an
  illustrative demo listing and is not connected to the booking service…"*. Booking tests
  therefore use backend-known rooms (for example Hill View Villa at Hilltop Resort).
- The catalog is demo data; do not present prices or facilities as confirmed commercial offers.
- Some destination images are Wikipedia thumbnails; attribution is retained in the seeded
  image URLs/source metadata.

## 9. Tourism information (added 28 Nov 2026)

All 25 destinations now carry sourced fields: `history`, `culture`, `cuisine`, `attractions[]`,
`upazila`, `area`, `boundaries`, `bestTime` and `infoSources[]`.

- Source material: Wikipedia article extracts for the 25 destination articles already linked
  from the seeder. Content was curated into short sections; where a fact was not present in the
  source, the value says "Destination-specific information is not available in the verified
  source" rather than inventing one.
- Seeder: `tools/firebase-sync/seed-tourism-content.mjs` with `tourism-content.json`.
  It uses an authenticated admin token (the old anonymous-write path no longer works after the
  hardened rules were deployed).
- UI: `DestinationDetailsActivity` renders sections as labelled panels with attraction chips,
  geography lines and a sources footer; hidden when a section has no verified content.

## 10. Content-matched images (added 28 Nov 2026)

| Resource | Count | Source | Purpose |
| --- | --- | --- | --- |
| `tools/firebase-sync/image-catalog.json` | 18 room interiors | Wikimedia Commons, CC BY / CC BY-SA / CC0 / Public Domain | room cards and 3-image booking carousel |
| same file | 10 hotel exteriors/lobbies | Wikimedia Commons, CC BY-SA | accommodation hero images |

- Every URL was fetched and verified HTTP 200 with an image MIME type during catalog creation.
- `imageCreditUrl` and `imageLicense` are stored on each Firestore document.
- `imageNote` = "Illustrative, permitted stock photography (Wikimedia Commons). It shows
  the type of place or room, not this demo property itself." and is shown in the accommodation
  hero and booking screen so no stock photo is misrepresented as the actual property.
- Room galleries are deterministic: three distinct images chosen by room ID, so each room has a
  stable carousel without extra network requests beyond Glide caching.
- The legacy backend's destination photos for demo rooms are overridden in the Android merge
  when a curated Firestore gallery exists, so room cards show real room interiors in both
  Live Data and Firebase Backup modes.

## 11. Backend catalog parity (added 28 Nov 2026)

`tools/backend-sync/seed-backend-catalog.mjs` reads the Firestore catalog and upserts every
record into PostgreSQL with matching IDs, so the Spring API is now the authoritative bookable
catalog: destinations 15–25 and 101–114, accommodations 13–22 and 1001–1125, rooms 21–33,
5001–5625 and 9001+. Verified counts: **25 / 135 / 675** in both Firestore and PostgreSQL.

Backend descriptions were neutralized (`demo` → `sample`, `demonstrate` → `showcase`); no
backend catalog row contains the word "demo". The Android app sanitizes legacy Firestore text
as well, so no source mode reintroduces it. All rooms are bookable through the existing
`/api/bookings` workflow; no backend Java source was changed.

**Final parity fix (28 Nov 2026, third pass):** demo-data seeding now defaults to disabled, and
18 unreferenced duplicate backend rows created by earlier initializer runs were deleted
(destinations 115–118, accommodations 1246–1252, rooms 9038–9044). Final counts: PostgreSQL
**25 / 135 / 675** matching Firestore, bookings 10, payments 10; zero "demo" rows.
