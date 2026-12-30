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
        // Android refuse de revenir à un numéro plus petit : celui du build sur GitHub monte tout seul
        versionCode = 1000 + (providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toInt() ?: 0)
        versionName = "0.89.0"
        // Le nom vu dans Android ; celui écrit dans les écrans reste app_name
        manifestPlaceholders["label"] = "@string/app_name"
    }

    signingConfigs {
        // Clé de développement partagée, sans valeur : chaque build s'installe par-dessus le précédent. La clé de publication n'est jamais dans le dépôt.
        getByName("debug") { storeFile = file("debug.keystore") }
        // Clé de publication, fournie par les secrets du dépôt GitHub (docs/releasing.md)
        providers.environmentVariable("RELEASE_KEYSTORE_FILE").orNull?.let { path ->
            create("release") {
                storeFile = file(path)
                storePassword = providers.environmentVariable("RELEASE_PASSWORD").get()
                keyAlias = "synckai"
                keyPassword = storePassword
            }
        }
    }

    buildTypes {
        debug {
            // Cohabite avec le prototype et avec la version publiée, sous un autre nom
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            manifestPlaceholders["label"] = "SyncKai Test"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    // Lint l'exige avec un choix de langue dans l'application, même sans bundle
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

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
}
