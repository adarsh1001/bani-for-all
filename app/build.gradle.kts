import com.android.build.api.artifact.SingleArtifact

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "app.baniforall"
    // The SDK we compile against. Compose needs 37.1+; 37.2 is the newest stable.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.baniforall"
        minSdk = 31 // Android 12: Material You dynamic color is always available
        targetSdk = 37
        versionCode = 40
        versionName = "0.1.39"

        // The Shabad OS commit the bundled gurbani is built from, for the About
        // screen. The data pipeline builds from this same pin.
        val shabadOsLock = groovy.json.JsonSlurper()
            .parse(rootProject.file("tools/build-db/shabados.lock.json")) as Map<*, *>
        buildConfigField("String", "SHABAD_OS_COMMIT", "\"${shabadOsLock["commit"]}\"")
        buildConfigField("String", "SHABAD_OS_DATE", "\"${shabadOsLock["date"]}\"")
    }

    // Release signing. The key and its passwords live outside the repository, in
    // ~/.gradle/gradle.properties (baniforall.storeFile, .storePassword,
    // .keyAlias, .keyPassword). Without them, release builds fall back to the
    // debug key, so anyone can still build and test the project.
    val releaseStoreFile = providers.gradleProperty("baniforall.storeFile").orNull
    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = providers.gradleProperty("baniforall.storePassword").get()
                keyAlias = providers.gradleProperty("baniforall.keyAlias").get()
                keyPassword = providers.gradleProperty("baniforall.keyPassword").get()
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true // version and data pin, shown on the About screen
    }

    // Feature tests (app/src/test) run on the computer under Robolectric, no
    // phone or emulator: ./gradlew testDebugUnitTest. They read the app's
    // resources and assets, and the exported user.db schemas (for the
    // migration tests). Robolectric only sees the tested app's own assets,
    // so the schemas go into the debug build's assets (a few KB of JSON);
    // the release APK never has them.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    sourceSets {
        getByName("debug").assets.directories.add("$projectDir/schemas")
    }
}

room {
    // Room writes the database schema here as JSON. The data pipeline in
    // tools/build-db reads it, so the bundled database matches exactly.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.sqlite.bundled)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.core)
    // Installs the performance profiles that Compose ships with, so the app runs
    // pre-compiled code from the first launch, even when not installed from Play.
    implementation(libs.androidx.profileinstaller)
    ksp(libs.androidx.room.compiler)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

// ---------------------------------------------------------------------------
// Offline guarantee: fail the build if any network permission ends up in the
// merged manifest. A library could add one, and it would otherwise be merged in
// without anyone noticing.
// ---------------------------------------------------------------------------
abstract class CheckNoNetworkPermission : DefaultTask() {
    @get:InputFile
    abstract val mergedManifest: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val manifest = mergedManifest.get().asFile.readText()
        val forbidden = listOf(
            "android.permission.INTERNET",
            "android.permission.ACCESS_NETWORK_STATE",
            "android.permission.ACCESS_WIFI_STATE",
        )
        val found = forbidden.filter { "\"$it\"" in manifest }
        if (found.isNotEmpty()) {
            throw GradleException(
                "Network permission(s) found in the merged manifest: $found. " +
                    "Bani For All must stay fully offline. Remove them with " +
                    "tools:node=\"remove\" in AndroidManifest.xml."
            )
        }
        report.get().asFile.writeText("No network permissions.\n")
    }
}

androidComponents {
    onVariants { variant ->
        val suffix = variant.name.replaceFirstChar { it.uppercase() }
        val check = tasks.register<CheckNoNetworkPermission>("check${suffix}NoNetwork") {
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            report.set(layout.buildDirectory.file("reports/no-network/${variant.name}.txt"))
        }
        tasks.matching { it.name in setOf("assemble$suffix", "install$suffix", "bundle$suffix") }
            .configureEach { dependsOn(check) }
    }
}
