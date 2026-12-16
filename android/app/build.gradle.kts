import java.util.Properties
import com.android.build.api.variant.BuildConfigField

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("ing.fuyaoskyrocket.ui.apk") version "27.0.0"
}

val appMarketingVersion = Properties().apply {
    rootProject.file("../shared/Version.xcconfig").inputStream().use { load(it) }
}.getProperty("MARKETING_VERSION").also {
    require(it.matches(Regex("""(?:0|[1-9][0-9]*)(?:\.(?:0|[1-9][0-9]*)){2}"""))) {
        "Invalid MARKETING_VERSION in shared/Version.xcconfig"
    }
}.removeSuffix(".0")
val appBuildTrain = "1B"
val appBuildSequenceOffset = 78
val androidVersionBase = 272

fuyaoApk {
    marketingVersion.set(appMarketingVersion)
    train.set(appBuildTrain)
    codeBase.set(androidVersionBase)
    sequenceOffset.set(appBuildSequenceOffset)
}

val signing = Properties().apply {
    rootProject.file("signing.properties").takeIf { it.isFile }?.inputStream()?.use { load(it) }
}
val privateSigning = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    .all { !signing.getProperty(it).isNullOrBlank() }

android {
    namespace = "ing.fuyaoskyrocket.photoinfo"
    compileSdk = 37
    compileSdkMinor = 2
    // Vendored x265 still encoder; 32-bit ABIs build a stub and fall back to the
    // platform encoder at runtime.
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    defaultConfig {
        applicationId = "ing.fuyaoskyrocket.photoinfo"
        minSdk = 26
        targetSdk = 37
        versionCode = "$androidVersionBase${"%03d".format(1)}".toInt()
        versionName = "${appBuildTrain}1"
        buildConfigField("String", "MARKETING_VERSION", "\"$appMarketingVersion\"")
        manifestPlaceholders["appLabel"] = "Fuyao Photos"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    if (privateSigning) {
        signingConfigs.create("privateRelease") {
            storeFile = rootProject.file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
            enableV1Signing = true
            enableV2Signing = true
        }
    }
    // Local release builds match the other Fuyao apps; never label this fallback as a private release signature.
    signingConfigs.getByName("debug") {
        enableV1Signing = true
        enableV2Signing = true
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            manifestPlaceholders["appLabel"] = "Fuyao Photos Debug"
            // Same isolated identity and signer, with the actual release optimizer for device checks.
            if (providers.gradleProperty("fuyaoOptimizedPreview").orNull == "true") {
                isDebuggable = false
                isMinifyEnabled = true
                isShrinkResources = true
                proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            }
        }
        create("debugUnsigned") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".debug.unsigned"
            versionNameSuffix = "-debug-unsigned"
            signingConfig = null
            manifestPlaceholders["appLabel"] = "Fuyao Photos Debug Unsigned"
            matchingFallbacks += "debug"
        }
        release {
            // Prefer the private key; otherwise provide an explicitly documented, locally signed Release.
            signingConfig = if (privateSigning) signingConfigs.getByName("privateRelease") else signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        create("releaseUnsigned") {
            initWith(getByName("release"))
            applicationIdSuffix = ".unsigned"
            versionNameSuffix = "-unsigned"
            signingConfig = null
            manifestPlaceholders["appLabel"] = "Fuyao Photos Release Unsigned"
            matchingFallbacks += "release"
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    // Keep only the locales the app actually ships; must match res/xml/locales_config.xml.
    androidResources {
        localeFilters += listOf("en", "zh-rCN")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

androidComponents.onVariants { variant ->
    val build = variant.outputs.first().versionName.map { it.substringBefore('-') }
    checkNotNull(variant.buildConfigFields).put("BUILD_NUMBER", build.map {
        BuildConfigField("String", "\"$it\"", "Build train and invocation sequence")
    })
}

val androidDomRuntime = configurations.create("androidDomRuntime") {
    isCanBeConsumed = false
}

dependencies {
    debugImplementation("ing.fuyaoskyrocket.ui:diagnostics:27.0.0")
    add("debugUnsignedImplementation", "ing.fuyaoskyrocket.ui:diagnostics:27.0.0")
    implementation("ing.fuyaoskyrocket.ui:liquidglass:27.0.0")
    // Android's snapshot DOM on the host, using a JDK 17-compatible runtime.
    // This isolated test configuration is never packaged in the application.
    add(androidDomRuntime.name, "org.robolectric:android-all:14-robolectric-10818077") { isTransitive = false }
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.navigation:navigation-compose:2.9.8")
    implementation("androidx.window:window:1.5.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.exifinterface:exifinterface:1.4.2")
    implementation("androidx.heifwriter:heifwriter:1.2.0-beta01")
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}

tasks.register<Test>("testAndroidDom") {
    group = "verification"
    description = "Runs media-container checks with Android's Harmony DOM on the host JVM."
    val hostTests = tasks.named<Test>("testDebugUnitTest").get()
    dependsOn(hostTests)
    testClassesDirs = hostTests.testClassesDirs
    classpath = files(androidDomRuntime, hostTests.classpath)
    systemProperty("javax.xml.parsers.DocumentBuilderFactory", "org.apache.harmony.xml.parsers.DocumentBuilderFactoryImpl")
    filter {
        includeTestsMatching("ing.fuyaoskyrocket.photoinfo.MediaContainerTest")
        includeTestsMatching("ing.fuyaoskyrocket.photoinfo.PortableFormatsTest")
    }
    maxHeapSize = "768m"
}

tasks.withType<Test>().configureEach {
    if (name != "testAndroidDom") filter { excludeTestsMatching("ing.fuyaoskyrocket.photoinfo.PortableFormatsTest") }
}
