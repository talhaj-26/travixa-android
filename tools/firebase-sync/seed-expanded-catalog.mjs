// TRAVIXA expanded catalogue seeder.
//
// Upserts 25 verified Bangladesh destinations, 125 illustrative demo
// accommodations (5 per destination) and 5 rooms per accommodation into
// Cloud Firestore, using the same public Firestore REST path as
// sync-catalog.ps1.
//
// Design rules:
//  * Idempotent: every write uses updateMask, so re-running never deletes
//    fields and never duplicates documents.
//  * Real destination data + Wikimedia Commons images (verified HTTP 200).
//  * Accommodation/room commercial details are clearly marked as demo
//    (demoListing / demoPrice = true) and prices are indicative only.
//  * Existing backend-synced records are enriched, never removed.
//
// Usage:
//   node tools/firebase-sync/seed-expanded-catalog.mjs [--dry-run]
//   node tools/firebase-sync/seed-expanded-catalog.mjs --token <oauth-token>
//
// Without --token it signs in anonymously with the public Web API key from
// app/google-services.json (demo bootstrap only; requires permissive rules).

import fs from "node:fs";
import path from "node:path";

const args = process.argv.slice(2);
const DRY_RUN = args.includes("--dry-run");
const tokenIndex = args.indexOf("--token");
const SUPPLIED_TOKEN = tokenIndex >= 0 ? args[tokenIndex + 1] : null;
const BACKEND = "http://127.0.0.1:8082/api";

const root = path.resolve(import.meta.dirname, "..", "..");
const google = JSON.parse(fs.readFileSync(path.join(root, "app", "google-services.json"), "utf8"));
const projectId = google.project_info.project_id;
const client = google.client.find(c => c.client_info?.android_client_info?.package_name === "com.project.travixa") || google.client[0];
const apiKey = Array.isArray(client.api_key) ? client.api_key[0].current_key : client.api_key.current_key;
const base = `https://firestore.googleapis.com/v1/projects/${projectId}/databases/(default)/documents`;

