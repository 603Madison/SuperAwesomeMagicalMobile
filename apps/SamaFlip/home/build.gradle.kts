// SAM Home for flip phones (D85): a D-pad-only home screen and app list. Apache-2.0.
plugins {
    id("com.android.application")
}

android {
    namespace = "org.superawesomemagical.flip.home"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.superawesomemagical.flip.home"
        // Android 11: the TCL Flip 2 / Dumbphone 2.
        minSdk = 30
        // Android 11, like the phone: also keeps access to TCL's soft-key bar (TclMenuBar.kt).
        targetSdk = 30
        versionName = (project.findProperty("VERSION_NAME") ?: "0.0.0-dev").toString()
        versionCode = (project.findProperty("VERSION_CODE") ?: "1").toString().toInt()
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Unsigned here: build/build-flip signs every flip APK with the flip key.
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets {
        getByName("main").java.directories.add("src/main/kotlin")
    }

    lint {
        // A Play Store rule; these apps are sideloaded onto an Android 11 phone (D85).
        disable += "ExpiredTargetSdkVersion"
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(project(":ui"))
}
