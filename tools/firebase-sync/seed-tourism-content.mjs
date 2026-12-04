// Seeds verified tourism information and content-matched accommodation/room
// images into Firestore using an authenticated admin token. The hardened rules
// deny client writes, so this tool uses the Firebase CLI user's OAuth token
// (or --token) with the Firestore REST API. It never prints or stores secrets.

import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

const projectId = 'fir-chatapp-33986';
const base = `https://firestore.googleapis.com/v1/projects/${projectId}/databases/(default)/documents`;
const root = path.resolve(import.meta.dirname, '..', '..');

function readToken() {
  const arg = process.argv.indexOf('--token');
  if (arg >= 0 && process.argv[arg + 1]) return process.argv[arg + 1];
  const config = path.join(os.homedir(), '.config', 'configstore', 'firebase-tools.json');
  if (fs.existsSync(config)) {
    const parsed = JSON.parse(fs.readFileSync(config, 'utf8'));
    if (parsed.tokens?.access_token) return parsed.tokens.access_token;
  }
  throw new Error('No admin token. Pass --token or run "firebase login" first.');
}

const token = readToken();
const headers = { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' };

function value(v) {
  if (v === null || v === undefined) return { nullValue: null };
  if (typeof v === 'string') return { stringValue: v };
  if (typeof v === 'boolean') return { booleanValue: v };
  if (typeof v === 'number') return Number.isInteger(v) ? { integerValue: String(v) } : { doubleValue: v };
  if (Array.isArray(v)) return { arrayValue: { values: v.map(value) } };
  throw new Error('Unsupported Firestore value: ' + typeof v);
}

function fieldsOf(obj) {
  const fields = {};
  for (const [key, val] of Object.entries(obj)) {
    if (val !== undefined) fields[key] = value(val);
  }
  return fields;
}

async function patch(collection, id, obj) {
  const mask = Object.keys(obj)
    .map((key) => `updateMask.fieldPaths=${encodeURIComponent(key)}`)
    .join('&');
  const url = `${base}/${collection}/${id}?${mask}`;
  const res = await fetch(url, {
    method: 'PATCH',
    headers,
    body: JSON.stringify({ fields: fieldsOf(obj) }),
  });
  if (!res.ok) {
    const text = await res.text();
    throw new Error(`PATCH ${collection}/${id} failed: ${res.status} ${text.slice(0, 200)}`);
  }
  return res.json();
}

async function list(collection, pageSize = 300) {
  const all = [];
  let pageToken = null;
  do {
    const url = `${base}/${collection}?pageSize=${pageSize}`
      + (pageToken ? `&pageToken=${encodeURIComponent(pageToken)}` : '');
    const res = await fetch(url, { headers });
    if (!res.ok) throw new Error(`LIST ${collection} failed: ${res.status}`);
    const json = await res.json();
    all.push(...(json.documents || []));
    pageToken = json.nextPageToken || null;
  } while (pageToken);
  return all;
}

const tourism = JSON.parse(fs.readFileSync(path.join(root, 'tools/firebase-sync/tourism-content.json'), 'utf8'));
const images = JSON.parse(fs.readFileSync(path.join(root, 'tools/firebase-sync/image-catalog.json'), 'utf8'));

const IMAGE_NOTE = 'Illustrative, permitted stock photography (Wikimedia Commons). It shows the type of place or room, not this demo property itself.';

let destinationCount = 0;
for (const item of tourism) {
  const { id, ...info } = item;
  await patch('destinations', String(id), info);
  destinationCount++;
  console.log('destination', id, 'tourism info updated');
}

const accommodations = await list('accommodations');
for (const doc of accommodations) {
  const id = Number(doc.name.split('/').pop());
  if (!Number.isFinite(id)) continue;
  const img = images.accommodations[id % images.accommodations.length];
  await patch('accommodations', String(id), {
    imageUrl: img.url,
    firebaseImageUrl: img.url,
    imageCreditUrl: img.creditUrl,
    imageLicense: img.license,
    imageNote: IMAGE_NOTE,
  });
}
console.log('accommodation images updated:', accommodations.length);

const rooms = await list('rooms');
for (const doc of rooms) {
  const id = Number(doc.name.split('/').pop());
  if (!Number.isFinite(id)) continue;
  const size = images.rooms.length;
  const a = id % size;
  const b = (a + 5) % size;
  const c = (a + 11) % size;
  const gallery = [images.rooms[a], images.rooms[b], images.rooms[c]].map((r) => r.url);
  await patch('rooms', String(id), {
    images: gallery,
    imageUrl: gallery[0],
    firebaseImageUrl: gallery[0],
    imageCreditUrl: images.rooms[a].creditUrl,
    imageLicense: images.rooms[a].license,
    imageNote: IMAGE_NOTE,
  });
}
console.log('room galleries updated:', rooms.length);
console.log('done: destinations=' + destinationCount
  + ' accommodations=' + accommodations.length + ' rooms=' + rooms.length);
