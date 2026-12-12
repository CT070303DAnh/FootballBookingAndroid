// build.gradle.kts (Module :app)
// Kotlin DSL version — tương thích với project đang có
import java.util.Properties
import java.io.FileInputStream

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")  // Firebase plugin
}

android {
    namespace = "com.example.footballbooking"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.footballbooking"
        minSdk = 24         // Android 7.0+
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Đọc API Key từ local.properties (an toàn, không commit lên Git)
        val localProps = Properties()
        val localPropsFile = rootProject.file("local.properties")
        if (localPropsFile.exists()) {
            localProps.load(FileInputStream(localPropsFile))
        }

        val openWeatherKey: String = localProps.getProperty("OPENWEATHER_API_KEY")
            ?: (project.findProperty("OPENWEATHER_API_KEY") as String? ?: "")
        val mapsApiKey: String = localProps.getProperty("GOOGLE_MAPS_API_KEY")
            ?: (project.findProperty("GOOGLE_MAPS_API_KEY") as String? ?: "")
        val backendBaseUrl: String = localProps.getProperty("BACKEND_BASE_URL")
            ?: (project.findProperty("BACKEND_BASE_URL") as String?
                ?: "http://10.0.2.2:8000/")
        buildConfigField("String", "OPENWEATHER_API_KEY", "\"$openWeatherKey\"")
        val paymentBaseUrl = localProps.getProperty("PAYMENT_BASE_URL")
            ?: (project.findProperty("PAYMENT_BASE_URL") as String? ?: backendBaseUrl)
        val recaptchaSiteKey: String = localProps.getProperty("RECAPTCHA_ANDROID_SITE_KEY")
            ?: (project.findProperty("RECAPTCHA_ANDROID_SITE_KEY") as String? ?: "")

        val isReleaseTask = gradle.startParameter.taskNames.any {
            it.contains("release", ignoreCase = true)
        }
        if (isReleaseTask) {
            require(openWeatherKey.isNotBlank()) {
                "OPENWEATHER_API_KEY is required for release builds"
            }
            require(mapsApiKey.isNotBlank()) {
                "GOOGLE_MAPS_API_KEY is required for release builds"
            }
            require(backendBaseUrl.startsWith("https://")) {
                "BACKEND_BASE_URL must use HTTPS for release builds"
            }
            require(paymentBaseUrl.startsWith("https://")) {
                "PAYMENT_BASE_URL must use HTTPS for release builds"
            }
            require(recaptchaSiteKey.isNotBlank()) {
                "RECAPTCHA_ANDROID_SITE_KEY is required for release builds"
            }
        }
        buildConfigField("String", "PAYMENT_BASE_URL", "\"$paymentBaseUrl\"")
        buildConfigField("String", "RECAPTCHA_SITE_KEY", "\"$recaptchaSiteKey\"")
        // Inject Maps API Key vào AndroidManifest
        manifestPlaceholders["GOOGLE_MAPS_API_KEY"] = mapsApiKey
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            // AGP >= 9.0: bật shrinkResources là R8 dùng "optimized resource shrinking"
            // (gộp thu gọn resource vào pipeline tối ưu code — mới từ AGP 8.12/9.0, 2025).
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // BẬT ViewBinding — bắt buộc
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    testOptions {
        unitTests.all {
            // gradlew :app:testDebugUnitTest -Pbenchmark → bật micro-benchmark
            if (project.hasProperty("benchmark")) {
                it.systemProperty("benchmark", "true")
                it.outputs.upToDateWhen { false }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // ==================== ANDROID CORE ====================
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.constraintlayout)
    implementation(libs.activity.ktx)
    // Baseline Profile Installer — nạp trước hồ sơ AOT cho ART khi khởi động ứng dụng
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    // ==================== LIFECYCLE (ViewModel + LiveData) ====================
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.3")
    implementation("androidx.lifecycle:lifecycle-livedata:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime:2.8.3")

    // Navigation Component
    implementation("androidx.navigation:navigation-fragment:2.8.0")
    implementation("androidx.navigation:navigation-ui:2.8.0")

    // ==================== FIREBASE BOM ====================
    // BOM tự quản lý version tương thích cho tất cả Firebase SDK
    implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-storage")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.firebase:firebase-analytics")

    // ==================== GOOGLE MAPS, LOCATION & reCAPTCHA (3.5) ====================
    implementation("com.google.android.gms:play-services-maps:19.0.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("com.google.android.recaptcha:recaptcha:18.9.4")

    // ==================== NETWORKING (Retrofit + OkHttp) ====================
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // ==================== IMAGE LOADING ====================
    implementation("com.github.bumptech.glide:glide:4.16.0")
    annotationProcessor("com.github.bumptech.glide:compiler:4.16.0")

    // ==================== CHART (Admin thống kê) ====================
    implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")

    // ==================== UI UTILITIES ====================
    implementation("de.hdodenhof:circleimageview:3.1.0")      // Avatar tròn
    implementation("com.facebook.shimmer:shimmer:0.5.0")       // Skeleton loading
    implementation("com.airbnb.android:lottie:6.4.0")          // Lottie animation
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")

    // ==================== TESTING ====================
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
