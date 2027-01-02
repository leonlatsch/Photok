import com.android.sdklib.AndroidVersion.VersionCodes

plugins {
    id("com.android.application")
    id("com.jaredsburrows.license")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21"
}

val isReleaseBuildInvocation: Boolean = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }

val appVersionName: String by project
val appVersionCode: String by project

apply(plugin = "com.android.legacy-kapt")
apply(plugin = "dagger.hilt.android.plugin")

android {
    compileSdk {
        version = release(VersionCodes.CINNAMON_BUN) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "dev.leonlatsch.photok"
        minSdk = VersionCodes.P
        targetSdk = VersionCodes.CINNAMON_BUN

        versionCode = appVersionCode.toInt()
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        base {
            archivesName = "photok-$versionName"
        }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("play") {
            isDefault = true
            dimension = "distribution"
            buildConfigField("Boolean", "PLAY", "true")

            if (!isReleaseBuildInvocation) {
                versionNameSuffix = "-play-debug"
            }
        }

        create("foss") {
            dimension = "distribution"
            buildConfigField("Boolean", "PLAY", "false")

            if (!isReleaseBuildInvocation) {
                versionNameSuffix = "-foss-debug"
            }
        }
    }

    buildTypes {
        getByName("debug") {
            isDebuggable = true
        }

        getByName("release") {
            isMinifyEnabled = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        dataBinding = true
        compose = true
        buildConfig = true
    }

    androidResources {
        generateLocaleConfig = true
    }

    dependenciesInfo {
        // Disables dependency metadata when building APKs (for IzzyOnDroid/F-Droid)
        includeInApk = false
        // Keep when building Android App Bundles (for Google Play)
        includeInBundle = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    lint {
        lintConfig = file("$rootDir/gradle/lint.xml")
        baseline = file("$rootDir/gradle/lint-baseline.xml")
    }
    namespace = "dev.leonlatsch.photok"
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

licenseReport {
    generateCsvReport = false
    generateHtmlReport = true
    generateJsonReport = false
    generateTextReport = false

    copyHtmlReportToAssets = true

    useVariantSpecificAssetDirs = true
}

fun DependencyHandler.playImplementation(dependencyNotation: Any) {
    add("playImplementation", dependencyNotation)
}

fun DependencyHandler.fossImplementation(dependencyNotation: Any) {
    add("fossImplementation", dependencyNotation)
}

dependencies {
    // Architectural Components
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")

    // Fragment
    implementation("androidx.fragment:fragment-ktx:1.9.1")
    implementation("androidx.lifecycle:lifecycle-extensions:2.2.0")

    // Room
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-paging:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // Kotlin Extensions and Coroutines support for Room
    implementation("androidx.room:room-ktx:2.8.5")

    // ViewPager2
    implementation("androidx.viewpager2:viewpager2:1.1.0")

    // Material Components (legacy BottomSheetDialogFragment + XML themes)
    implementation("com.google.android.material:material:1.14.0")

    // DocumentFile
    implementation("androidx.documentfile:documentfile:1.1.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // Coroutine Lifecycle Scopes
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")

    // Navigation 3
    implementation("androidx.navigation3:navigation3-ui:1.2.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-navigation3:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.13.0")

    // Timber Logging
    implementation("com.jakewharton.timber:timber:5.0.1")

    // Dagger Core
    implementation("com.google.dagger:dagger:2.60.1")
    ksp("com.google.dagger:dagger-compiler:2.60.1")

    // Dagger - Hilt
    implementation("com.google.dagger:hilt-android:2.60.1")
    ksp("com.google.dagger:hilt-android-compiler:2.60.1")
    implementation("androidx.hilt:hilt-navigation-compose:1.4.0")

    ksp("androidx.hilt:hilt-compiler:1.4.0")
    // Hilt can't read Kotlin 2.5 metadata yet. Remove once it ships kotlin-metadata-jvm 2.5+.
    ksp("org.jetbrains.kotlin:kotlin-metadata-jvm:2.5.0")

    // Activity KTX for viewModels()
    implementation("androidx.activity:activity-ktx:1.12.4")

    // Compose
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose")

    // ZXing - QR code generation and scanning
    implementation("com.google.zxing:core:3.5.4")

    // CameraX - camera access for QR scanning
    val cameraXVersion = "1.7.0"
    implementation("androidx.camera:camera-core:$cameraXVersion")
    implementation("androidx.camera:camera-camera2:$cameraXVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraXVersion")
    implementation("androidx.camera:camera-view:$cameraXVersion")

    // jBCrypt for Password Hashing
    implementation("org.mindrot", "jbcrypt", "0.4")

    // zxcvbn4j - password strength estimation
    implementation("com.nulab-inc:zxcvbn:1.9.0")

    // Gson
    implementation("com.google.code.gson", "gson", "2.13.2")

    // Androidx ExifInterface
    implementation("androidx.exifinterface", "exifinterface", "1.4.2")

    // Telephoto
    implementation("me.saket.telephoto:zoomable-image-coil:0.19.0")

    // Coil
    val coilVersion = "2.7.0"
    implementation("io.coil-kt:coil-compose:$coilVersion")
    implementation("io.coil-kt:coil-gif:$coilVersion")
    implementation("io.coil-kt:coil-video:$coilVersion")

    // Exoplayer
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("androidx.media3:media3-ui-compose:1.11.1")
    implementation("androidx.media3:media3-ui-compose-material3:1.11.1")

    implementation(fileTree("libs").matching {
        include("*.jar")
    })
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.2")
    implementation("androidx.activity:activity:1.12.4")

    // Biometric
    implementation("androidx.biometric:biometric:1.1.0")

    testImplementation("junit:junit:4.13.2")
    // 4.15.1+ required: it ships ASM 9.8, which can read the Java 25 bytecode of the JBR
    // that Android Studio runs the test JVM on. 4.14.1 fails with "class file major version 69".
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.mockk:mockk:1.14.13")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testImplementation("com.google.dagger:hilt-android-testing:2.60.1")
    kspTest("com.google.dagger:hilt-android-compiler:2.60.1")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")

    // Play Review
    playImplementation("com.google.android.play:review:2.0.2")
    playImplementation("com.google.android.play:review-ktx:2.0.2")

    // Core shared module
    implementation(project(":core"))

    // Pro features (private submodule — only included when present)
    if (findProject(":pro") != null) {
        add("playImplementation", project(":pro"))
    }
}
