<#
.SYNOPSIS
    Synchronises the TRAVIXA Spring Boot public catalogue into Cloud Firestore.

.DESCRIPTION
    Reads the public backend endpoints (destinations, accommodations, rooms) and
    upserts them into Firestore with stable numeric document IDs. The operation
    is idempotent: running it repeatedly updates the same documents and never
    deletes records that are no longer returned by the backend.

    Two authentication modes are supported:

      Trusted (recommended)
        Pass -AccessToken with a Google OAuth access token obtained from a
        service account or an authorised administrator, e.g.
            gcloud auth print-access-token
        The hardened Firestore rules deny client writes to the catalogue, so a
        trusted token (or the Admin SDK) is required in production.

      Demo bootstrap
        Omit -AccessToken. The script signs in anonymously with the public
        Firebase Web API key from app/google-services.json. This only works
        while the project's rules still permit authenticated client writes and
        exists so a demo environment can be seeded before rules are hardened.
        Do not use this mode in production.

.PARAMETER BackendBaseUrl
    Backend API root, e.g. http://127.0.0.1:8082/api

.PARAMETER GoogleServicesJson
    Path to app/google-services.json. Used to discover project ID and API key.

.PARAMETER AccessToken
    Optional trusted OAuth/Firebase bearer token. When supplied, anonymous
    demo sign-in is skipped.

.PARAMETER DryRun
    Fetches and validates everything but performs no Firestore writes.

.EXAMPLE
    .\sync-catalog.ps1 -BackendBaseUrl http://127.0.0.1:8082/api

.EXAMPLE
    .\sync-catalog.ps1 -AccessToken (gcloud auth print-access-token)
#>
[CmdletBinding()]
param(
    [string]$BackendBaseUrl = "http://127.0.0.1:8082/api",
    [string]$GoogleServicesJson,
    [string]$AccessToken,
    [switch]$DryRun
)

$ErrorActionPreference = "Stop"

if ([string]::IsNullOrWhiteSpace($GoogleServicesJson)) {
    $GoogleServicesJson = Join-Path $PSScriptRoot "..\..\app\google-services.json"
}

function Write-Step([string]$Message) {
    Write-Host "==> $Message" -ForegroundColor Cyan
}

function Get-Json([string]$Uri, [hashtable]$Headers) {
    Invoke-RestMethod -Uri $Uri -Headers $Headers -Method GET -TimeoutSec 60
}

