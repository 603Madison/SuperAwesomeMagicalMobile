// SAM Health for flip phones (D125): today, and quick logging, for SuperAwesomeMagicalHealth. Apache-2.0.
plugins {
    id("com.android.application")
}

android {
    namespace = "org.superawesomemagical.flip.health"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.superawesomemagical.flip.health"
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
        getByName("test").java.directories.add("src/test/kotlin")
    }

    lint { disable += "ExpiredTargetSdkVersion" }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(project(":link"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
}
