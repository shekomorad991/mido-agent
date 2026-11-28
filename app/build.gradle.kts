plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.sherif.localagent"
    compileSdk = 34

    // حكم كلود (28 نوفمبر 2026): NDK r27c — إصدار واحد صريح يوحّد
    // وظيفتي CI (أوبونتو + ويندوز).
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "com.sherif.localagent"
        minSdk = 28
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0-phase1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // المرحلة 2: المخ المحلي بيشتغل arm64-v8a بس (Exynos 7904) —
        // توفير دقايق بناء وحجم APK.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    // المرحلة 2: البناء النيتف (llama.cpp عبر CMake).
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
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

    buildFeatures {
        compose = true
        // إصلاح فشل CI رقم 60 (28 نوفمبر 2026): في AGP 8+ صنف BuildConfig
        // مبيتولّدش افتراضيًا — وLocalBrain بيستخدم BuildConfig.DEBUG عشان
        // يقيّد سجل MIDO_DEBUG بنسخ الديبج (حكم كلود). من غير السطر ده
        // الكومبايل بيفشل بـ Unresolved reference 'BuildConfig'.
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Room — الذاكرة المحلية (المرحلة 1: هيكل + 4 جداول)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Shizuku — عمليات النظام المتقدمة بدون روت
    // TODO(Phase 2): migrate to bindUserService, then move to 13.x+ (newProcess removal planned for API 14)
    // حكم كلود (28 نوفمبر 2026) بعد استشارة Gemini وQwen: التخفيض لـ 12.1.0 أفضل إصلاح للمرحلة 1.
    val shizukuVersion = "12.1.0"
    implementation("dev.rikka.shizuku:api:$shizukuVersion")
    implementation("dev.rikka.shizuku:provider:$shizukuVersion")

    // Coroutines — العمليات غير المتزامنة (ShizukuShell بيشتغل suspend)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
