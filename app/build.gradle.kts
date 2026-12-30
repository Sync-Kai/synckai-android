plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "app.synckai.android"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "app.synckai.android"
        minSdk = 29
        targetSdk = 36
        // Google Play refuse deux fois le même numéro : celui du build sur GitHub monte tout seul
        versionCode = 1000 + (providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toInt() ?: 0)
        versionName = "0.88.1"
        // Le nom vu dans Android ; celui écrit dans les écrans reste app_name
        manifestPlaceholders["label"] = "@string/app_name"
    }

    signingConfigs {
        // Clé de développement partagée, sans valeur : chaque build s'installe par-dessus le précédent. La clé de publication n'est jamais dans le dépôt.
        getByName("debug") { storeFile = file("debug.keystore") }
        // Clé d'envoi vers Google Play, fournie par les secrets du dépôt GitHub (docs/play-testing.md)
        providers.environmentVariable("UPLOAD_KEYSTORE_FILE").orNull?.let { path ->
            create("upload") {
                storeFile = file(path)
                storePassword = providers.environmentVariable("UPLOAD_PASSWORD").get()
                keyAlias = "upload"
                keyPassword = storePassword
            }
        }
    }

    buildTypes {
        debug {
            // Cohabite avec le prototype et avec la version de Google Play, sous un autre nom
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            manifestPlaceholders["label"] = "SyncKai Test"
        }
        release {
            signingConfig = signingConfigs.findByName("upload")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Android 13 et plus : la langue de SyncKai se choisit aussi dans les réglages du téléphone
    androidResources { generateLocaleConfig = true }
    // Google Play n'installerait que la langue du téléphone, sans celle choisie dans SyncKai
    bundle { language { enableSplit = false } }

    lint {
        warningsAsErrors = true
        // Les versions sont relevées volontairement, pas parce qu'une nouvelle est sortie
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
        // « Prime Video » en portugais et « seit dem 3. Dez. » en allemand passent pour des fautes
        disable += "Typos"
    }

    testOptions.unitTests.isIncludeAndroidResources = true
    // Le journal de GitHub dit pourquoi un test échoue, sans télécharger le rapport
    testOptions.unitTests.all { it.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL } }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.mlkit.translate)
    implementation(libs.play.update)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
}
