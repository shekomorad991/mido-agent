plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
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
        versionCode = 2
        versionName = "0.2.0"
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

    // توقيع نسخة الإصدار (المرحلة 3 — قناة الوكلاء):
    // المفاتيح بتيجي من متغيرات بيئة CI بس (GitHub Secrets) — عمرها ما
    // تتحط في الكود ده ولا في gradle.properties. من غير المتغيرات دي
    // التوقيع بيفضل توقيع التطوير الافتراضي، والبناء مبيفشلش.
    signingConfigs {
        create("release") {
            System.getenv("RELEASE_KEYSTORE_PATH")?.let { path ->
                storeFile = file(path)
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // وقّع بمفتاح الإصدار بس لو متغيرات البيئة موجودة (تشغيل الإصدار في CI).
            if (System.getenv("RELEASE_KEYSTORE_PATH") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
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
    ksp("androidx.room:room-compiler:2.8.5")

    // Shizuku — عمليات النظام المتقدمة بدون روت
    // TODO(Phase 2): migrate to bindUserService, then move to 13.x+ (newProcess removal planned for API 14)
    // حكم كلود (28 نوفمبر 2026) بعد استشارة Gemini وQwen: التخفيض لـ 12.1.0 أفضل إصلاح للمرحلة 1.
    val shizukuVersion = "12.1.0"
    implementation("dev.rikka.shizuku:api:$shizukuVersion")
    implementation("dev.rikka.shizuku:provider:$shizukuVersion")

    // Coroutines — العمليات غير المتزامنة (ShizukuShell بيشتغل suspend)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // قناة الوكلاء (المرحلة 3) — Ktor CIO 2.3.12: سيرفر HTTP محلي على
    // التليفون، بيربط على IP خاص بس (Tailscale/WireGuard)، وبيخدم أوامر
    // الكمبيوتر والوكلاء بصلاحيات قراءة/كتابة وموافقة على التليفون.
    implementation("io.ktor:ktor-server-core:2.3.12")
    implementation("io.ktor:ktor-server-cio:2.3.12")
    implementation("io.ktor:ktor-server-auth:2.3.12")
    implementation("io.ktor:ktor-server-content-negotiation:2.3.12")
    implementation("io.ktor:ktor-serialization-kotlinx-json:2.3.12")
    implementation("io.ktor:ktor-server-status-pages:2.3.12")
    implementation("org.slf4j:slf4j-android:1.7.36")
}
