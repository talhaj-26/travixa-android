# TRAVIXA Android API configuration

The Android app reads one validated URL from `BuildConfig.API_BASE_URL`. It does not try another host when the selected backend fails. The debug default is the Android Emulator host mapping, `http://10.0.2.2:8082/api/`. Release builds require a configured HTTPS URL.

Set the URL for one build with `-PtravixaApiBaseUrl=...` or set `TRAVIXA_API_BASE_URL` in the build environment. The value must end with `/api/` and must not contain credentials, a query, or a fragment. The property is not stored in source control.

## Choose a development environment

Run commands from `Project/` in PowerShell.

### Android Emulator

No override is needed. The debug default is `http://10.0.2.2:8082/api/`:

```powershell
.\gradlew.bat :app:assembleDebug
```

### Physical device over USB with ADB reverse

Connect and authorize the phone, then forward its loopback port to the laptop:

```powershell
adb reverse tcp:8082 tcp:8082
.\gradlew.bat -PtravixaApiBaseUrl=http://127.0.0.1:8082/api/ :app:assembleDebug
```

The reverse rule is tied to the ADB connection. Reapply it after reconnecting the device.

### Physical device over the same Wi-Fi/LAN

Get the laptop's current Wi-Fi IPv4 address with `ipconfig`. Replace the placeholder below; do not save a changing private IP in source files:

```powershell
.\gradlew.bat -PtravixaApiBaseUrl=http://<LAPTOP_LAN_IP>:8082/api/ :app:assembleDebug
```

If Spring Boot is not listening on the Wi-Fi interface, start it with an explicit local-development bind address:

```powershell
$env:SERVER_ADDRESS = "0.0.0.0"
.\mvnw.cmd spring-boot:run
```

Allow inbound TCP 8082 only on the laptop's private network profile. Do not expose this development HTTP listener to the public internet. The phone and laptop must be on the same reachable LAN; a private laptop IP cannot route from an unrelated mobile network.

### Hosted production backend

Replace the example host with the deployed public API domain:

```powershell
.\gradlew.bat -PtravixaApiBaseUrl=https://api.yourdomain.com/api/ :app:assembleRelease
```

The release build fails validation if the URL is missing, malformed, lacks the `/api/` path/trailing slash, or uses HTTP. Android release network policy also denies cleartext traffic.

## Backend and endpoint checks

From `App_Backend/travixa_app_backend/`, start the backend with:

```powershell
.\mvnw.cmd spring-boot:run
```

The configured port remains 8082. Check the public API locally without printing its records:

```powershell
$response = Invoke-WebRequest http://127.0.0.1:8082/api/destinations
"HTTP $([int]$response.StatusCode)"
```

The native Android client is not a browser and does not use browser CORS. Destination/accommodation images returned as `/uploads/...` are resolved against the selected backend origin, without the `/api/` prefix. The existing backend `/uploads/**` resource handler serves those files.

Development builds permit HTTP for emulator, USB reverse, and changing LAN addresses. Release builds use the main network security policy, which denies cleartext HTTP. Debug network logs contain only method, host, status, duration, and a categorized failure; they omit request paths, query values, bodies, credentials, and authorization headers.

## Secure public deployment checklist

- Host Spring Boot behind a maintained HTTPS reverse proxy or managed ingress with a valid certificate and automatic renewal.
- Point public DNS A/AAAA records at the service and verify the certificate hostname matches the API domain.
- Expose only HTTPS (normally TCP 443) to mobile networks. Keep PostgreSQL private and restrict backend/database firewall rules.
- Proxy both `/api/**` and `/uploads/**` to the backend; verify uploaded images are reachable through HTTPS from outside the hosting network.
- Store production database credentials and signing secrets in deployment secret storage/environment variables, never in Android BuildConfig or the repository.
- Verify the production hostname, TLS chain, API endpoints, authentication, and image URLs from an external mobile network before distributing a release.

## Public catalog fallback

Destination, accommodation, and room browsing uses Spring Boot first, then the Firebase catalog backup for network failures or HTTP 5xx, then the Room public-catalog cache. Authentication and all booking, payment, and invoice requests continue to use Spring Boot only. Firebase setup, security rules, Room schema, image backup, and the guarded import command are documented in [FIREBASE_SETUP.md](FIREBASE_SETUP.md).
