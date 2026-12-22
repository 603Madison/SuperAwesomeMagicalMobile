// The shared look for our flip-phone apps (D85): Lexend, the palette, D-pad list screens, soft keys,
// dialogs and TCL's soft-key bar. Apache-2.0.
plugins {
    id("com.android.library")
}

android {
    namespace = "org.superawesomemagical.flip.ui"
    compileSdk = 36
    defaultConfig { minSdk = 30 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets { getByName("main").java.directories.add("src/main/kotlin") }
}
