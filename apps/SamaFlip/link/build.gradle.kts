// What our flip-phone apps that talk to your own servers share (D124): addresses, requests, keeping a
// sign-in locked away, and signing in from another phone or computer. Apache-2.0.
plugins {
    id("com.android.library")
}

android {
    namespace = "org.superawesomemagical.flip.link"
    compileSdk = 36
    defaultConfig { minSdk = 30 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets {
        getByName("main").java.directories.add("src/main/kotlin")
        getByName("test").java.directories.add("src/test/kotlin")
    }
}

dependencies {
    api(project(":ui"))
    implementation("com.google.zxing:core:3.5.3") // QR codes, Apache-2.0
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
}
