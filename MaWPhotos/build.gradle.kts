import com.android.build.api.dsl.ApkSigningConfig
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.spotless)
}

android {
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    namespace = "us.mikeandwan.photos"

    defaultConfig {
        manifestPlaceholders += mapOf(
            "auth0Domain" to "@string/auth0_domain",
            "auth0Scheme" to "@string/auth0_scheme",
        )
        applicationId = "us.mikeandwan.pictures"
        // maw-media serves avif to every client, and below api 31 it cannot be decoded.  that is
        // accepted (decided 2026-08-24): images fall back to their placeholder / error painter
        // instead.  don't raise this or add an avif decoder dependency to fix it - the slice of
        // devices is small and neither cost is worth it.  shares convert to jpeg on their own
        // (FileStorageRepository.saveMediaToShare).
        minSdk = 26
        targetSdk = 37
        versionCode = 112
        versionName = "9.17"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // https://developer.android.com/training/data-storage/room/migrating-db-versions#kotlin_2
    sourceSets {
        // Adds exported schema location as test app assets.
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }

    signingConfigs {
        // The release keystore is described in the developer's own ~/.gradle/gradle.properties,
        // which is deliberately not in the repository.  Where that file is absent - CI, or a fresh
        // clone - the config is left unpopulated rather than failing configuration, so everything
        // that does not actually sign a release (check, the tests, the debug variants) still runs.
        // Signing a release without it fails at signing time, where the message names the problem.
        val keystoreFile = File(System.getProperty("user.home"), ".gradle/gradle.properties")
        val keystoreProperties = Properties().apply {
            if (keystoreFile.isFile) {
                keystoreFile.inputStream().use { load(it) }
            }
        }

        create("release") {
            val releaseStoreFile = keystoreProperties["RELEASE_STORE_FILE"] as String?

            if (releaseStoreFile != null) {
                storeFile = file(releaseStoreFile)
                storePassword = keystoreProperties["RELEASE_STORE_PASSWORD"] as String?
                keyAlias = keystoreProperties["RELEASE_KEY_ALIAS"] as String?
                keyPassword = keystoreProperties["RELEASE_KEY_PASSWORD"] as String?
            }
        }
    }

    flavorDimensions += "dev_or_prod"

    productFlavors {
        create("development") {
            dimension = "dev_or_prod"
        }

        create("production") {
            dimension = "dev_or_prod"
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
        }
        release {
            isDebuggable = false
            isShrinkResources = true
            isMinifyEnabled = true
            signingConfig = signingConfigs["release"]

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-maw.pro",
            )

            // run manually for now - before running, ensure there is an authenticated session
            // baselineProfile.automaticGenerationDuringBuild = true
        }
    }
}

kotlin {
    jvmToolchain(17)
}

room {
    schemaDirectory("$projectDir/schemas")
}

// The androidx.baselineprofile plugin derives the `benchmarkRelease` and `nonMinifiedRelease`
// build types from `release`, so they inherit the release signing config. Re-sign ONLY the
// development flavor's baseline-profile variants with the debug key: this lets a developer log in
// to a debug build and have generation install over it as a same-signature update, preserving the
// stored Auth0 session. Production baseline-profile builds keep the release signing so they remain
// install-compatible with the shipped release app instead of colliding with it (which would fail
// with INSTALL_FAILED_UPDATE_INCOMPATIBLE).
androidComponents {
    lateinit var debugSigning: ApkSigningConfig
    finalizeDsl { ext ->
        debugSigning = ext.signingConfigs.getByName("debug")
    }
    onVariants { variant ->
        val isBaselineBuildType =
            variant.buildType == "nonMinifiedRelease" || variant.buildType == "benchmarkRelease"
        if (variant.flavorName == "development" && isBaselineBuildType) {
            variant.signingConfig.from(debugSigning)
        }
    }
}

// Force kotlin-metadata-jvm to match the Kotlin version so Hilt's bundled (older) version
// doesn't reject the metadata format produced by the current Kotlin compiler.
configurations.all {
    resolutionStrategy {
        force("org.jetbrains.kotlin:kotlin-metadata-jvm:${libs.versions.kotlin.get()}")
    }
}

dependencies {
    implementation(libs.androidx.profileinstaller)

    baselineProfile(project(":baselineprofile"))

    implementation(libs.jetbrains.coroutines.android)
    implementation(libs.jetbrains.kotlinx.serialization.json)
    implementation(libs.jetbrains.kotlinx.datetime)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.compose.material)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.work)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.okhttp)
    implementation(libs.androidx.media3.ui.compose)
    implementation(libs.androidx.media3.ui.compose.material3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.room)
    implementation(libs.androidx.work)

    ksp(libs.androidx.hilt.compiler)
    ksp(libs.androidx.room.compiler)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // watches debug builds for activities, view models and views that outlive their lifecycle, and
    // installs itself when the app starts - there is nothing to call
    debugImplementation(libs.leakcanary)

    implementation(libs.google.hilt)
    ksp(libs.google.hilt.android.compiler)

    implementation(libs.auth0)
    implementation(libs.coil)
    implementation(libs.coil.okhttp)
    implementation(libs.flowext)
    implementation(libs.markdown)
    implementation(libs.markdown.material)
    implementation(platform(libs.okhttp.bom))
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.timber)
    implementation(libs.zoomable)

    testImplementation(libs.junit)
    testImplementation(libs.google.hilt.testing)
    testImplementation(libs.mockk)
    testImplementation(libs.jetbrains.coroutines.test)
    testImplementation(libs.turbine)

    // compose-specific checks (modifier usage, state hoisting, naming...) run as part of lint
    lintChecks(libs.compose.lint.checks)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(platform(libs.androidx.compose.bom))
}

hilt {
    enableAggregatingTask = true
}

spotless {
    kotlin {
        target("src/**/*.kt")
        trimTrailingWhitespace()
        leadingTabsToSpaces(4)
        endWithNewline()
    }

    kotlinGradle {
        target("*.gradle.kts")
        trimTrailingWhitespace()
        endWithNewline()
    }

    format("xml") {
        target("src/**/*.xml")
        trimTrailingWhitespace()
        leadingTabsToSpaces(4)
        endWithNewline()
    }

    format("misc") {
        target("*.md", ".gitignore")
        trimTrailingWhitespace()
        endWithNewline()
    }
}
