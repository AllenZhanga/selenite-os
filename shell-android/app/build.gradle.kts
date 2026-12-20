plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "os.selenite.shell"
    compileSdk = 35

    defaultConfig {
        applicationId = "os.selenite.shell"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        setProperty("archivesBaseName", "SeleniteShell-v$versionName")
    }

    flavorDimensions += "driver"
    productFlavors {
        create("rootless") {
            dimension = "driver"
            buildConfigField("String", "DRIVER_MODE", "\"rootless\"")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
        debug {
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":core:os-driver-api"))
    implementation(project(":core:safety-zones"))
    implementation(project(":core:local-memory"))
    implementation(project(":core:ai-brain"))
    implementation(project(":shell-android:driver-rootless"))
    implementation(project(":shell-android:overlay-capsule"))
    implementation(project(":shell-android:launcher-ui"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
}
