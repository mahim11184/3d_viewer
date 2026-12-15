plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.mahim.quick3d"
    compileSdk = 35

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    defaultConfig {
        applicationId = "com.mahim.quick3d"
        minSdk = 24
        targetSdk = 35
        versionCode = 3
        versionName = "2.2-multiformat"

        // C++ compiler flags belong to the defaultConfig CMake options.
        externalNativeBuild {
            cmake {
                cppFlags += listOf("-std=c++17", "-fexceptions", "-frtti", "-Os", "-g0", "-ffunction-sections", "-fdata-sections")
                // Remove unused native sections and symbol tables from the final .so files.
                linkerFlags += listOf("-Wl,--gc-sections", "-Wl,--strip-all")
            }
        }

        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}

dependencies {
    implementation("com.google.android.filament:filament-android:1.56.0")
    implementation("com.google.android.filament:gltfio-android:1.56.0")
    implementation("com.google.android.filament:filament-utils-android:1.56.0")
    implementation("com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0")
}

// ABI-specific APK outputs are packaged by the current GitHub Actions workflow.
