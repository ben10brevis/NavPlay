import java.util.Properties

fun readXcconfigValue(file: File, key: String): String? {
    if (!file.exists()) return null
    return file.readLines()
        .asSequence()
        .map(String::trim)
        .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains('=') }
        .map { line ->
            val separatorIndex = line.indexOf('=')
            line.substring(0, separatorIndex).trim() to line.substring(separatorIndex + 1).trim()
        }
        .firstOrNull { (entryKey, _) -> entryKey == key }
        ?.second
}

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.androidxBaselineProfile)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.sentry.android.gradle)
}

val localProps = Properties().apply {
    val propsFile = rootProject.file("local.properties")
    if (propsFile.exists()) propsFile.inputStream().use { load(it) }
}
val releaseStoreFile = localProps.getProperty("NUVIO_RELEASE_STORE_FILE")?.takeIf { it.isNotBlank() }
val releaseStorePassword = localProps.getProperty("NUVIO_RELEASE_STORE_PASSWORD")?.takeIf { it.isNotBlank() }
val releaseKeyAlias = localProps.getProperty("NUVIO_RELEASE_KEY_ALIAS")?.takeIf { it.isNotBlank() }
val releaseKeyPassword = localProps.getProperty("NUVIO_RELEASE_KEY_PASSWORD")?.takeIf { it.isNotBlank() }
val releaseKeystore = releaseStoreFile?.let(rootProject::file)
val hasReleaseSigning = releaseKeystore != null &&
    releaseStorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null
if (releaseStoreFile != null) {
    require(releaseKeystore?.exists() == true) {
        "NUVIO_RELEASE_STORE_FILE is set to '$releaseStoreFile' but the file does not exist."
    }
    require(hasReleaseSigning) {
        "NUVIO_RELEASE_STORE_FILE is set, but NUVIO_RELEASE_STORE_PASSWORD, NUVIO_RELEASE_KEY_ALIAS, or NUVIO_RELEASE_KEY_PASSWORD is missing."
    }
}
fun envOrLocalProperty(key: String): String? =
    providers.environmentVariable(key).orNull?.trim()?.takeIf { it.isNotBlank() }
        ?: localProps.getProperty(key)?.trim()?.takeIf { it.isNotBlank() }

val sentryAuthToken = envOrLocalProperty("SENTRY_AUTH_TOKEN")
val sentryOrg = envOrLocalProperty("SENTRY_ORG")
val sentryProject = envOrLocalProperty("SENTRY_PROJECT")
val sentryMappingUploadEnabled = sentryAuthToken != null && sentryOrg != null && sentryProject != null
val appVersionConfigFile = rootProject.file("iosApp/Configuration/Version.xcconfig")
val releaseAppVersionName = providers.gradleProperty("nuvio.app.versionName").orNull
    ?: readXcconfigValue(appVersionConfigFile, "MARKETING_VERSION")
    ?: error("MARKETING_VERSION is missing from ${appVersionConfigFile.path}")
val releaseAppVersionCode = readXcconfigValue(appVersionConfigFile, "CURRENT_PROJECT_VERSION")
    ?.toIntOrNull()
    ?: error("CURRENT_PROJECT_VERSION is missing or invalid in ${appVersionConfigFile.path}")
val requestedTaskNames = gradle.startParameter.taskNames.map { it.substringAfterLast(':') }
val buildsReleaseApks = requestedTaskNames.any {
    it.startsWith("assemble", ignoreCase = true) && it.endsWith("Release", ignoreCase = true)
}
val isLiteBuild = providers.gradleProperty("navplay.lite")
    .map(String::toBooleanStrict)
    .getOrElse(false)
val isUniversalApkBuild = providers.gradleProperty("navplay.universalApk")
    .map(String::toBooleanStrict)
    .getOrElse(false)
val abiFilter = providers.gradleProperty("navplay.abiFilter")
    .orNull
    ?.trim()
    ?.takeIf { it.isNotEmpty() && !it.equals("universal", ignoreCase = true) }

