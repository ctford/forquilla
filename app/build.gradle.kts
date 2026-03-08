import java.io.ByteArrayOutputStream
import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

fun gitShortHash(): String {
    return try {
        val gitDir = File(rootDir, ".git")
        if (!gitDir.exists()) return "unknown"

        val headFile = File(gitDir, "HEAD")
        if (!headFile.exists()) return "unknown"

        val head = headFile.readText().trim()
        val fullHash = if (head.startsWith("ref: ")) {
            val refPath = head.removePrefix("ref: ").trim()
            val refFile = File(gitDir, refPath)
            if (refFile.exists()) {
                refFile.readText().trim()
            } else {
                val packedRefs = File(gitDir, "packed-refs")
                if (packedRefs.exists()) {
                    packedRefs.readLines()
                        .firstOrNull { it.endsWith(" $refPath") && !it.startsWith("#") && !it.startsWith("^") }
                        ?.substringBefore(" ")
                        ?.trim()
                        ?: "unknown"
                } else {
                    "unknown"
                }
            }
        } else {
            head
        }

        fullHash.takeIf { it.length >= 7 }?.substring(0, 7) ?: "unknown"
    } catch (_: Exception) {
        "unknown"
    }
}

android {
    namespace = "com.forquilla"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.forquilla"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.1"
        resValue("string", "git_short_hash", gitShortHash())

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test:1.9.24")
}
