plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.greyinc.counter"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.greyinc.counter"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // AdMob App ID manifest placeholder (TEST değeri; canlıda kendi ID'n ile değiştir)
        manifestPlaceholders += mapOf(
            "ADMOB_APP_ID" to "ca-app-pub-3940256099942544~3347511713"
        )

        // Kodda BuildConfig.ADS_ENABLED vb.
        buildConfigField("Boolean", "ADS_ENABLED", "true")
        buildConfigField("String", "IAP_REMOVE_ADS_PRODUCT_ID", "\"remove_ads\"")

        // 📦 Uygulama tek dil: Türkçe (indirme boyutu ciddi azalır)
        resourceConfigurations.addAll(listOf("tr"))
    }

    buildTypes {
        release {
            // 🧹 Kod + kaynak küçültme
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            manifestPlaceholders["ADMOB_APP_ID"] =
                "ca-app-pub-3940256099942544~3347511713"
            // Debug’ta shrink kapalı kalsın (derleme hızı)
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
        // buildConfigField için gerekli
        buildConfig = true
    }

    packaging {
        resources {
            // Daha agresif temizleme (lisans/metaveri)
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/*.kotlin_module"
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    // 💡 Preview araçları release’e girmesin:
    // implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.fragment.ktx)

    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")

    // Google Mobile Ads — LITE (daha küçük)
    implementation("com.google.android.gms:play-services-ads-lite:23.3.0")

    // Billing
    implementation("com.android.billingclient:billing-ktx:7.0.0")

    implementation(libs.androidx.lifecycle.process)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.glance.appwidget)
    implementation(libs.datastore.preferences)
    implementation(libs.play.services.maps)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)

    // 🔧 Preview/Tooling yalnızca debug’ta
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    debugImplementation(libs.androidx.ui.tooling.preview)
}