// ---------------------------------------------------------------------------
// 25 destinations. Image URLs were resolved from Wikipedia page images and
// each returned HTTP 200 + image/jpeg at build time.
// ---------------------------------------------------------------------------
const DESTINATIONS = [
  { id: 15, name: "Cox's Bazar", city: "Cox's Bazar", district: "Cox's Bazar", division: "Chattogram",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/8/89/A_dusk_at_Cox%27s_Bazar_sea_beach.jpg/1280px-A_dusk_at_Cox%27s_Bazar_sea_beach.jpg",
    credit: "https://en.wikipedia.org/wiki/Cox's_Bazar",
    description: "Home to one of the world's longest natural sandy beaches, Cox's Bazar is Bangladesh's most popular coastal destination, known for sunsets over the Bay of Bengal and nearby Himchari and Inani." },
  { id: 16, name: "Sajek Valley", city: "Sajek", district: "Rangamati", division: "Chattogram",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/e/e9/Sajek_Valley_2_%28cropped%29.jpg/1280px-Sajek_Valley_2_%28cropped%29.jpg",
    credit: "https://en.wikipedia.org/wiki/Sajek_Valley",
    description: "A hill valley in Rangamati District near the Mizoram border, Sajek is known for cloud-covered ridges, indigenous villages and sunrise viewpoints." },
  { id: 17, name: "Sundarbans", city: "Khulna", district: "Khulna", division: "Khulna",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/6/6b/Save_the_sundarbans_20.jpg/1280px-Save_the_sundarbans_20.jpg",
    credit: "https://en.wikipedia.org/wiki/Sundarbans",
    description: "The world's largest mangrove forest and a UNESCO World Heritage Site, shared with India, home to the Royal Bengal tiger and extensive tidal waterways." },
  { id: 18, name: "Saint Martin's Island", city: "Saint Martin", district: "Cox's Bazar", division: "Chattogram",
    image: "https://upload.wikimedia.org/wikipedia/commons/d/db/Saint_Martins_Island_with_boats_in_foreground.jpg",
    credit: "https://en.wikipedia.org/wiki/Saint_Martin's_Island",
    description: "Bangladesh's only coral island, in the Bay of Bengal south of Cox's Bazar, known for clear water, coconut groves and fresh seafood." },
  { id: 19, name: "Bandarban", city: "Bandarban", district: "Bandarban", division: "Chattogram",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/1/1c/Buddha_Dhatu_Jadi_06.jpg/1280px-Buddha_Dhatu_Jadi_06.jpg",
    credit: "https://en.wikipedia.org/wiki/Bandarban_District",
    description: "A hill district in the Chittagong Hill Tracts known for Buddha Dhatu Jadi, Nilgiri and Chimbuk hills, waterfalls and indigenous culture." },
  { id: 20, name: "Kuakata", city: "Kuakata", district: "Patuakhali", division: "Barishal",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/1/13/Sunset%21_Their_best_moment_together.jpg/1280px-Sunset%21_Their_best_moment_together.jpg",
    credit: "https://en.wikipedia.org/wiki/Kuakata",
    description: "A coastal town in Patuakhali known for a long beach where both sunrise and sunset can be seen over the Bay of Bengal." },
  { id: 21, name: "Sreemangal", city: "Sreemangal", district: "Moulvibazar", division: "Sylhet",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/1/1e/Sreemangal_tea_garden_2017-08-20.jpg/1280px-Sreemangal_tea_garden_2017-08-20.jpg",
    credit: "https://en.wikipedia.org/wiki/Sreemangal_Upazila",
    description: "A tea-growing region in Moulvibazar District, known for rolling tea estates, Lawachara National Park and the Baikka Beel wetland." },
  { id: 22, name: "Jaflong", city: "Jaflong", district: "Sylhet", division: "Sylhet",
    image: "https://upload.wikimedia.org/wikipedia/commons/6/66/Boat_in_river%2C_Bangladesh.jpg",
    credit: "https://en.wikipedia.org/wiki/Jaflong",
    description: "A riverside tourist spot in Sylhet's Gowainghat upazila, known for stone collection, the Piyain River and views of the Meghalaya hills." },
  { id: 23, name: "Ratargul Swamp Forest", city: "Ratargul", district: "Sylhet", division: "Sylhet",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/f/f6/%E0%A6%AA%E0%A6%BE%E0%A6%A8%E0%A6%BF%E0%A6%A4%E0%A7%87_%E0%A6%A8%E0%A6%BF%E0%A6%AE%E0%A6%9C%E0%A7%8D%E0%A6%9C%E0%A6%BF%E0%A6%A4_%E0%A6%B0%E0%A6%BE%E0%A6%A4%E0%A6%BE%E0%A6%B0%E0%A6%97%E0%A7%81%E0%A6%B2_%E0%A6%9C%E0%A6%B2%E0%A6%BE%E0%A6%AC%E0%A6%A8%E0%A7%87%E0%A6%B0_%E0%A6%97%E0%A6%BE%E0%A6%9B.jpg/1280px-%E0%A6%AA%E0%A6%BE%E0%A6%A8%E0%A6%BF%E0%A6%A4%E0%A7%87_%E0%A6%A8%E0%A6%BF%E0%A6%AE%E0%A6%9C%E0%A7%8D%E0%A6%9C%E0%A6%BF%E0%A6%A4_%E0%A6%B0%E0%A6%BE%E0%A6%A4%E0%A6%BE%E0%A6%B0%E0%A6%97%E0%A7%81%E0%A6%B2_%E0%A6%9C%E0%A6%B2%E0%A6%BE%E0%A6%AC%E0%A6%A8%E0%A7%87%E0%A6%B0_%E0%A6%97%E0%A6%BE%E0%A6%9B.jpg",
    credit: "https://en.wikipedia.org/wiki/Ratargul_Swamp_Forest",
    description: "A freshwater swamp forest in Sylhet District, often called the Amazon of Bangladesh, explored by boat through submerged trees." },
  { id: 24, name: "Tanguar Haor", city: "Tanguar", district: "Sunamganj", division: "Sylhet",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/6/62/Tanguar_Haor_1.jpg/1280px-Tanguar_Haor_1.jpg",
    credit: "https://en.wikipedia.org/wiki/Tanguar_Haor",
    description: "A large wetland ecosystem in Sunamganj District, a Ramsar site known for migratory birds, boat journeys and island villages." },
  { id: 25, name: "Paharpur Buddhist Vihara", city: "Paharpur", district: "Naogaon", division: "Rajshahi",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/4/42/Paharpur_Buddhist_Bihar.jpg/1280px-Paharpur_Buddhist_Bihar.jpg",
    credit: "https://en.wikipedia.org/wiki/Somapura_Mahavihara",
    description: "A UNESCO World Heritage Buddhist monastery site in Naogaon District, one of the largest viharas in South Asia." },
  { id: 101, name: "Rangamati", city: "Rangamati", district: "Rangamati", division: "Chattogram",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/1/1f/Sajek_Valley_01.jpg/1280px-Sajek_Valley_01.jpg",
    credit: "https://en.wikipedia.org/wiki/Rangamati_Hill_District",
    description: "A hill district centred on Kaptai Lake, known for hanging bridges, indigenous communities and boat trips." },
  { id: 102, name: "Khagrachari", city: "Khagrachari", district: "Khagrachari", division: "Chattogram",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/f/f4/Midway_to_Konglak_Hill%2C_Khagrachari%2C_Bangladesh.jpg/1280px-Midway_to_Konglak_Hill%2C_Khagrachari%2C_Bangladesh.jpg",
    credit: "https://en.wikipedia.org/wiki/Khagrachhari_District",
    description: "A hill district in the Chittagong Hill Tracts known for Alutila Cave, Richhang Waterfall and panoramic hill views." },
  { id: 103, name: "Sonargaon", city: "Sonargaon", district: "Narayanganj", division: "Dhaka",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/d/d7/%E0%A6%97%E0%A7%8B%E0%A6%AF%E0%A6%BC%E0%A6%BE%E0%A6%B2%E0%A6%A6%E0%A6%BF_%E0%A6%AE%E0%A6%B8%E0%A6%9C%E0%A6%BF%E0%A6%A6_3.jpg/1280px-%E0%A6%97%E0%A7%8B%E0%A6%AF%E0%A6%BC%E0%A6%BE%E0%A6%B2%E0%A6%A6%E0%A6%BF_%E0%A6%AE%E0%A6%B8%E0%A6%9C%E0%A6%BF%E0%A6%A6_3.jpg",
    credit: "https://en.wikipedia.org/wiki/Sonargaon",
    description: "An ancient capital near Dhaka, home to Panam City's colonial merchant houses and the Lokayata Folk Art Museum." },
  { id: 104, name: "Bagerhat", city: "Bagerhat", district: "Bagerhat", division: "Khulna",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/4/4f/Sixty_Dome_Mosque%2CBagerhat.jpg/1280px-Sixty_Dome_Mosque%2CBagerhat.jpg",
    credit: "https://en.wikipedia.org/wiki/Mosque_City_of_Bagerhat",
    description: "A historic town in Khulna District, home to the UNESCO-listed Mosque City including the Sixty Dome Mosque." },
  { id: 105, name: "Mahasthangarh", city: "Mahasthangarh", district: "Bogura", division: "Rajshahi",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/0/06/BD_Mahasthangarh1_without_people.jpg/1280px-BD_Mahasthangarh1_without_people.jpg",
    credit: "https://en.wikipedia.org/wiki/Mahasthangarh",
    description: "One of South Asia's earliest urban archaeological sites, in Bogura District, with ancient fortifications and Buddhist remains." },
  { id: 106, name: "Puthia", city: "Puthia", district: "Rajshahi", division: "Rajshahi",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/1/19/Shiva_temple_at_Puthia%2C_Rajshahi.JPG/1280px-Shiva_temple_at_Puthia%2C_Rajshahi.JPG",
    credit: "https://en.wikipedia.org/wiki/Puthia_Temple_Complex",
    description: "A temple town in Rajshahi District known for its historic Hindu temples and the Puthia Rajbari palace." },
  { id: 107, name: "Lalbagh Fort", city: "Dhaka", district: "Dhaka", division: "Dhaka",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/4/43/%E0%A6%B2%E0%A6%BE%E0%A6%B2_%E0%A6%95%E0%A7%87%E0%A6%B2%E0%A7%8D%E0%A6%B2%E0%A6%BE%E0%A6%B0_%E0%A6%AE%E0%A6%BE%E0%A6%AF%E0%A6%BC%E0%A6%BE.jpg/1280px-%E0%A6%B2%E0%A6%BE%E0%A6%B2_%E0%A6%95%E0%A7%87%E0%A6%B2%E0%A7%8D%E0%A6%B2%E0%A6%BE%E0%A6%B0_%E0%A6%AE%E0%A6%BE%E0%A6%AF%E0%A6%BC%E0%A6%BE.jpg",
    credit: "https://en.wikipedia.org/wiki/Lalbagh_Fort",
    description: "An unfinished 17th-century Mughal fort complex in Old Dhaka, with the tomb of Pari Bibi and a mosque." },
  { id: 108, name: "Ahsan Manzil", city: "Dhaka", district: "Dhaka", division: "Dhaka",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/1/16/Ahsan_Manzil-Front_View.jpg/1280px-Ahsan_Manzil-Front_View.jpg",
    credit: "https://en.wikipedia.org/wiki/Ahsan_Manzil",
    description: "The former Nawab's palace on the Buriganga River in Dhaka, now a museum of Mughal-style architecture." },
  { id: 109, name: "Himchari National Park", city: "Himchari", district: "Cox's Bazar", division: "Chattogram",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/0/03/Himchari_National_Park%2C_Cox%27s_Bazar%2C_Bangladesh_25.jpg/1280px-Himchari_National_Park%2C_Cox%27s_Bazar%2C_Bangladesh_25.jpg",
    credit: "https://en.wikipedia.org/wiki/Himchari_National_Park",
    description: "A national park south of Cox's Bazar known for its waterfall, hill trails and coastal forest." },
  { id: 110, name: "Inani Beach", city: "Inani", district: "Cox's Bazar", division: "Chattogram",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/1/13/Sunset_at_the_Inani_sea_beach_Cox%27s_bazar.jpg/1280px-Sunset_at_the_Inani_sea_beach_Cox%27s_bazar.jpg",
    credit: "https://en.wikipedia.org/wiki/Inani_Beach",
    description: "A rocky beach south of Cox's Bazar known for clear water, coral stones and quieter sands." },
  { id: 111, name: "Lawachara National Park", city: "Lawachara", district: "Moulvibazar", division: "Sylhet",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/4/4f/Life_around_jungle.jpg/1280px-Life_around_jungle.jpg",
    credit: "https://en.wikipedia.org/wiki/Lawachara_National_Park",
    description: "A rainforest national park in Moulvibazar District, known for biodiversity and the nearby tea estates." },
  { id: 112, name: "Kantajew Temple", city: "Kantajew", district: "Dinajpur", division: "Rangpur",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/0/06/Kantaji_Temple_Dinajpur_Bangladesh_%2812%29.JPG/1280px-Kantaji_Temple_Dinajpur_Bangladesh_%2812%29.JPG",
    credit: "https://en.wikipedia.org/wiki/Kantajew_Temple",
    description: "A late-medieval Hindu temple in Dinajpur District, famous for its terracotta ornamentation." },
  { id: 113, name: "Choto Sona Mosque", city: "Choto Sona", district: "Chapainawabganj", division: "Rajshahi",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/d/d0/Choto_Shona_Mosque_Rajshahi.jpg/1280px-Choto_Shona_Mosque_Rajshahi.jpg",
    credit: "https://en.wikipedia.org/wiki/Choto_Sona_Mosque",
    description: "A 15th-century mosque in Chapainawabganj District known for its carved stone decoration." },
  { id: 114, name: "Nijhum Dwip", city: "Nijhum Dwip", district: "Noakhali", division: "Chattogram",
    image: "https://thumb.wikimedia.org/wikipedia/commons/thumb/2/21/Nijhum_Dwip.jpg/1280px-Nijhum_Dwip.jpg",
    credit: "https://en.wikipedia.org/wiki/Nijhum_Dwip",
    description: "A small island in the Meghna estuary, Noakhali District, known for mangroves, deer and migratory birds." },
];

