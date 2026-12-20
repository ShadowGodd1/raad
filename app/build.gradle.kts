import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.adnan.akos"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.adnan.akos"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        resourceConfigurations += listOf("en")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing credentials come from environment variables first, then from an untracked
    // keystore.properties file in the project root (see keystore.properties.example). No passwords
    // or keys are stored in this repository.
    val keystorePropsFile = rootProject.file("keystore.properties")
    val keystoreProps = Properties().apply {
        if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
    }
    fun signingValue(env: String, key: String, fallback: String = ""): String =
        System.getenv(env)?.takeIf { it.isNotBlank() } ?: keystoreProps.getProperty(key)?.takeIf { it.isNotBlank() } ?: fallback

    signingConfigs {
        create("release") {
            storeFile = signingValue("AKOS_KEYSTORE_PATH", "storeFile").takeIf { it.isNotBlank() }?.let { rootProject.file(it) }
                ?: rootProject.file("keystore/akos-release.jks")
            storePassword = signingValue("AKOS_STORE_PASSWORD", "storePassword")
            keyAlias = signingValue("AKOS_KEY_ALIAS", "keyAlias", "akos")
            keyPassword = signingValue("AKOS_KEY_PASSWORD", "keyPassword")
        }
    }

    val releaseRequested = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
    if (releaseRequested && (signingConfigs.getByName("release").storePassword.isNullOrBlank() || signingConfigs.getByName("release").keyPassword.isNullOrBlank())) {
        throw GradleException(
            "Release signing is not configured. Set AKOS_STORE_PASSWORD and AKOS_KEY_PASSWORD (and optionally AKOS_KEY_ALIAS, AKOS_KEYSTORE_PATH), " +
                "or copy keystore.properties.example to keystore.properties and fill it in. See docs/RELEASE.md."
        )
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES", "META-INF/INDEX.LIST")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-process:2.9.4")
    implementation("androidx.datastore:datastore-preferences:1.2.1")
    implementation("androidx.work:work-runtime-ktx:2.10.5")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("net.zetetic:sqlcipher-android:4.22.0")
    implementation("androidx.sqlite:sqlite:2.7.0")
    implementation("com.batoulapps.adhan:adhan:1.2.1")
    implementation("org.bouncycastle:bcprov-jdk18on:1.83")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.10.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    // Compose ui-test 1.9.x brings Espresso 3.5.0 transitively, whose InputManager.getInstance reflection fails on API 36.
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
}