function ConvertTo-FirestoreValue($Value) {
    if ($null -eq $Value) { return @{ nullValue = $null } }
    if ($Value -is [bool]) { return @{ booleanValue = $Value } }
    if ($Value -is [int] -or $Value -is [long] -or $Value -is [double] -or
        $Value -is [decimal] -or $Value -is [single]) {
        return @{ doubleValue = [double]$Value }
    }
    if ($Value -is [datetime]) {
        return @{ timestampValue = $Value.ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ss.fffZ") }
    }
    return @{ stringValue = [string]$Value }
}

function ConvertTo-FirestoreDocument([hashtable]$Fields) {
    $document = @{ fields = @{} }
    foreach ($key in $Fields.Keys) {
        $document.fields[$key] = ConvertTo-FirestoreValue $Fields[$key]
    }
    return $document
}

function Upsert-Document {
    param(
        [string]$Collection,
        [string]$Id,
        [hashtable]$Fields,
        [hashtable]$Headers,
        [string]$BaseUrl
    )
    $payload = ConvertTo-FirestoreDocument $Fields | ConvertTo-Json -Depth 12 -Compress
    if ($DryRun) {
        Write-Host "    [dry-run] $Collection/$Id" -ForegroundColor DarkGray
        return
    }
    Invoke-RestMethod -Uri "$BaseUrl/$Collection/$Id" -Method PATCH -Headers $Headers `
        -ContentType "application/json" -Body $payload -TimeoutSec 60 | Out-Null
}

function New-SyncFields {
    param([hashtable]$Fields, [string]$SourceLabel)
    $now = (Get-Date).ToUniversalTime()
    $result = @{}
    foreach ($key in $Fields.Keys) { $result[$key] = $Fields[$key] }
    $result["syncedAt"] = $now
    $result["syncSource"] = $SourceLabel
    return $result
}

if (-not (Test-Path $GoogleServicesJson)) {
    throw "google-services.json not found at $GoogleServicesJson"
}

$google = Get-Content $GoogleServicesJson -Raw | ConvertFrom-Json
$projectId = $google.project_info.project_id
if ([string]::IsNullOrWhiteSpace($projectId)) {
    throw "project_id is missing from $GoogleServicesJson"
}

$firestoreBase = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents"

if ([string]::IsNullOrWhiteSpace($AccessToken)) {
    $client = $google.client | Where-Object { $_.client_info.android_client_info.package_name -eq "com.project.travixa" } | Select-Object -First 1
    if ($null -eq $client) { $client = $google.client | Select-Object -First 1 }
    $apiKey = $client.api_key.current_key
    if ([string]::IsNullOrWhiteSpace($apiKey)) { throw "Firebase API key is missing from $GoogleServicesJson" }

    Write-Step "Signing in anonymously (demo bootstrap mode)"
    $signInBody = @{ returnSecureToken = $true } | ConvertTo-Json -Compress
    $signIn = Invoke-RestMethod -Uri "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$apiKey" `
        -Method POST -ContentType "application/json" -Body $signInBody -TimeoutSec 60
    $AccessToken = $signIn.idToken
    Write-Host "    Authenticated as Firebase UID $($signIn.localId) (demo mode)" -ForegroundColor Yellow
    Write-Host "    Deploy firebase/firestore.rules and use -AccessToken for trusted sync." -ForegroundColor Yellow
} else {
    Write-Step "Using supplied trusted access token"
}

$headers = @{ Authorization = "Bearer $AccessToken" }

Write-Step "Reading backend catalogue from $BackendBaseUrl"
$destinations = Get-Json "$BackendBaseUrl/destinations" @{}
$accommodations = Get-Json "$BackendBaseUrl/accommodations" @{}

$rooms = @()
foreach ($accommodation in $accommodations) {
    $accommodationRooms = Get-Json "$BackendBaseUrl/accommodations/$($accommodation.id)/rooms" @{}
    foreach ($room in $accommodationRooms) { $rooms += $room }
}

Write-Host "    destinations=$(@($destinations).Count) accommodations=$(@($accommodations).Count) rooms=$(@($rooms).Count)"

$failures = New-Object System.Collections.Generic.List[string]
$destinationOk = 0
$accommodationOk = 0
$roomOk = 0

Write-Step "Upserting destinations"
foreach ($item in $destinations) {
    if ($null -eq $item.id) { $failures.Add("destination without id: $($item.name)"); continue }
    try {
        $fields = New-SyncFields @{
            id = [long]$item.id
            name = [string]$item.name
            city = [string]$item.city
            country = [string]$item.country
            description = [string]$item.description
            imageUrl = [string]$item.imageUrl
            firebaseStoragePath = [string]$item.firebaseStoragePath
            firebaseImageUrl = [string]$item.firebaseImageUrl
            createdAt = [string]$item.createdAt
            updatedAt = [string]$item.updatedAt
            isActive = $true
        } "backend-sync"
        Upsert-Document -Collection "destinations" -Id ([string]$item.id) -Fields $fields -Headers $headers -BaseUrl $firestoreBase
        $destinationOk++
    } catch {
        $failures.Add("destination $($item.id) ($($item.name)): $($_.Exception.Message)")
    }
}

Write-Step "Upserting accommodations"
foreach ($item in $accommodations) {
    if ($null -eq $item.id) { $failures.Add("accommodation without id: $($item.name)"); continue }
    try {
        $fields = New-SyncFields @{
            id = [long]$item.id
            destinationId = [long]$item.destinationId
            destinationName = [string]$item.destinationName
            destinationCity = [string]$item.destinationCity
            name = [string]$item.name
            type = [string]$item.type
            address = [string]$item.address
            description = [string]$item.description
            imageUrl = [string]$item.imageUrl
            firebaseStoragePath = [string]$item.firebaseStoragePath
            firebaseImageUrl = [string]$item.firebaseImageUrl
            contactNumber = [string]$item.contactNumber
            createdAt = [string]$item.createdAt
            updatedAt = [string]$item.updatedAt
            isActive = [bool]($item.active -ne $false)
        } "backend-sync"
        Upsert-Document -Collection "accommodations" -Id ([string]$item.id) -Fields $fields -Headers $headers -BaseUrl $firestoreBase
        $accommodationOk++
    } catch {
        $failures.Add("accommodation $($item.id) ($($item.name)): $($_.Exception.Message)")
    }
}

Write-Step "Upserting rooms"
foreach ($item in $rooms) {
    if ($null -eq $item.id) { $failures.Add("room without id: $($item.roomType)"); continue }
    try {
        $fields = New-SyncFields @{
            id = [long]$item.id
            accommodationId = [long]$item.accommodationId
            accommodationName = [string]$item.accommodationName
            roomType = [string]$item.roomType
            description = [string]$item.description
            pricePerNight = [double]$item.pricePerNight
            capacity = [int]$item.capacity
            totalRooms = [int]$item.totalRooms
            imageUrl = [string]$item.imageUrl
            firebaseStoragePath = [string]$item.firebaseStoragePath
            firebaseImageUrl = [string]$item.firebaseImageUrl
            createdAt = [string]$item.createdAt
            updatedAt = [string]$item.updatedAt
            isActive = [bool]($item.active -ne $false)
        } "backend-sync"
        Upsert-Document -Collection "rooms" -Id ([string]$item.id) -Fields $fields -Headers $headers -BaseUrl $firestoreBase
        $roomOk++
    } catch {
        $failures.Add("room $($item.id) ($($item.roomType)): $($_.Exception.Message)")
    }
}

Write-Host ""
Write-Step "Synchronisation summary"
Write-Host "    destinations : $destinationOk / $(@($destinations).Count)"
Write-Host "    accommodations: $accommodationOk / $(@($accommodations).Count)"
Write-Host "    rooms        : $roomOk / $(@($rooms).Count)"
Write-Host "    project      : $projectId"

if ($failures.Count -gt 0) {
    Write-Host ""
    Write-Host "Failed records:" -ForegroundColor Red
    foreach ($failure in $failures) { Write-Host "  - $failure" -ForegroundColor Red }
    exit 1
}

Write-Host ""
Write-Host "Synchronisation completed with no failed records." -ForegroundColor Green