const ACC_ARCHETYPES = [
  { type: "HOTEL", suffix: "Heritage Hotel",
    facilities: ["Wi-Fi", "Air Conditioning", "Restaurant", "Room Service", "Parking", "24-hour Front Desk"] },
  { type: "RESORT", suffix: "Resort & Spa",
    facilities: ["Wi-Fi", "Air Conditioning", "Swimming Pool", "Restaurant", "Garden", "Parking"] },
  { type: "GUEST_HOUSE", suffix: "Guest House",
    facilities: ["Wi-Fi", "Hot Water", "Breakfast", "Parking"] },
  { type: "ECO_RESORT", suffix: "Eco Lodge",
    facilities: ["Wi-Fi", "Hot Water", "Restaurant", "Nature Trails", "Parking"] },
  { type: "BOUTIQUE_HOTEL", suffix: "Boutique Stay",
    facilities: ["Wi-Fi", "Air Conditioning", "Breakfast", "Room Service", "Parking"] },
];

const ROOM_ARCHETYPES = [
  { type: "Standard Room", capacity: 2, bed: "1 Double Bed", base: 2500,
    facilities: ["Wi-Fi", "Attached Bathroom", "Hot Water", "TV"] },
  { type: "Deluxe Room", capacity: 2, bed: "1 Queen Bed", base: 3800,
    facilities: ["Wi-Fi", "Air Conditioning", "Attached Bathroom", "Hot Water", "TV"] },
  { type: "Twin Room", capacity: 2, bed: "2 Single Beds", base: 3000,
    facilities: ["Wi-Fi", "Attached Bathroom", "Hot Water", "TV"] },
  { type: "Family Room", capacity: 4, bed: "1 Double + 2 Single Beds", base: 5200,
    facilities: ["Wi-Fi", "Air Conditioning", "Attached Bathroom", "Hot Water", "TV", "Balcony"] },
  { type: "Executive Suite", capacity: 3, bed: "1 King Bed + Sofa Bed", base: 7500,
    facilities: ["Wi-Fi", "Air Conditioning", "Attached Bathroom", "Hot Water", "TV", "Balcony", "Room Service"] },
];

