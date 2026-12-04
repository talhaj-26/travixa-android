#!/usr/bin/env python3
"""Safe, idempotent importer for the public TRAVIXA catalog only.

Dry-run is the default. --apply upserts only records already owned by this
importer or previously absent. It never deletes Firestore documents or files.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
import uuid
from datetime import datetime, timezone
from decimal import Decimal
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import quote, urljoin, urlsplit
from urllib.request import Request, urlopen

import firebase_admin
from firebase_admin import credentials, firestore, storage


SOURCE_SYSTEM = "travixa-spring-boot"
SCHEMA_VERSION = 1
MAX_IMAGE_BYTES = 20 * 1024 * 1024
COLLECTION_FIELDS = {
    "destinations": ("id", "name", "city", "country", "description", "imageUrl", "createdAt", "updatedAt"),
    "accommodations": ("id", "destinationId", "destinationName", "destinationCity", "name", "type",
                       "address", "description", "imageUrl", "contactNumber", "active", "createdAt", "updatedAt"),
    "rooms": ("id", "accommodationId", "accommodationName", "roomType", "description", "pricePerNight",
              "capacity", "totalRooms", "imageUrl", "active", "createdAt", "updatedAt"),
}
ID_FIELDS = {"destinations": "id", "accommodations": "id", "rooms": "id"}


class ImportErrorSafe(RuntimeError):
    pass


def read_json(url: str):
    request = Request(url, headers={"Accept": "application/json", "User-Agent": "TRAVIXA-catalog-import/1"})
    with urlopen(request, timeout=25) as response:
        final = urlsplit(response.geturl())
        wanted = urlsplit(url)
        if (final.scheme, final.hostname, final.port) != (wanted.scheme, wanted.hostname, wanted.port):
            raise ImportErrorSafe("The backend redirected a catalog request to another host.")
        if response.status != 200:
            raise ImportErrorSafe(f"Backend request failed with HTTP {response.status}.")
        try:
            return json.loads(response.read().decode("utf-8"), parse_float=Decimal)
        except (UnicodeDecodeError, json.JSONDecodeError) as exc:
            raise ImportErrorSafe("The backend returned malformed JSON.") from exc


def checked_api_base(value: str) -> tuple[str, str]:
    parsed = urlsplit(value)
    if not parsed.scheme or not parsed.hostname or parsed.username or parsed.password:
        raise ImportErrorSafe("TRAVIXA_API_BASE_URL must be an absolute API URL without credentials.")
    if parsed.query or parsed.fragment or not parsed.path.endswith("/api/") or value != value.strip():
        raise ImportErrorSafe("TRAVIXA_API_BASE_URL must end in /api/ and contain no query or fragment.")
    if parsed.scheme != "https" and not (parsed.scheme == "http" and parsed.hostname in {"localhost", "127.0.0.1", "::1"}):
        raise ImportErrorSafe("HTTP is allowed only for a backend on this computer; remote backends must use HTTPS.")
    origin = f"{parsed.scheme}://{parsed.netloc}"
    return value, origin


def load_credits(path: Path) -> dict[str, dict[str, str]]:
    if not path.is_file():
        raise ImportErrorSafe(f"Image credits document is missing: {path}")
    credits = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        if not line.startswith("|") or "Wikimedia" in line or "Stored file" in line or "---" in line:
            continue
        cells = [cell.strip() for cell in line.strip().strip("|").split("|")]
        if len(cells) != 5:
            continue
        filename = cells[1].strip("`")
        if not filename.lower().endswith((".jpg", ".jpeg", ".png", ".webp")):
            continue
        credits[filename] = {
            "author": cells[2],
            "license": cells[3],
            "sourceUrl": cells[4],
        }
    return credits


def local_upload_url(origin: str, image_url: str) -> str | None:
    if not isinstance(image_url, str) or not image_url.strip():
        return None
    parsed = urlsplit(image_url.strip())
    if parsed.scheme:
        base = urlsplit(origin)
        if (parsed.scheme, parsed.hostname, parsed.port) != (base.scheme, base.hostname, base.port):
            return None
        path = parsed.path
    else:
        path = parsed.path
    match = re.fullmatch(r"/uploads/([A-Za-z0-9._-]+)", path)
    if not match:
        return None
    return f"{origin}{path}"


def is_real_image(data: bytes, content_type: str) -> bool:
    if not content_type.lower().startswith("image/"):
        return False
    return (
        data.startswith(b"\xff\xd8\xff")
        or data.startswith(b"\x89PNG\r\n\x1a\n")
        or data.startswith((b"GIF87a", b"GIF89a"))
        or (len(data) >= 12 and data[:4] == b"RIFF" and data[8:12] == b"WEBP")
    )


def read_image(url: str) -> tuple[bytes, str]:
    request = Request(url, headers={"User-Agent": "TRAVIXA-catalog-import/1"})
    with urlopen(request, timeout=30) as response:
        final, expected = urlsplit(response.geturl()), urlsplit(url)
        if (final.scheme, final.hostname, final.port) != (expected.scheme, expected.hostname, expected.port):
            raise ImportErrorSafe("An image request redirected to a different host.")
        data = response.read(MAX_IMAGE_BYTES + 1)
        content_type = response.headers.get_content_type()
    if len(data) > MAX_IMAGE_BYTES:
        raise ImportErrorSafe("A catalog image exceeded the 20 MB import limit.")
    if not is_real_image(data, content_type):
        raise ImportErrorSafe("A catalog image was not a recognized image file or MIME type.")
    return data, content_type


def fetch_catalog(api_base: str) -> dict[str, list[dict]]:
    destinations = read_json(urljoin(api_base, "destinations"))
    accommodations = read_json(urljoin(api_base, "accommodations"))
    if not isinstance(destinations, list) or not isinstance(accommodations, list):
        raise ImportErrorSafe("The catalog endpoints must return JSON arrays.")
    rooms = []
    for accommodation in accommodations:
        if not isinstance(accommodation, dict) or not accommodation.get("active", False):
            continue
        identifier = accommodation.get("id")
        if identifier is None:
            raise ImportErrorSafe("An accommodation response did not contain its backend ID.")
        result = read_json(urljoin(api_base, f"accommodations/{identifier}/rooms"))
        if not isinstance(result, list):
            raise ImportErrorSafe("A room endpoint did not return a JSON array.")
        rooms.extend(room for room in result if isinstance(room, dict) and room.get("active", False))
    return {"destinations": destinations, "accommodations": accommodations, "rooms": rooms}


def build_documents(api_data: dict[str, list[dict]]) -> dict[str, dict[str, dict]]:
    result = {}
    for collection, records in api_data.items():
        docs = {}
        for record in records:
            if not isinstance(record, dict):
                continue
            active = record.get("active", True)
            if active is not True:
                continue
            identifier = record.get(ID_FIELDS[collection])
            if not isinstance(identifier, int) or identifier <= 0:
                raise ImportErrorSafe(f"A {collection} record has no valid numeric backend ID.")
            document = {field: record.get(field) for field in COLLECTION_FIELDS[collection]}
            if collection == "rooms" and isinstance(document.get("pricePerNight"), Decimal):
                document["pricePerNight"] = float(document["pricePerNight"])
            document.update({"isActive": True, "syncedAt": datetime.now(timezone.utc),
                             "schemaVersion": SCHEMA_VERSION, "sourceSystem": SOURCE_SYSTEM})
            docs[str(identifier)] = document
        result[collection] = docs
    return result


def attach_image_credit(documents, origin, credits):
    unique_images = {}
    for collection, docs in documents.items():
        for document in docs.values():
            source_url = local_upload_url(origin, document.get("imageUrl"))
            if not source_url:
                continue
            filename = source_url.rsplit("/", 1)[-1]
            credit = credits.get(filename)
            if not credit:
                continue
            if filename not in unique_images:
                unique_images[filename] = (*read_image(source_url), credit, f"public-images/uploads/{filename}")
            data, content_type, image_credit, storage_path = unique_images[filename]
            document.update({
                "firebaseStoragePath": storage_path,
                "imageAttribution": image_credit["author"],
                "imageLicense": image_credit["license"],
                "imageSourceUrl": image_credit["sourceUrl"],
            })
            if collection == "accommodations":
                document["imageUsageNote"] = (
                    "Destination-area photograph; it does not claim to depict this lodging listing."
                )
    return unique_images


def make_download_url(bucket_name: str, object_path: str, token: str) -> str:
    return ("https://firebasestorage.googleapis.com/v0/b/" + quote(bucket_name, safe="")
            + "/o/" + quote(object_path, safe="") + "?alt=media&token=" + quote(token, safe=""))


def initialize_firebase(project_id: str, bucket_name: str):
    credential_path = os.environ.get("GOOGLE_APPLICATION_CREDENTIALS", "").strip()
    if not credential_path or not Path(credential_path).is_file():
        raise ImportErrorSafe("Set GOOGLE_APPLICATION_CREDENTIALS to a local service-account JSON outside the repository.")
    if not project_id or not bucket_name:
        raise ImportErrorSafe("FIREBASE_PROJECT_ID and FIREBASE_STORAGE_BUCKET are required for --apply.")
    credential = credentials.ApplicationDefault()
    app = firebase_admin.initialize_app(credential, {
        "projectId": project_id,
        "storageBucket": bucket_name,
    })
    return app, firestore.client(app=app), storage.bucket(app=app)


def check_firestore_collisions(db, documents):
    for collection, docs in documents.items():
        for identifier in docs:
            existing = db.collection(collection).document(identifier).get()
            if existing.exists and existing.to_dict().get("sourceSystem") != SOURCE_SYSTEM:
                raise ImportErrorSafe(
                    f"Refusing to overwrite an existing unowned {collection}/{identifier} document."
                )


def check_storage_collisions(bucket, images):
    for filename, (_, _, _, object_path) in images.items():
        blob = bucket.blob(object_path)
        if not blob.exists():
            continue
        blob.reload()
        metadata = blob.metadata or {}
        if metadata.get("travixaSourceSystem") != SOURCE_SYSTEM:
            raise ImportErrorSafe(f"Refusing to overwrite an existing unowned Storage object {object_path}.")
        if not metadata.get("firebaseStorageDownloadTokens"):
            raise ImportErrorSafe(f"The existing owned image {filename} has no Firebase download token.")


def apply_import(db, bucket, documents, images):
    image_urls = {}
    for filename, (data, content_type, credit, object_path) in images.items():
        blob = bucket.blob(object_path)
        if blob.exists():
            blob.reload()
            token = (blob.metadata or {}).get("firebaseStorageDownloadTokens")
        else:
            token = str(uuid.uuid4())
            blob.metadata = {
                "firebaseStorageDownloadTokens": token,
                "travixaSourceSystem": SOURCE_SYSTEM,
                "author": credit["author"],
                "license": credit["license"],
                "sourceUrl": credit["sourceUrl"],
            }
            blob.upload_from_string(data, content_type=content_type)
        image_urls[filename] = make_download_url(bucket.name, object_path, token)

    for collection, docs in documents.items():
        for identifier, document in docs.items():
            image_url = document.get("imageUrl")
            if isinstance(image_url, str):
                filename = image_url.rstrip("/").rsplit("/", 1)[-1]
                if filename in image_urls and "firebaseStoragePath" in document:
                    document["firebaseImageUrl"] = image_urls[filename]
            db.collection(collection).document(identifier).set(document, merge=True)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true", help="Perform idempotent upserts. Without this flag, only validate and report.")
    parser.add_argument("--credits-file", type=Path, help="Markdown image credits file; defaults to the existing backend credits document.")
    args = parser.parse_args()

    try:
        api_base, origin = checked_api_base(os.environ.get("TRAVIXA_API_BASE_URL", ""))
        firebase_project = os.environ.get("FIREBASE_PROJECT_ID", "").strip()
        storage_bucket = os.environ.get("FIREBASE_STORAGE_BUCKET", "").strip()
        default_credits = Path(__file__).resolve().parents[3] / "App_Backend" / "travixa_app_backend" / "DEMO_IMAGE_CREDITS.md"
        credits = load_credits(args.credits_file or default_credits)
        documents = build_documents(fetch_catalog(api_base))
        images = attach_image_credit(documents, origin, credits)
        counts = {name: len(rows) for name, rows in documents.items()}
        print("Validated backend catalog records:", json.dumps(counts, sort_keys=True))
        print(f"Verified credited local images: {len(images)}")
        if not args.apply:
            print("Dry-run only. No Firebase records or files were changed. Use --apply after reviewing the plan.")
            return 0

        app, db, bucket = initialize_firebase(firebase_project, storage_bucket)
        check_firestore_collisions(db, documents)
        check_storage_collisions(bucket, images)
        apply_import(db, bucket, documents, images)
        firebase_admin.delete_app(app)
        print("Import complete: idempotent upserts finished; no documents or files were deleted.")
        return 0
    except (ImportErrorSafe, HTTPError, URLError, OSError, ValueError) as exc:
        print(f"Import stopped safely: {exc}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
