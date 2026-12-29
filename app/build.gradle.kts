plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.mockingbird.thirdhue"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.mockingbird.thirdhue"
        minSdk = 26
        targetSdk = 37
        // Every pull request raises both versions and sets the date. Settings shows them.
        versionCode = 2
        versionName = "1.1.0"
        buildConfigField("String", "BUILD_DATE", "\"December 29, 2026\"")
    }

    buildTypes {
        release {
            // Only ever sideloaded, so the debug key is good enough to sign it. Everyone's is different, and
            // published releases must always use the same one (see tools/release.sh).
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles("proguard-rules.pro")
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/*.md")
    }
    // Anyone who gets the app file also gets the notices for the libraries inside it.
    sourceSets.getByName("main").assets.srcDir("../licenses")
    testOptions.unitTests.all { it.testLogging.showStandardStreams = true }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.serialization.json)
    implementation(libs.anthropic)
    testImplementation(libs.junit)
}
