// SAM Wi-Fi for flip phones (D79, D85): joins free Wi-Fi spots and accepts their terms page.
// Its own app, so SAM Home can stay without internet access. Apache-2.0.
plugins {
    id("com.android.application")
}

android {
    namespace = "org.superawesomemagical.flip.wifi"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.superawesomemagical.flip.wifi"
        minSdk = 30
        targetSdk = 30  // like the phone; see home/build.gradle.kts
        versionName = (project.findProperty("VERSION_NAME") ?: "0.0.0-dev").toString()
        versionCode = (project.findProperty("VERSION_CODE") ?: "1").toString().toInt()
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets {
        getByName("main") {
            java.directories.add("src/main/kotlin")
        }
    }

    lint { disable += "ExpiredTargetSdkVersion" }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(project(":ui"))
}
