import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
    arg("room.expandProjection", "true")
}

android {
    // Keep the in-app language selector available without downloading language packs.
    bundle {
        language {
            enableSplit = false
        }
    }
    namespace = "com.pixelpals.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.pixelpals.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 66
        versionName = "2.7.31"
        // Care scenes are a shipped feature in every build variant: an
        // ordinary release must never silently lose the care animations
        // (regression in 2.6.0, built without the old candidate flag).
        buildConfigField("boolean", "CARE_SCENES_ENABLED", "true")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // AdMob: IDs de PRUEBA de Google por defecto. Para ads reales define
        // (por orden de prioridad) pixelpals.admob.appId/bannerId/appOpenId
        // en gradle.properties o las variables de entorno correspondientes.
        val configuredAdMobAppId = (project.findProperty("pixelpals.admob.appId") as String?)
            ?: System.getenv("PIXELPALS_ADMOB_APP_ID")
        val configuredAdMobBannerId = (project.findProperty("pixelpals.admob.bannerId") as String?)
            ?: System.getenv("PIXELPALS_ADMOB_BANNER_ID")
        val configuredAdMobAppOpenId =
            (project.findProperty("pixelpals.admob.appOpenId") as String?)
                ?: System.getenv("PIXELPALS_ADMOB_APP_OPEN_ID")
        val adMobAppId = configuredAdMobAppId
            ?: "ca-app-pub-3940256099942544~3347511713"
        val adMobBannerId = configuredAdMobBannerId
            ?: "ca-app-pub-3940256099942544/9214589741"
        val adMobAppOpenId = configuredAdMobAppOpenId
            ?: "ca-app-pub-3940256099942544/9257395921"
        val bannerAdsConfigured = !configuredAdMobAppId.isNullOrBlank() &&
            !configuredAdMobBannerId.isNullOrBlank()
        val appOpenAdsConfigured = !configuredAdMobAppId.isNullOrBlank() &&
            !configuredAdMobAppOpenId.isNullOrBlank()
        val adMobConfigured = bannerAdsConfigured || appOpenAdsConfigured
        val umpTestDeviceId = (project.findProperty("pixelpals.ump.testDeviceId") as String?)
            ?: System.getenv("PIXELPALS_UMP_TEST_DEVICE_ID")
            ?: ""
        val umpDebugEea = (project.findProperty("pixelpals.ump.debugEea") as String?)
            ?.toBooleanStrictOrNull()
            ?: System.getenv("PIXELPALS_UMP_DEBUG_EEA")?.toBooleanStrictOrNull()
            ?: false
        val escapedUmpTestDeviceId = umpTestDeviceId
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        manifestPlaceholders["adMobAppId"] = adMobAppId
        buildConfigField("String", "ADMOB_BANNER_AD_UNIT_ID", "\"$adMobBannerId\"")
        buildConfigField("String", "ADMOB_APP_OPEN_AD_UNIT_ID", "\"$adMobAppOpenId\"")
        buildConfigField("boolean", "BANNER_ADS_ENABLED", bannerAdsConfigured.toString())
        buildConfigField(
            "boolean",
            "APP_OPEN_ADS_ENABLED",
            appOpenAdsConfigured.toString(),
        )
        buildConfigField("boolean", "ADS_ENABLED", if (adMobConfigured) "true" else "false")
        buildConfigField("String", "UMP_TEST_DEVICE_ID", "\"$escapedUmpTestDeviceId\"")
        buildConfigField("boolean", "UMP_DEBUG_EEA", umpDebugEea.toString())

        // Google Play Billing: firma de cada recibo verificada en local con la clave pública
        // RSA de Play Console. Si falta, la tienda falla cerrada (no vende ni restaura).
        // La clave pública no es secreta; se configura sin cabeceras PEM.
        val configuredPlayPublicKey = (project.findProperty("pixelpals.play.publicKey") as String?)?.takeIf { it.isNotBlank() }
            ?: System.getenv("PIXELPALS_PLAY_PUBLIC_KEY")
            ?: ""
        val normalizedPlayPublicKey = configuredPlayPublicKey
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace(Regex("\\s+"), "")
        // Match PurchaseSignatureVerifier. Never emit a malformed value into generated sources.
        val playIssue = when {
            normalizedPlayPublicKey.isEmpty() -> "Missing Play public key in the current Gradle environment."
            runCatching {
                val encoded = Base64.getDecoder().decode(normalizedPlayPublicKey)
                KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(encoded))
            }.isFailure -> "Invalid Play public key. Expected Base64 X.509 RSA."
            else -> null
        }
        val playKey = if (playIssue == null) normalizedPlayPublicKey else ""
        buildConfigField("String", "PLAY_BILLING_PUBLIC_KEY", "\"$playKey\"")
        if (playIssue != null && gradle.startParameter.taskNames.any { it.contains("Release", true) }) {
            logger.warn("$playIssue Release purchases will fail closed. See tools/release/README.md")
        }
        tasks.register("checkPlayBillingRelease") {
            group = "verification"
            description = "Check that the configured Play public key can be used to verify receipts."
            doLast { if (playIssue != null) error(playIssue) }
        }
    }

    signingConfigs {
        create("release") {
            val ksFile = System.getenv("PIXELPALS_KEYSTORE_FILE")
                ?: project.findProperty("pixelpals.ks.file") as String?
            if (!ksFile.isNullOrBlank()) {
                storeFile = file(ksFile)
                storePassword = System.getenv("PIXELPALS_KEYSTORE_PASSWORD")
                    ?: project.findProperty("pixelpals.ks.password") as String?
                keyAlias = System.getenv("PIXELPALS_KEYSTORE_ALIAS")
                    ?: project.findProperty("pixelpals.ks.alias") as String?
                keyPassword = System.getenv("PIXELPALS_KEY_PASSWORD")
                    ?: project.findProperty("pixelpals.key.password") as String?
            }
        }
    }

    // Growth/evolution now ships with complete baby packs for all 12 pets.
    // Both build types enable it by default; pass -Ppixelpals.growth=false to
    // exercise the disabled path or -Ppixelpals.growth=true explicitly.
    val growthFeatureRequested: Boolean? = (project.findProperty("pixelpals.growth") as String?)
        ?.toBooleanStrictOrNull()

    buildTypes {
        debug {
            buildConfigField("boolean", "GROWTH_EVOLUTION_ENABLED", (growthFeatureRequested ?: true).toString())
            buildConfigField("boolean", "CARE_SCENES_ENABLED", "true")
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            val instrumentationBuildRequested = gradle.startParameter.taskNames.any { taskName ->
                taskName.contains("androidTest", ignoreCase = true) ||
                    taskName.contains("connected", ignoreCase = true)
            }
            val debugAppOpenEnabled =
                (project.findProperty("pixelpals.ads.debugAppOpen") as String?)
                    ?.toBooleanStrictOrNull()
                    ?: System.getenv("PIXELPALS_DEBUG_APP_OPEN")?.toBooleanStrictOrNull()
                    ?: !instrumentationBuildRequested
            // Google's sample rewarded unit. Never use live inventory in debug.
            listOf("COINS", "LOOK", "AURORA").forEach { kind ->
                buildConfigField("String", "REWARD_${kind}_ID", "\"ca-app-pub-3940256099942544/5224354917\"")
            }
            buildConfigField("boolean", "REWARDS_ENABLED", "true")
            // Los anuncios de prueba de Google funcionan sin cuenta AdMob.
            buildConfigField("boolean", "ADS_ENABLED", "true")
            buildConfigField("boolean", "BANNER_ADS_ENABLED", "true")
            // Las instalaciones debug muestran siempre la unidad de prueba. Solo
            // se desactiva automáticamente al construir pruebas instrumentadas.
            buildConfigField(
                "boolean",
                "APP_OPEN_ADS_ENABLED",
                debugAppOpenEnabled.toString(),
            )
            // Las pruebas instrumentadas no deben quedar cubiertas por el
            // formulario UMP (no determinista según geografía/red); en builds
            // debug normales y en release el flujo UMP sí se ejecuta.
            buildConfigField(
                "boolean",
                "UMP_FLOW_ENABLED",
                (!instrumentationBuildRequested).toString(),
            )
            buildConfigField(
                "String",
                "ADMOB_APP_OPEN_AD_UNIT_ID",
                "\"ca-app-pub-3940256099942544/9257395921\"",
            )
            // Debug siempre usa la unidad de prueba, aunque gradle.properties
            // configure IDs reales para release.
            buildConfigField(
                "String",
                "ADMOB_BANNER_AD_UNIT_ID",
                "\"ca-app-pub-3940256099942544/9214589741\"",
            )
        }
        release {
            buildConfigField("boolean", "GROWTH_EVOLUTION_ENABLED", (growthFeatureRequested ?: true).toString())
            // Same as debug: animated care scenes ship in production.
            buildConfigField("boolean", "CARE_SCENES_ENABLED", "true")
            buildConfigField("boolean", "UMP_FLOW_ENABLED", "true")
            isMinifyEnabled = true
            isShrinkResources = true
            // A Play-bound release must never be silently emitted unsigned.
            // Gradle fails the release task when the configured keystore is
            // missing or incomplete.
            signingConfig = signingConfigs.getByName("release")
            // Los IDs de producción NO se versionan. Se leen, por prioridad, de
            // gradle.properties, variables de entorno o release.local.properties
            // (ignorado por Git). Sin configuración, el build release usa el App ID
            // de PRUEBA de Google con anuncios desactivados (fail-closed).
            val releaseLocalProperties = Properties()
            rootProject.file("release.local.properties").takeIf { it.exists() }?.inputStream()?.use {
                releaseLocalProperties.load(it)
            }
            fun releaseAdsValue(property: String, environment: String): String? =
                (project.findProperty(property) as String?)?.takeIf { it.isNotBlank() }
                    ?: System.getenv(environment)?.takeIf { it.isNotBlank() }
                    ?: releaseLocalProperties.getProperty(property)?.takeIf { it.isNotBlank() }
            val releaseAdMobAppId: String? = releaseAdsValue("pixelpals.admob.appId", "PIXELPALS_ADMOB_APP_ID")
            val releaseAdMobAppOpenId: String? = releaseAdsValue("pixelpals.admob.appOpenId", "PIXELPALS_ADMOB_APP_OPEN_ID")
            val releaseAdMobBannerId: String? = releaseAdsValue("pixelpals.admob.bannerId", "PIXELPALS_ADMOB_BANNER_ID")
            val rewardsEnabled = releaseAdsValue("pixelpals.admob.rewardsEnabled", "PIXELPALS_ADMOB_REWARDS_ENABLED") == "true"
            val publisher = releaseAdMobAppId?.takeIf {
                it.matches(Regex("ca-app-pub-[0-9]{16}~[0-9]{10}")) && !it.startsWith("ca-app-pub-3940256099942544~")
            }?.substringBefore('~')
            val rewardIds = listOf("Coins", "Look", "Aurora").associateWith { kind ->
                releaseAdsValue("pixelpals.admob.reward${kind}Id", "PIXELPALS_ADMOB_REWARD_${kind.uppercase()}_ID")
            }
            fun unitIssue(id: String?): String? = when {
                publisher == null -> "Invalid or missing AdMob production app ID."
                id == null -> "Missing rewarded unit ID."
                !id.matches(Regex("ca-app-pub-[0-9]{16}/[0-9]{10}")) ||
                    id.substringBefore('/') != publisher -> "Invalid rewarded unit format or publisher."
                id == releaseAdMobAppOpenId || id == releaseAdMobBannerId ||
                    rewardIds.values.count { it == id } > 1 -> "Rewarded unit ID reused by another placement."
                else -> null
            }
            val validRewards = rewardIds.mapValues { (_, id) ->
                id?.takeIf { rewardsEnabled && unitIssue(it) == null }.orEmpty()
            }
            validRewards.forEach { (kind, id) ->
                buildConfigField("String", "REWARD_${kind.uppercase()}_ID", "\"${id}\"")
            }
            val offersEnabled = validRewards.values.any { it.isNotEmpty() }
            val coinIssues = listOfNotNull(
                unitIssue(rewardIds["Coins"]),
                if (!rewardsEnabled) "Rewarded ads are not enabled." else null,
            ).joinToString(" ")
            if (coinIssues.isNotEmpty() && gradle.startParameter.taskNames.any { it.contains("release", true) }) {
                logger.warn("Release coin video is disabled. $coinIssues See docs/monetizacion/RECOMPENSAS-ANDROID.md")
            }
            tasks.register("checkCoinVideoRelease") {
                group = "verification"
                description = "Verify release rewarded coins configuration without exposing ad identifiers."
                doLast { check(coinIssues.isEmpty()) { coinIssues } }
            }
            tasks.register("checkMonetizationRelease") {
                group = "verification"
                description = "Check the release settings for Play Billing and rewarded coins."
                dependsOn("checkCoinVideoRelease", "checkPlayBillingRelease")
            }
            buildConfigField("boolean", "REWARDS_ENABLED", offersEnabled.toString())
            if (releaseAdMobAppId == null || (releaseAdMobAppOpenId == null && releaseAdMobBannerId == null && !offersEnabled)) {
                logger.warn(
                    "Release AdMob IDs are not configured; building with ads disabled and Google test App ID. " +
                        "Set pixelpals.admob.appId/appOpenId/bannerId, PIXELPALS_ADMOB_* or release.local.properties.",
                )
            }
            manifestPlaceholders["adMobAppId"] = releaseAdMobAppId
                ?: "ca-app-pub-3940256099942544~3347511713"
            buildConfigField(
                "String",
                "ADMOB_APP_OPEN_AD_UNIT_ID",
                "\"${releaseAdMobAppOpenId.orEmpty()}\"",
            )
            // Sin esto el banner de release heredaba la unidad de PRUEBA del
            // bloque defaultConfig (visto en QA 2.6.0 en dispositivo).
            buildConfigField(
                "String",
                "ADMOB_BANNER_AD_UNIT_ID",
                "\"${releaseAdMobBannerId.orEmpty()}\"",
            )
            buildConfigField(
                "boolean",
                "APP_OPEN_ADS_ENABLED",
                (!releaseAdMobAppId.isNullOrBlank() &&
                    !releaseAdMobAppOpenId.isNullOrBlank()).toString(),
            )
            buildConfigField(
                "boolean",
                "BANNER_ADS_ENABLED",
                (!releaseAdMobAppId.isNullOrBlank() &&
                    !releaseAdMobBannerId.isNullOrBlank()).toString(),
            )
            buildConfigField(
                "boolean",
                "ADS_ENABLED",
                (!releaseAdMobAppId.isNullOrBlank() &&
                    (!releaseAdMobAppOpenId.isNullOrBlank() ||
                        !releaseAdMobBannerId.isNullOrBlank() || offersEnabled)).toString(),
            )
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Reviewed care-scene assets ship in every variant, release included,
    // with no opt-in flag to remember. The functional care fallback stays
    // as a safety net if an asset is ever missing at runtime.
    sourceSets.getByName("main").assets.srcDir("src/carePreview/assets")

    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

}

dependencies {
    // AndroidX Core
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.appcompat:appcompat:1.8.0")

    // Material Design 3
    implementation("com.google.android.material:material:1.14.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-process:2.11.1")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")

    // ConstraintLayout
    implementation("androidx.constraintlayout:constraintlayout:2.2.2")

    // Room Database
    val roomVersion = "2.8.5"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testImplementation("androidx.test:core:1.7.0")
    testImplementation("androidx.test:runner:1.7.0")
    testImplementation("androidx.room:room-testing:$roomVersion")
    testImplementation("androidx.work:work-testing:2.12.0")
    testImplementation("org.json:json:20240303")

    androidTestImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    androidTestImplementation("androidx.room:room-testing:$roomVersion")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // Google Play Billing
    implementation("com.android.billingclient:billing-ktx:9.2.1")

    // Official Google Play in-app review flow.
    implementation("com.google.android.play:review:2.0.2")
    implementation("com.google.android.play:review-ktx:2.0.2")

    // AdMob (banner adaptativo en la tienda)
    implementation("com.google.android.gms:play-services-ads:25.6.0")

    // User Messaging Platform (consent before requesting ads)
    implementation("com.google.android.ump:user-messaging-platform:4.0.0")
}
