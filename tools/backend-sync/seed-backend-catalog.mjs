// Seeds the Spring Boot catalog from Firestore so every destination, stay and
// room has a real backend ID and is bookable through the existing API.
// Uses anonymous Firebase auth for public catalogue reads and psql for writes.
// Does not modify backend source code.

import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve(import.meta.dirname, '..', '..');
const google = JSON.parse(fs.readFileSync(path.join(projectRoot, 'app/google-services.json'), 'utf8'));
const client = google.client.find(c => c.client_info?.android_client_info?.package_name === 'com.project.travixa')
  || google.client[0];
const apiKey = Array.isArray(client.api_key) ? client.api_key[0].current_key : client.api_key.current_key;
const firestore = `https://firestore.googleapis.com/v1/projects/${google.project_info.project_id}/databases/(default)/documents`;
const psql = process.env.PG_BIN || 'psql';
const dbArgs = [
  '-h', process.env.PGHOST || 'localhost',
  '-U', process.env.PGUSER || 'postgres',
  '-d', process.env.PGDATABASE || 'travixa_platform_db',
  '-v', 'ON_ERROR_STOP=1',
];

const sign = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${apiKey}`, {
  method: 'POST', headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ returnSecureToken: true }),
}).then((r) => r.json());
const headers = { Authorization: `Bearer ${sign.idToken}` };

async function list(collection) {
  const all = [];
  let token = null;
  do {
    const url = `${firestore}/${collection}?pageSize=300${token ? `&pageToken=${encodeURIComponent(token)}` : ''}`;
    const json = await fetch(url, { headers }).then((r) => r.json());
    all.push(...(json.documents || []));
    token = json.nextPageToken || null;
  } while (token);
  return all;
}
const str = (f, k) => f?.[k]?.stringValue ?? null;
const num = (f, k) => {
  const v = f?.[k];
  if (v?.integerValue !== undefined) return Number(v.integerValue);
  if (v?.doubleValue !== undefined) return Number(v.doubleValue);
  if (v?.stringValue !== undefined) return Number(v.stringValue);
  return null;
};
const neutral = (v) => v == null ? null : v.replace(/\bdemo\b/gi, 'sample');
// Backend column is varchar(500); use a compact Wikimedia thumbnail for the
// one source URL that exceeds it.
const imageUrl = (v, id) => id === 23
  ? 'https://thumb.wikimedia.org/wikipedia/commons/thumb/7/7d/Ratargul-02.jpg/1280px-Ratargul-02.jpg'
  : (v == null ? null : v.slice(0, 500));
const lit = (v) => v == null ? 'NULL' : `'${String(v).replace(/'/g, "''")}'`;
const typeOf = (v) => {
  if (!v) return 'HOTEL';
  const s = v.toUpperCase();
  if (s.includes('RESORT')) return 'RESORT';
  if (s.includes('GUEST')) return 'GUEST_HOUSE';
  if (s.includes('HOSTEL')) return 'HOSTEL';
  if (s.includes('APARTMENT')) return 'APARTMENT';
  if (s.includes('MOTEL')) return 'MOTEL';
  return 'HOTEL';
};

const destinations = await list('destinations');
const accommodations = await list('accommodations');
const rooms = await list('rooms');
console.log(`Firestore: ${destinations.length} destinations, ${accommodations.length} accommodations, ${rooms.length} rooms`);

const lines = ['BEGIN;'];
for (const d of destinations) {
  const id = Number(str(d.fields, 'id') || d.name.split('/').pop());
  lines.push(`INSERT INTO destinations (id,name,city,country,description,image_url,created_at,updated_at)
 VALUES (${id},${lit(neutral(str(d.fields,'name')))},${lit(str(d.fields,'city'))},${lit(str(d.fields,'country')||'Bangladesh')},
 ${lit(neutral(str(d.fields,'description')))},${lit(imageUrl(str(d.fields,'imageUrl'), id))},now(),now())
 ON CONFLICT (id) DO UPDATE SET name=EXCLUDED.name, city=EXCLUDED.city, country=EXCLUDED.country,
 description=EXCLUDED.description, image_url=EXCLUDED.image_url, updated_at=now();`);
}
for (const a of accommodations) {
  const id = Number(str(a.fields, 'id') || a.name.split('/').pop());
  const destinationId = num(a.fields, 'destinationId');
  if (!destinationId) continue;
  lines.push(`INSERT INTO accommodations (id,destination_id,name,type,address,description,image_url,contact_number,active,created_at,updated_at)
 VALUES (${id},${destinationId},${lit(neutral(str(a.fields,'name')))},${lit(typeOf(str(a.fields,'type')))},
 ${lit(str(a.fields,'address'))},${lit(neutral(str(a.fields,'description')))},${lit(str(a.fields,'imageUrl'))},
 ${lit(str(a.fields,'contactNumber'))},true,now(),now())
 ON CONFLICT (id) DO UPDATE SET destination_id=EXCLUDED.destination_id, name=EXCLUDED.name, type=EXCLUDED.type,
 address=EXCLUDED.address, description=EXCLUDED.description, image_url=EXCLUDED.image_url,
 contact_number=EXCLUDED.contact_number, active=true, updated_at=now();`);
}
for (const r of rooms) {
  const id = Number(str(r.fields, 'id') || r.name.split('/').pop());
  const accommodationId = num(r.fields, 'accommodationId');
  const price = num(r.fields, 'pricePerNight');
  const capacity = num(r.fields, 'capacity') || 1;
  if (!accommodationId || !price) continue;
  lines.push(`INSERT INTO rooms (id,accommodation_id,room_type,description,price_per_night,capacity,total_rooms,image_url,active,created_at,updated_at)
 VALUES (${id},${accommodationId},${lit(neutral(str(r.fields,'roomType')))},${lit(neutral(str(r.fields,'description')))},
 ${price},${capacity},${num(r.fields,'totalRooms')||1},${lit(str(r.fields,'imageUrl'))},true,now(),now())
 ON CONFLICT (id) DO UPDATE SET accommodation_id=EXCLUDED.accommodation_id, room_type=EXCLUDED.room_type,
 description=EXCLUDED.description, price_per_night=EXCLUDED.price_per_night, capacity=EXCLUDED.capacity,
 total_rooms=EXCLUDED.total_rooms, image_url=EXCLUDED.image_url, active=true, updated_at=now();`);
}
for (const table of ['destinations', 'accommodations', 'rooms']) {
  lines.push(`SELECT setval(pg_get_serial_sequence('${table}','id'), (SELECT max(id) FROM ${table}));`);
}
lines.push('COMMIT;');

const sqlFile = path.join(projectRoot, 'tools/backend-sync/generated-catalog.sql');
fs.writeFileSync(sqlFile, lines.join('\n'));
if (!process.env.PGPASSWORD) {
  console.error('Set PGPASSWORD in your environment before running this seeder.');
  process.exit(1);
}
const out = execFileSync(psql, [...dbArgs, '-f', sqlFile], { encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 });
console.log(out.split('\n').filter((l) => /INSERT|UPDATE|ERROR|SET|COMMIT|BEGIN/i.test(l)).slice(-20).join('\n'));
console.log('Backend catalog seeded.');
