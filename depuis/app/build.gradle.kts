import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Clé de signature personnelle, hors du dépôt. Voir README.md.
val signing = rootProject.file("keystore.properties").takeIf { it.exists() }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) } }

android {
    namespace = "app.depuis"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.depuis"
        minSdk = 26
        targetSdk = 37
    }

    // Trois apps, un même socle : elles s'installent côte à côte, chacune avec ses données.
    flavorDimensions += "style"
    productFlavors {
        create("simple") {
            versionCode = 2
            versionName = "1.1"
        }
        create("rpg") {
            applicationIdSuffix = ".rpg"
            versionCode = 1
            versionName = "1.0"
        }
        create("noxchalla") {
            applicationIdSuffix = ".noxchalla"
            versionCode = 1
            versionName = "1.0"
        }
    }

    signingConfigs {
        if (signing != null) {
            create("personal") {
                storeFile = rootProject.file(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("personal")
        }
    }

    testOptions.unitTests {
        isIncludeAndroidResources = true
        all {
            if (project.hasProperty("captures")) {
                it.systemProperty("captures", "true")
                it.systemProperty("roborazzi.test.record", "true")
            }
        }
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.serialization.json)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.compose.ui.test)
    debugImplementation(platform(libs.compose.bom))
    debugImplementation(libs.compose.ui.test.manifest)
}
