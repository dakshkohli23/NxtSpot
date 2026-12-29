plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.nxtspot.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.nxtspot.app"
        minSdk = 26
        targetSdk = 36
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionName = "0.3.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
        buildConfigField("String", "REPO", "\"${System.getenv("GITHUB_REPOSITORY").orEmpty()}\"")
        buildConfigField("String", "SUPABASE_URL", "\"${System.getenv("SUPABASE_URL").orEmpty().trim()}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${System.getenv("SUPABASE_PUBLISHABLE_KEY").orEmpty().trim()}\"")
    }
    // Fixed test key, so new builds install over old ones
    val key = file("debug.keystore")
    if (System.getenv("GITHUB_ACTIONS") == "true" && !key.exists())
        throw GradleException("Add the DEBUG_KEYSTORE_BASE64 secret, or updates will not install")
    if (key.exists()) signingConfigs.getByName("debug") { storeFile = key }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}
dependencies {
    implementation("io.coil-kt:coil-compose:2.7.0")
    val bom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(bom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
}