android {
    namespace = "com.nuvio.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    compileSdkMinor = libs.versions.android.compileSdkMinor.get().toInt()

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = releaseKeystore
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    defaultConfig {
        applicationId = "com.navplay.app"
        manifestPlaceholders["navplayLiteBuild"] = isLiteBuild.toString()
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = releaseAppVersionCode
        versionName = releaseAppVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        if (abiFilter != null) {
            ndk {
                abiFilters += abiFilter
            }
        } else if (isUniversalApkBuild) {
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
        }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("full") {
            dimension = "distribution"
        }
        create("playstore") {
            dimension = "distribution"
        }
    }

    sourceSets.getByName("full") {
        manifest.srcFile("src/full/AndroidManifest.xml")
        jniLibs.directories.add("../composeApp/src/full/jniLibs")
    }

    sourceSets.getByName("androidTest").assets.srcDir("../testFixtures")
    // The Usenet engine executable, downloaded and verified by native/usenet/android.gradle.kts,
    // and its license notices.
    sourceSets.getByName("main") {
        jniLibs.directories.add("build/generated/usenet/jniLibs")
        assets.directories.add("../native/usenet/licenses")
    }
    sourceSets.getByName("main").baselineProfiles.directories.add("src/main/generated/baselineProfiles")

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/INDEX.LIST",
                "/META-INF/*.version",
                "/META-INF/*.kotlin_module",
                "/META-INF/com/android/build/gradle/app-metadata.properties",
                "/META-INF/CHANGES",
                "/META-INF/README*",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/io.netty.versions.properties",
                "/*.properties",
                "/kotlin/**/*.kotlin_builtins",
                "/kotlin/**/*.kotlin_metadata",
                "DebugProbesKt.bin",
            )
        }
        jniLibs {
            // Full builds include libnuvio_usenet.so, which must be extracted to nativeLibraryDir
            // so it can be executed directly; lite builds omit it and use uncompressed modern packaging.
            useLegacyPackaging = !isLiteBuild
            // Packaged exactly as published, so its checksum stays verifiable.
            if (!isLiteBuild) {
                keepDebugSymbols += "**/libnuvio_usenet.so"
            }
            // Audio Sync uses the JNI API; these unused native APIs duplicate runtime code.
            excludes += listOf("lib/*/libsherpa-onnx-c-api.so", "lib/*/libsherpa-onnx-cxx-api.so")
            if (abiFilter != null) {
                val allAbis = listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
                excludes += allAbis.filter { it != abiFilter }.map { "**/$it/**" }
            } else if (isUniversalApkBuild && !isLiteBuild) {
                // Universal APKs target real ARM devices; omit emulator-only x86/x86_64 native libs to cut size.
                excludes += listOf("**/x86/**", "**/x86_64/**")
            }
            pickFirsts += listOf(
                "lib/*/libffmpegJNI.so",
                "lib/*/libonnxruntime.so",
            )
            if (isLiteBuild) {
                excludes += listOf(
                    "**/libmpv.so",
                    "**/libmpvjni.so",
                    "**/libav*.so",
                    "**/libsw*.so",
                    "**/libpostproc.so",
                    "**/libsherpa-onnx*.so",
                    "**/libonnxruntime*.so",
                    "**/libnuvio_usenet.so",
                    "**/libtorrserver.so",
                    "**/libnuvio_engine.so",
                    "lib/x86/*",
                    "lib/x86_64/*",
                )
            } else {
                pickFirsts += listOf(
                    "lib/*/libc++_shared.so",
                    "lib/*/libavcodec.so",
                    "lib/*/libavutil.so",
                    "lib/*/libswscale.so",
                    "lib/*/libswresample.so",
                    "lib/*/libffmpegJNI.so",
                )
            }
        }
    }

    splits {
        abi {
            isEnable = !isUniversalApkBuild && abiFilter == null
            reset()
            include("armeabi-v7a", "arm64-v8a")
            isUniversalApk = false
        }
    }

    androidResources {
        noCompress += "cvr"
        ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~:!*.onnx"
    }

    buildTypes {
        getByName("release") {
            val minifyRelease = providers.gradleProperty("releaseMinifyEnabled")
                .map(String::toBooleanStrict)
                .getOrElse(true)
            isMinifyEnabled = minifyRelease
            isShrinkResources = minifyRelease
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "../composeApp/proguard-rules.pro",
            )
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                if (buildsReleaseApks) {
                    logger.warn("Building release APK without a release keystore; falling back to debug signing.")
                }
                signingConfigs.getByName("debug")
            }
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
        }
        create("benchmark") {
            initWith(buildTypes.getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.applicationId.set("com.navplay.app.debug")
    }
    onVariants(selector().withBuildType("benchmark")) { variant ->
        variant.applicationId.set("com.navplay.app.debug")
    }
    onVariants { variant ->
        val buildType = variant.buildType.orEmpty()
        if (buildType.startsWith("nonMinified") || buildType.startsWith("benchmark") && buildType != "benchmark") {
            variant.applicationId.set("com.navplay.app.debug")
            variant.signingConfig.setConfig(android.signingConfigs.getByName("debug"))
        }
    }
}

baselineProfile {
    automaticGenerationDuringBuild = false
    saveInSrc = true
    mergeIntoMain = true
    baselineProfileOutputDir = "generated/baselineProfiles"
}

sentry {
    includeProguardMapping.set(sentryMappingUploadEnabled)
    autoUploadProguardMapping.set(sentryMappingUploadEnabled)
    uploadNativeSymbols.set(false)
    autoUploadNativeSymbols.set(false)
    includeNativeSources.set(false)
    includeSourceContext.set(false)
    autoUploadSourceContext.set(false)
    includeDependenciesReport.set(false)
    telemetry.set(false)
    sentryAuthToken?.let(authToken::set)
    sentryOrg?.let(org::set)
    sentryProject?.let(projectName::set)
    ignoredBuildTypes.set(setOf("debug", "benchmark"))
    autoInstallation {
        enabled.set(false)
    }
    tracingInstrumentation {
        enabled.set(false)
    }
}

configurations.all {
    exclude(group = "com.github.teamnewpipe", module = "NewPipeExtractor")
    exclude(group = "com.github.TeamNewPipe", module = "NewPipeExtractor")
    exclude(group = "io.github.dokar3", module = "quickjs-kt-android")
    exclude(group = "io.github.dokar3", module = "quickjs-kt")
}

dependencies {
    implementation(project(":composeApp"))
    implementation(libs.coil.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.compose.runtime)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    baselineProfile(project(":baselineprofile"))
    debugImplementation(libs.compose.uiTooling)
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation(libs.androidx.testExt.junit)
    androidTestImplementation(libs.androidx.activity.compose)
    androidTestImplementation(libs.compose.foundation)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:${libs.versions.composeMultiplatform.get()}")
    debugImplementation("androidx.compose.ui:ui-test-manifest:${libs.versions.composeMultiplatform.get()}")
}

extra["usenetSdkDirectory"] = androidComponents.sdkComponents.sdkDirectory.get().asFile.absolutePath
extra["usenetNdkVersion"] = android.ndkVersion
apply(from = rootProject.file("native/usenet/android.gradle.kts"))
