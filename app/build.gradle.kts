plugins {
    id("com.google.gms.google-services")
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
// Nunito is fetched from the Fontsource CDN while building
listOf(400, 600, 800).forEach { w ->
    val font = file("src/main/res/font/nunito_$w.ttf")
    if (!font.exists()) {
        font.parentFile.mkdirs()
        val url = uri("https://cdn.jsdelivr.net/fontsource/fonts/nunito@5/latin-$w-normal.ttf").toURL()
        font.writeBytes(url.readBytes())
    }
}
android {
    namespace = "com.nxtspot.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.nxtspot.app"
        minSdk = 28
        targetSdk = 36
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionName = "0.3.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
        buildConfigField("boolean", "STORE", "false")
        buildConfigField("String", "REPO", "\"${System.getenv("GITHUB_REPOSITORY").orEmpty()}\"")
        buildConfigField("String", "SUPABASE_URL", "\"${System.getenv("SUPABASE_URL").orEmpty().trim()}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${System.getenv("SUPABASE_PUBLISHABLE_KEY").orEmpty().trim()}\"")
    }
    // Fixed test key, so new builds install over old ones
    val key = file("debug.keystore")
    if (System.getenv("GITHUB_ACTIONS") == "true" && !key.exists())
        throw GradleException("Add the DEBUG_KEYSTORE_BASE64 secret, or updates will not install")
    if (key.exists()) signingConfigs.getByName("debug") { storeFile = key }
    // Play Store builds are signed with your private upload key
    buildTypes.getByName("release") {
        buildConfigField("boolean", "STORE", "true")
        val upload = file("upload.keystore")
        if (upload.exists()) signingConfig = signingConfigs.create("upload") {
            storeFile = upload
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }
    // Lint still writes its report, but no longer stops a test build
    lint { abortOnError = false }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}
dependencies {
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.composables:icons-lucide-android:1.1.0")
    implementation("org.osmdroid:osmdroid-android:6.1.20")
    implementation(platform("com.google.firebase:firebase-bom:33.15.0"))
    implementation("com.google.firebase:firebase-messaging")
    testImplementation("junit:junit:4.13.2")
    val bom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(bom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
}
