// SAM Store for flip phones (D85): install and update apps from trusted F-Droid repos with keys
// alone. Apache-2.0.
plugins {
    id("com.android.application")
}

android {
    namespace = "org.superawesomemagical.flip.store"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.superawesomemagical.flip.store"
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
            // repos.json: the trusted repos, shared with build/build-flip.
            assets.directories.add("../shared")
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