// ---------------------------------------------------------------------------
// Firestore REST helpers
// ---------------------------------------------------------------------------
function toValue(v) {
  if (v === null || v === undefined) return { nullValue: null };
  if (Array.isArray(v)) return { arrayValue: { values: v.map(toValue) } };
  if (typeof v === "boolean") return { booleanValue: v };
  if (typeof v === "number") {
    return Number.isInteger(v) ? { integerValue: String(v) } : { doubleValue: v };
  }
  return { stringValue: String(v) };
}

async function patchDoc(headers, collection, id, fields) {
  const mask = Object.keys(fields)
    .map(f => `updateMask.fieldPaths=${encodeURIComponent(f)}`)
    .join("&");
  const url = `${base}/${collection}/${id}?${mask}`;
  if (DRY_RUN) return;
  const res = await fetch(url, {
    method: "PATCH",
    headers: { ...headers, "Content-Type": "application/json" },
    body: JSON.stringify({ fields: Object.fromEntries(Object.entries(fields).map(([k, v]) => [k, toValue(v)])) }),
  });
  if (!res.ok) throw new Error(`${collection}/${id}: ${res.status} ${await res.text()}`);
}

async function pool(items, limit, worker) {
  let index = 0;
  const runners = Array.from({ length: Math.min(limit, items.length) }, async () => {
    while (index < items.length) {
      const item = items[index++];
      await worker(item);
    }
  });
  await Promise.all(runners);
}

