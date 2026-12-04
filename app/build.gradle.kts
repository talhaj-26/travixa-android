import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val localApiBaseUrl = localProperties.getProperty("travixaApiBaseUrl")
val apiBaseUrlProperty = providers.gradleProperty("travixaApiBaseUrl")
    .orElse(providers.environmentVariable("TRAVIXA_API_BASE_URL"))
val configuredApiBaseUrl = (apiBaseUrlProperty.orNull ?: localApiBaseUrl)
    ?.trim()?.takeIf { it.isNotEmpty() }
// Emulator host loopback; no private LAN address is published as a default.
val defaultDebugApiBaseUrl = "http://10.0.2.2:8082/api/"

fun checkedApiBaseUrl(value: String, requireHttps: Boolean): String {
    if (value != value.trim() || !value.endsWith("/")) {
        throw GradleException("TRAVIXA API URL must be trimmed and end with a slash: .../api/")
    }
    val uri = try {
        URI(value)
    } catch (failure: Exception) {
        throw GradleException("TRAVIXA API URL is malformed.", failure)
    }
    if (!uri.isAbsolute || uri.host.isNullOrBlank() || uri.rawUserInfo != null
        || uri.rawQuery != null || uri.rawFragment != null
        || !uri.path.endsWith("/api/")
    ) {
        throw GradleException("TRAVIXA API URL must include a host and end in /api/.")
    }
    val scheme = uri.scheme.lowercase()
    if (scheme != "https" && scheme != "http") {
        throw GradleException("TRAVIXA API URL must use HTTP or HTTPS.")
    }
    if (requireHttps && scheme != "https") {
        throw GradleException("Release builds require an HTTPS TRAVIXA API URL.")
    }
    if (uri.port == 0 || uri.port > 65535) {
        throw GradleException("TRAVIXA API URL contains an invalid port.")
    }
    return value
}

fun buildConfigString(value: String): String =
    "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val debugApiBaseUrl =
    checkedApiBaseUrl(configuredApiBaseUrl ?: defaultDebugApiBaseUrl, requireHttps = false)
val releaseApiBaseUrl = configuredApiBaseUrl.orEmpty()

android {
    namespace = "com.project.travixa"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.project.travixa"
        minSdk = 23
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", buildConfigString(debugApiBaseUrl))
            buildConfigField("boolean", "NETWORK_DIAGNOSTICS_ENABLED", "true")
        }
        release {
            buildConfigField("String", "API_BASE_URL", buildConfigString(releaseApiBaseUrl))
            buildConfigField("boolean", "NETWORK_DIAGNOSTICS_ENABLED", "false")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // Firebase BoM
    implementation(platform("com.google.firebase:firebase-bom:34.19.0"))

// Firebase SDKs - versions managed by BoM
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-storage")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    implementation("androidx.room:room-runtime:2.8.5")
    annotationProcessor("androidx.room:room-compiler:2.8.5")
    implementation("androidx.drawerlayout:drawerlayout:1.2.0")
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.github.bumptech.glide:glide:4.16.0")

    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.gson)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}

val releaseApiUrlForValidation = releaseApiBaseUrl
val validateReleaseApiBaseUrl = tasks.register("validateReleaseApiBaseUrl") {
    group = "verification"
    description = "Checks that release builds use a configured HTTPS TRAVIXA API URL."
    inputs.property("apiBaseUrl", releaseApiUrlForValidation)
    doLast {
        val apiUrl = inputs.properties["apiBaseUrl"] as String
        if (apiUrl.isBlank()) {
            throw GradleException(
                "Set -PtravixaApiBaseUrl=https://your-public-domain/api/ " +
                        "or TRAVIXA_API_BASE_URL before building a release."
            )
        }
        if (apiUrl != apiUrl.trim() || !apiUrl.endsWith("/")) {
            throw GradleException("Release API URL must be trimmed and end with /api/.")
        }
        val uri = try {
            URI(apiUrl)
        } catch (failure: Exception) {
            throw GradleException("Release API URL is malformed.", failure)
        }
        if (!uri.isAbsolute || uri.host.isNullOrBlank() || uri.rawUserInfo != null
            || uri.rawQuery != null || uri.rawFragment != null
            || !uri.path.endsWith("/api/") || !uri.scheme.equals("https", ignoreCase = true)
            || uri.port == 0 || uri.port > 65535
        ) {
            throw GradleException("Release API URL must be a valid HTTPS URL ending with /api/.")
        }
    }
}

tasks.configureEach {
    if (name == "preReleaseBuild") {
        dependsOn(validateReleaseApiBaseUrl)
    }
}
