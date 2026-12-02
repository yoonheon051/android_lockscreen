import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.owl.lockscreen"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.owl.lockscreen"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    // Your own pictures / app name live in <project>/private/res (git-ignored).
    // Anything there overrides the neutral placeholders in src/main/res.
    val privateRes = rootProject.file("private/res")
    if (privateRes.isDirectory) {
        sourceSets.getByName("debug").res.srcDir(privateRes)
        sourceSets.getByName("release").res.srcDir(privateRes)
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}