// ---------------------------------------------------------------------------
// Main
// ---------------------------------------------------------------------------
async function main() {
  let token = SUPPLIED_TOKEN;
  if (!token) {
    const signIn = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${apiKey}`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ returnSecureToken: true }),
    });
    const json = await signIn.json();
    if (!json.idToken) throw new Error("Anonymous sign-in failed: " + JSON.stringify(json));
    token = json.idToken;
    console.log(`Authenticated anonymously as ${json.localId} (demo bootstrap)`);
  }
  const headers = { Authorization: `Bearer ${token}` };

  const now = new Date().toISOString();
  const syncSource = "catalog-expansion";

  // Destinations
  await pool(DESTINATIONS, 6, async d => {
    await patchDoc(headers, "destinations", String(d.id), {
      id: d.id,
      name: d.name,
      city: d.city,
      country: "Bangladesh",
      division: d.division,
      district: d.district,
      description: d.description,
      imageUrl: d.image,
      firebaseImageUrl: d.image,
      imageSource: "Wikimedia Commons",
      imageCreditUrl: d.credit,
      isActive: true,
      syncSource,
      syncedAt: now,
      createdAt: now,
      updatedAt: now,
    });
  });
  console.log(`Destinations upserted: ${DESTINATIONS.length}`);

  const destById = new Map(DESTINATIONS.map(d => [d.id, d]));

  // New accommodations + rooms
  const accWrites = [];
  const roomWrites = [];
  let accSeq = 0;
  DESTINATIONS.forEach((dest, destIndex) => {
    ACC_ARCHETYPES.forEach((arch, n) => {
      const accId = 1000 + destIndex * 10 + (n + 1);
      const accName = `${dest.name} ${arch.suffix}`;
      accWrites.push({
        id: accId,
        destinationId: dest.id,
        destinationName: dest.name,
        destinationCity: dest.city,
        name: accName,
        type: arch.type,
        address: `${dest.city}, ${dest.district} District, ${dest.division} Division, Bangladesh`,
        description: `Illustrative demo listing in the ${dest.name} area. Sample property used to demonstrate the TRAVIXA booking flow; facilities, availability and pricing are not verified commercial information.`,
        imageUrl: dest.image,
        firebaseImageUrl: dest.image,
        facilities: arch.facilities,
        demoListing: true,
        isActive: true,
      });
      ROOM_ARCHETYPES.forEach((room, r) => {
        const roomId = 5000 + accSeq * 10 + (r + 1);
        const price = room.base + (destIndex % 5) * 200;
        roomWrites.push({
          id: roomId,
          accommodationId: accId,
          accommodationName: accName,
          roomType: room.type,
          description: `Illustrative ${room.type.toLowerCase()} in ${accName}. Demo room data for the TRAVIXA walkthrough.`,
          pricePerNight: price,
          currency: "BDT",
          capacity: room.capacity,
          bedConfiguration: room.bed,
          facilities: room.facilities,
          totalRooms: 3 + ((destIndex + r) % 6),
          imageUrl: dest.image,
          firebaseImageUrl: dest.image,
          demoPrice: true,
          isActive: true,
        });
      });
      accSeq += 1;
    });
  });

  await pool(accWrites, 8, async a => {
    await patchDoc(headers, "accommodations", String(a.id), {
      ...a, syncSource, syncedAt: now, createdAt: now, updatedAt: now,
    });
  });
  console.log(`Accommodations upserted: ${accWrites.length}`);

  await pool(roomWrites, 10, async r => {
    await patchDoc(headers, "rooms", String(r.id), {
      ...r, syncSource, syncedAt: now, createdAt: now, updatedAt: now,
    });
  });
  console.log(`Rooms upserted: ${roomWrites.length}`);

  // -------------------------------------------------------------------------
  // Enrich the 10 existing backend accommodations and their 13 rooms, then
  // top each existing accommodation up to 5 rooms.
  // -------------------------------------------------------------------------
  let existingAcc = [];
  try {
    const res = await fetch(`${BACKEND}/accommodations`);
    existingAcc = res.ok ? await res.json() : [];
  } catch {
    console.log("Backend not reachable; skipping existing-accommodation enrichment.");
  }

  let existingRoomCount = 0;
  let topUpCount = 0;
  let topUpId = 9001;
  for (const acc of existingAcc) {
    const dest = destById.get(acc.destinationId) || DESTINATIONS[0];
    const type = String(acc.type || "HOTEL");
    const arch = ACC_ARCHETYPES.find(a => a.type === type) || ACC_ARCHETYPES[0];
    await patchDoc(headers, "accommodations", String(acc.id), {
      imageUrl: dest.image,
      firebaseImageUrl: dest.image,
      facilities: arch.facilities,
      demoListing: true,
      isActive: true,
      syncSource,
      syncedAt: now,
    });

    let rooms = [];
    try {
      const res = await fetch(`${BACKEND}/accommodations/${acc.id}/rooms`);
      rooms = res.ok ? await res.json() : [];
    } catch { rooms = []; }

    for (const room of rooms) {
      const archetype = ROOM_ARCHETYPES.find(r => r.type.toLowerCase() === String(room.roomType).toLowerCase())
        || ROOM_ARCHETYPES[0];
      await patchDoc(headers, "rooms", String(room.id), {
        imageUrl: dest.image,
        firebaseImageUrl: dest.image,
        currency: "BDT",
        bedConfiguration: archetype.bed,
        facilities: archetype.facilities,
        demoPrice: true,
        isActive: true,
        syncSource,
        syncedAt: now,
      });
      existingRoomCount += 1;
    }

    // Top up to five room types per existing accommodation.
    const used = new Set(rooms.map(r => String(r.roomType).toLowerCase()));
    const missing = ROOM_ARCHETYPES.filter(r => !used.has(r.type.toLowerCase())).slice(0, Math.max(0, 5 - rooms.length));
    for (const room of missing) {
      const price = room.base + 200;
      await patchDoc(headers, "rooms", String(topUpId), {
        id: topUpId,
        accommodationId: acc.id,
        accommodationName: acc.name,
        roomType: room.type,
        description: `Illustrative ${room.type.toLowerCase()} in ${acc.name}. Demo room data for the TRAVIXA walkthrough.`,
        pricePerNight: price,
        currency: "BDT",
        capacity: room.capacity,
        bedConfiguration: room.bed,
        facilities: room.facilities,
        totalRooms: 4,
        imageUrl: dest.image,
        firebaseImageUrl: dest.image,
        demoPrice: true,
        isActive: true,
        syncSource,
        syncedAt: now,
        createdAt: now,
        updatedAt: now,
      });
      topUpId += 1;
      topUpCount += 1;
    }
  }
  console.log(`Existing accommodations enriched: ${existingAcc.length}`);
  console.log(`Existing rooms enriched: ${existingRoomCount}`);
  console.log(`Top-up rooms added: ${topUpCount}`);

  console.log(DRY_RUN ? "Dry run complete (no writes)." : "Expanded catalogue seeded successfully.");
}

main().catch(err => { console.error(err); process.exit(1); });
