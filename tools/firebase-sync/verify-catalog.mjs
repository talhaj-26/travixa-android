// Verifies the expanded Firestore catalogue: counts, relationships, images.
import fs from "node:fs";
import path from "node:path";

const root = path.resolve(import.meta.dirname, "..", "..");
const google = JSON.parse(fs.readFileSync(path.join(root, "app", "google-services.json"), "utf8"));
const projectId = google.project_info.project_id;
const client = google.client.find(c => c.client_info?.android_client_info?.package_name === "com.project.travixa") || google.client[0];
const apiKey = Array.isArray(client.api_key) ? client.api_key[0].current_key : client.api_key.current_key;
const base = `https://firestore.googleapis.com/v1/projects/${projectId}/databases/(default)/documents`;

const sign = await (await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${apiKey}`, {
  method: "POST", headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ returnSecureToken: true }),
})).json();
const headers = { Authorization: `Bearer ${sign.idToken}` };

async function list(collection) {
  const out = [];
  let pageToken = "";
  do {
    const url = `${base}/${collection}?pageSize=1000${pageToken ? `&pageToken=${pageToken}` : ""}`;
    const res = await fetch(url, { headers });
    const json = await res.json();
    if (json.documents) out.push(...json.documents);
    pageToken = json.nextPageToken || "";
  } while (pageToken);
  return out;
}

const val = f => {
  if (!f) return undefined;
  if (f.stringValue !== undefined) return f.stringValue;
  if (f.integerValue !== undefined) return Number(f.integerValue);
  if (f.doubleValue !== undefined) return f.doubleValue;
  if (f.booleanValue !== undefined) return f.booleanValue;
  if (f.arrayValue) return (f.arrayValue.values || []).map(val);
  return undefined;
};
const docId = d => d.name.split("/").pop();
const field = (d, k) => val(d.fields?.[k]);

const destinations = (await list("destinations")).map(d => ({ id: field(d, "id") ?? Number(docId(d)), name: field(d, "name"), imageUrl: field(d, "imageUrl"), firebaseImageUrl: field(d, "firebaseImageUrl"), isActive: field(d, "isActive") }));
const accommodations = (await list("accommodations")).map(d => ({ id: field(d, "id") ?? Number(docId(d)), destinationId: field(d, "destinationId"), name: field(d, "name"), imageUrl: field(d, "imageUrl"), isActive: field(d, "isActive") }));
const rooms = (await list("rooms")).map(d => ({ id: field(d, "id") ?? Number(docId(d)), accommodationId: field(d, "accommodationId"), roomType: field(d, "roomType"), pricePerNight: field(d, "pricePerNight"), capacity: field(d, "capacity"), imageUrl: field(d, "imageUrl"), isActive: field(d, "isActive") }));

const activeDest = destinations.filter(d => d.isActive === true);
const activeAcc = accommodations.filter(a => a.isActive === true);
const activeRooms = rooms.filter(r => r.isActive === true);

const accByDest = new Map();
for (const a of activeAcc) accByDest.set(a.destinationId, (accByDest.get(a.destinationId) || 0) + 1);
const roomByAcc = new Map();
for (const r of activeRooms) roomByAcc.set(r.accommodationId, (roomByAcc.get(r.accommodationId) || 0) + 1);

const destUnder5 = activeDest.filter(d => (accByDest.get(d.id) || 0) < 5).map(d => `${d.name}(${accByDest.get(d.id) || 0})`);
const accUnder5 = activeAcc.filter(a => (roomByAcc.get(a.id) || 0) < 5).map(a => `${a.name}(${roomByAcc.get(a.id) || 0})`);
const badDestImages = activeDest.filter(d => !String(d.imageUrl || "").startsWith("https://")).map(d => d.name);
const badAccImages = activeAcc.filter(a => !String(a.imageUrl || "").startsWith("https://")).map(a => a.name);
const badRoomImages = activeRooms.filter(r => !String(r.imageUrl || "").startsWith("https://")).map(r => r.roomType);
const badRooms = activeRooms.filter(r => !r.roomType || r.pricePerNight == null || r.capacity == null).map(r => r.id);
const orphanAcc = activeAcc.filter(a => !activeDest.some(d => d.id === a.destinationId)).map(a => a.name);
const orphanRooms = activeRooms.filter(r => !activeAcc.some(a => a.id === r.accommodationId)).map(r => r.id);

console.log(JSON.stringify({
  counts: { destinations: destinations.length, activeDestinations: activeDest.length, accommodations: accommodations.length, activeAccommodations: activeAcc.length, rooms: rooms.length, activeRooms: activeRooms.length },
  accommodationsPerDestination: { min: Math.min(...activeDest.map(d => accByDest.get(d.id) || 0)), max: Math.max(...activeDest.map(d => accByDest.get(d.id) || 0)) },
  roomsPerAccommodation: { min: Math.min(...activeAcc.map(a => roomByAcc.get(a.id) || 0)), max: Math.max(...activeAcc.map(a => roomByAcc.get(a.id) || 0)) },
  destinationsUnder5: destUnder5,
  accommodationsUnder5: accUnder5,
  nonHttpsDestImages: badDestImages,
  nonHttpsAccImages: badAccImages,
  nonHttpsRoomImages: badRoomImages.length,
  invalidRooms: badRooms,
  orphanAccommodations: orphanAcc,
  orphanRooms: orphanRooms.length,
}, null, 2));
