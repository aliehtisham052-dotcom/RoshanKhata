import java.time.Duration

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // The shared Compose screens are hosted here (KMP Phase 5).
    id("org.jetbrains.kotlin.plugin.compose")
}

// Firebase Cloud Messaging for live sync's wake-up (PushWake, 22 Oct 2026). The config file comes
// from the owner's GitHub secret GOOGLE_SERVICES_JSON (scripts/google_services.py writes it in CI) and
// is never committed: this repository is public. Without it the build is the same app without the
// wake-up — FirebaseApp is never set up, and PushWake does nothing.
if (file("google-services.json").isFile) {
    apply(plugin = "com.google.gms.google-services")
}

// Room writes the schema out here. With this in place a future migration can be
// verified against the real schema at build time — a broken one fails the build
// instead of failing on a shopkeeper's phone.
// Room's schema files (app/schemas) are now written by the shared module's KSP.

// A private dev/debug APK can carry a higher versionCode than the fixed one
// in defaultConfig, passed in as -PversionCodeOverride=<n> (build.yml uses a
// timestamp). This never touches what Play receives -- aab.yml builds the
// release bundle without this property, so the real release always ships
// the source versionCode.
val versionCodeOverride = (project.findProperty("versionCodeOverride") as String?)?.toIntOrNull()

// The same private dev APK can also be built as a SEPARATE app, passed in as
// -PsideBySide=true (build.yml does). Play re-signs the published app with
// Google's own key, and Android refuses to install a package over one signed
// by a different key -- so on a phone that has Roshan Khata from Play, the
// dev APK could not be installed at all without first removing the real app
// and its books. With its own package (".dev") and its own name on the
// launcher it sits beside the Play app and never touches its data. aab.yml
// never passes this property: what Play receives keeps the one true package.
val sideBySide = (project.findProperty("sideBySide") as String?) == "true"

// The owner's "dev" APK carries the ARM code only (12 Oct, app size): every
// phone it goes to is ARM, and the x86 copies of the 3D engine were 13.4 MB
// of the 41.9 MB download. The CI emulator is x86_64, so the smoke run of the
// same build passes -PdevAllAbis=true to keep them. Play never sees this
// build type: its bundle carries every ABI and Play sends each phone its own.
val devAllAbis = (project.findProperty("devAllAbis") as String?) == "true"

android {
    namespace = "com.innovation313.roshankhata"
    // Compiled against Android 16, still behaving like Android 14.
    //
    // compileSdk is which APIs the code may call; targetSdk is which runtime
    // behaviour the app opts in to. Moving them together would mix two kinds
    // of breakage in one build — a compile error and a screen that has quietly
    // rearranged itself — so this build moves only the first. Warnings about
    // anything deprecated since 34 surface here, where they are cheap.
    compileSdk = 36

    defaultConfig {
        applicationId = "com.innovation313.roshankhata"
        // Runs app/src/androidTest on a real Android (the CI emulator, or a
        // phone on USB). Packaged only into the separate test APK — this line
        // changes nothing in the APK or the bundle.
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        minSdk = 24
        // 36 is Google Play's floor for new apps from 31 Aug 2026. Raised
        // last, after the window-inset handling in ScreenInsets had been
        // checked screen by screen on a real phone — from 35 Android draws
        // apps behind the status and navigation bars whether they are ready
        // or not, and this app is now ready.
        targetSdk = 36
        // THE PLAY VERSION. Raise versionCode by one before EVERY Play upload:
        // Play refuses a bundle whose versionCode it has already seen, and
        // aab.yml builds with exactly this number. 1 (0.1.0) is the build
        // that went live in Aug 2026; 2 is the first update after it.
        // versionName is what the owner reads in About/Help.
        versionCode = 4
        versionName = "1.2.0"
        // The launcher name. The app's own translated name everywhere,
        // except the side-by-side dev build, which says what it is (below).
        manifestPlaceholders["appLabel"] = "@string/app_name"
        // Only the app's own nine languages (12 Oct, app size). The libraries
        // bring translations for 80-odd more that no screen of this app can
        // show; the app's own strings are all in these folders, and
        // LocalesKeptOnDeviceTest proves each language still reads in its own
        // words after the filter. Keep this list equal to locales_config.xml
        // and the values-* folders ("in" is Indonesian, the folder Android
        // has always used for "id").
        resourceConfigurations += listOf("en", "ur", "b+ur+Latn", "sd", "fa", "ar", "in", "hi", "bn")
        // Debug tools (the seven-tap "big book" in About) are in the debug and
        // dev builds, never in the Play build.
        buildConfigField("boolean", "DEV_TOOLS", "false")
    }

    signingConfigs {
        create("release") {
            // The keystore is supplied by CI as a decoded file + secrets, never
            // committed. A stable key matters for two reasons: Google Sign-In is
            // registered against ONE SHA-1 that must not change, and the Play
            // Store will only accept updates signed by the same key forever.
            //
            // If the env vars aren't present (a local build without the key),
            // this stays null and the build falls back to debug signing below —
            // so the project still builds for anyone, just without a release key.
            val storePathValue = System.getenv("RELEASE_STORE_FILE")
            if (storePathValue != null) {
                storeFile = file(storePathValue)
                storePassword = System.getenv("RELEASE_STORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }

    // The Android-facing tests (app launch, the balance SUM in real SQLite, the
    // backup round trip through org.json) run under Robolectric in the ordinary
    // unit-test step, so they need the app's merged manifest, theme and layouts
    // on the test classpath — without this an Activity cannot even inflate.
    // Test-only: nothing here reaches the APK or the bundle.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    buildTypes {
        release {
            // R8 ON. Play Console measured this app at 1% obfuscation on an
            // 18.7 MB DEX, and Google's requirement from February 2027 is 25%
            // each of optimisation, obfuscation and shrinking for any app
            // whose DEX exceeds 10 MB. Ours does, so this is a requirement
            // rather than advice: below it, "visibility and publishing
            // capabilities" are affected — for an app already on Play, that
            // means updates.
            //
            // The keep rules live in proguard-rules.pro, each one naming what
            // it protects. The danger here is NOT a red build: it is a green
            // one that fails at runtime, in Drive backup or restore, which is
            // the only part of this app that maps JSON onto fields by name.
            // Nothing in our own source uses reflection — that was checked,
            // not assumed — so the rules are aimed entirely at the Google
            // client libraries.
            isMinifyEnabled = true
            // Play measures shrinking as its own percentage, and unused
            // resources are the larger half of it in an app carrying ten
            // invoice templates and six locales.
            isShrinkResources = true
            proguardFiles(
                // -optimize rather than the plain file: the plain one turns
                // optimisation off, which is one of the three percentages
                // being measured.
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Use the release key when it's available, otherwise leave unsigned
            // (CI signs release; local debug builds don't need it).
            if (System.getenv("RELEASE_STORE_FILE") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        // The owner's daily APK (12 Oct): the RELEASE build's own code, R8 and
        // resource shrinking included, so what he tests on his phone every day
        // is what Play sends, and is half the size. It differs from release in
        // only these: its own package and launcher name (as the debug build
        // had), its key falls back to the debug key on a machine without the
        // release one (so it always installs), ARM code only (see devAllAbis),
        // and the debug tools stay on.
        create("dev") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            applicationIdSuffix = ".dev"
            manifestPlaceholders["appLabel"] = "Roshan Khata TEST"
            signingConfig = if (System.getenv("RELEASE_STORE_FILE") != null)
                signingConfigs.getByName("release") else signingConfigs.getByName("debug")
            buildConfigField("boolean", "DEV_TOOLS", "true")
            if (!devAllAbis) {
                ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            }
        }
        debug {
            isDebuggable = true
            buildConfigField("boolean", "DEV_TOOLS", "true")
            // Sign the DEBUG build with the release key too when it's present,
            // so the APK the owner installs from CI has the STABLE SHA-1 that
            // Google Sign-In needs. Without this, each CI debug build would be
            // signed by a throwaway key and Drive sign-in would break on every
            // update.
            if (System.getenv("RELEASE_STORE_FILE") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
            // See sideBySide above. Only the package the phone sees changes;
            // the namespace (R, BuildConfig, every class) stays as it is, and
            // the FileProvider authority already follows ${applicationId}.
            if (sideBySide) {
                applicationIdSuffix = ".dev"
                manifestPlaceholders["appLabel"] = "Roshan Khata TEST"
            }
        }
    }

    // The one-tap phone test pack (2 Dec 2026, docs/phone-pack-02dec2026.md): its screen and manifest entry live in
    // app/src/devtools and are added to the dev APK (the owner's kmp-test / latest "Roshan Khata TEST") and the debug APK
    // only. Release — the Play bundle — never gets this folder; scripts/check_phone_pack.py fails if it is added there or to
    // main, and aab.yml looks for the pack inside the bundle itself.
    sourceSets {
        for (withPack in listOf("dev", "debug")) {
            maybeCreate(withPack).apply {
                java.srcDir("src/devtools/java")
                manifest.srcFile("src/devtools/AndroidManifest.xml")
            }
        }
    }

    // Every language in every install from Play (22 Dec 2026, RK-061). By default the bundle is split by language and Play
    // sends only the phone's own languages: a shopkeeper with an English phone who picks Urdu in the app would have kept
    // reading English, and an Urdu card would print English lines. The test APK is whole, so no test of it can show this;
    // aab.yml reads the setting back from the built bundle (scripts/check_bundle_languages.py).
    bundle {
        language {
            enableSplit = false
        }
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Runs in CI after the APK is published (never blocks it). Report-only;
    // CI turns each finding into an annotation on the run. Two families:
    //  - what crashes an older phone: an API call newer than minSdk 24
    //    (Android 7.0) without a version check;
    //  - what the 10 Oct review asked for, from Android's own checker rather
    //    than a third-party skill: accessibility (images without a
    //    description, text under 12sp, fields without a label),
    //    right-to-left mistakes (left/right instead of start/end, in five of
    //    the app's nine languages), and text written into a layout instead of
    //    strings.xml. Touch targets under 48dp are NOT among these checks:
    //    TouchTargetFloorTest is what holds them.
    lint {
        checkOnly += setOf(
            "NewApi", "InlinedApi",
            "ContentDescription", "SmallSp", "LabelFor",
            "ClickableViewAccessibility", "KeyboardInaccessibleWidget",
            "RtlHardcoded", "RtlSymmetry", "RtlCompat",
            "HardcodedText", "SetTextI18n", "StringFormatInvalid", "PluralsCandidate"
        )
        abortOnError = false
        xmlReport = true
    }
}

// kotlinOptions {} inside android {} is an error from Kotlin 2.2; the same
// setting now lives on the Kotlin extension.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Debug-only: stamp the timestamp-based versionCode (if one was passed in
// via -PversionCodeOverride) onto the debug variant's output. This is the
// public, documented AGP 8.x variant API -- not an internal class -- so it
// does not depend on AGP internals that can move between versions. Left
// alone, versionCode stays the fixed one in defaultConfig; aab.yml's release
// bundle never passes this property, so the real Play release is untouched.
if (versionCodeOverride != null) {
    androidComponents {
        onVariants(selector().withBuildType("debug")) { variant ->
            variant.outputs.forEach { output ->
                output.versionCode.set(versionCodeOverride)
            }
        }
        onVariants(selector().withBuildType("dev")) { variant ->
            variant.outputs.forEach { output ->
                output.versionCode.set(versionCodeOverride)
            }
        }
    }
}

// KHATA-LAB-BEGIN (23 Dec 2026, w23/wp22_LAB.md): the owner's own test build with a language model beside today's reader. It exists
// only with -PkhataLab=true, given by .github/workflows/khata-lab.yml alone; without it nothing between these two marks runs and the
// app is what it always was (scripts/check_khata_lab.py reads the sources, and every APK and bundle built for people).
if ((project.findProperty("khataLab") as String?) == "true") {
    val llamaDir = (project.findProperty("llamaDir") as String?) ?: rootProject.file("third_party/llama.cpp").path
    val hooked = layout.buildDirectory.dir("khataLab/java")
    val words = layout.buildDirectory.dir("khataLab/assets")
    // The app's sources with the lab's six lines in the assistant's sheet: a copy, made anew at each build.
    val hookSheet = tasks.register<Exec>("khataLabHookSheet") {
        inputs.dir("src/main/java"); inputs.file("src/lab/tools/patch_sheet.py")
        outputs.dir(hooked)
        commandLine("python3", "-I", file("src/lab/tools/patch_sheet.py").path, file("src/main/java").path, hooked.get().asFile.path)
    }
    val prepareWords = tasks.register<Exec>("khataLabWords") {
        inputs.files(rootProject.file("modeltest/tools/prepare.py"), rootProject.file("scripts/experiments/v2_bakeoff"), rootProject.file("docs/hudhud-label-map.tsv"))
        outputs.dir(words)
        commandLine("python3", "-I", rootProject.file("modeltest/tools/prepare.py").path, "--lab", words.get().asFile.path)
        // MIT asks that the whole notice goes with the program.
        doLast { file("$llamaDir/LICENSE").copyTo(words.get().file("lab/llama.cpp-LICENSE.txt").asFile, overwrite = true) }
    }
    android {
        ndkVersion = "29.0.14206865"
        defaultConfig {
            // llama.cpp's Android guide builds for android-28; the phone's heat is read from 29.
            minSdk = 29
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
            externalNativeBuild { cmake { arguments += listOf("-DLLAMA_DIR=$llamaDir", "-DCMAKE_BUILD_TYPE=Release", "-DANDROID_STL=c++_shared") } }
        }
        externalNativeBuild { cmake { path = rootProject.file("modeltest/src/main/cpp/CMakeLists.txt"); version = "3.31.5" } }
        packaging { jniLibs { useLegacyPackaging = true } }
        buildTypes {
            // Release code without R8: the native code calls back by name, and the lab goes to one phone.
            create("lab") {
                initWith(getByName("release"))
                matchingFallbacks += listOf("release")
                applicationIdSuffix = ".lab"
                manifestPlaceholders["appLabel"] = "Khata Lab"
                isMinifyEnabled = false
                isShrinkResources = false
                // This run's own key: the steady one is put on afterwards, in a job where no code of this build runs (khata-lab.yml).
                signingConfig = signingConfigs.getByName("debug")
            }
        }
        sourceSets.getByName("main").java.setSrcDirs(listOf(hooked))
        sourceSets.maybeCreate("lab").apply {
            java.srcDir(rootProject.file("modeltest/src/reader/java"))
            assets.srcDir(words)
        }
    }
    tasks.named("preBuild") { dependsOn(hookSheet, prepareWords) }
}
// KHATA-LAB-END

dependencies {
    // QR generation only — pure Java, no camera, ~0.5 MB. Scanning is a
    // later step and uses Play Services so no camera permission is needed.
    // Filament, Google's physically based renderer, for the posters' 3D heroes
    // (11 Oct). 1.72.1 rather than the newest 1.77.x: from 1.77 its published
    // POM pulls kotlin-stdlib 2.4.0, which this Kotlin 2.1.21 compiler cannot
    // read; 1.72.1 declares no Kotlin dependency at all, and it is the version
    // SceneView 4.53 (released the same week) builds on. gltfio loads the .glb
    // models and carries the ready-made "ubershader" materials, so no material
    // compiler is needed in the build.
    implementation("com.google.android.filament:filament-android:1.72.1")
    implementation("com.google.android.filament:gltfio-android:1.72.1")
    implementation("com.google.zxing:core:3.5.3")
    // Scanning, through Google Play Services: the scanner UI and models live
    // there, so the app needs no CAMERA permission and gains no model weight.
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    // Reading a supplier's printed bill (BillScan). The Play Services build:
    // the text model lives in Play Services, not in this APK, and is fetched
    // at install through the "ocr" dependency declared in the manifest.
    // On-device only; Latin script, which is what company invoices print in.
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
    // Google's document scanner for Scan bill: finds the page, straightens and
    // flattens it before it is read. UI and models live in Play Services
    // (~300 KB here), no CAMERA permission; on phones it cannot serve (under
    // 1.7 GB RAM) BillsActivity falls back to the plain camera.
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")
    // KMP Phase 2: the code shared with the Windows app.
    implementation(project(":shared"))
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.core:core-ktx:1.13.1")
    // Reads the orientation flag a camera writes into a JPEG. Without it a
    // portrait photo saves sideways, because the pixels really are stored
    // rotated and only the flag says which way is up.
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
    implementation("androidx.activity:activity-ktx:1.9.0")

    // Biometric: fingerprint/face with automatic fallback to the device
    // PIN, pattern, or password. Deliberately NOT a home-grown PIN — the OS
    // already stores credentials in hardware-backed secure storage, and we
    // have no business duplicating that badly.
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.cardview:cardview:1.0.0")

    // Google's own in-app review flow: the Play rating card opens INSIDE the
    // app, the owner types their own words, and it posts to Play. Deliberately
    // not a home-grown "5 stars?" dialog with canned praise to pick from —
    // Play forbids both pre-filling review text and routing people to the
    // store by sentiment, and reviews collected that way get stripped.
    implementation("com.google.android.play:review-ktx:2.0.2")
    // Google's free Install Referrer library (8 Nov 2026, M95): a customer who installed from a shop's khata page lands on
    // My Khata, not on the shop setup. Only a flag travels in the Play link, never the khata key.
    implementation("com.android.installreferrer:installreferrer:2.2")

    // Google Sign-In + Drive, for cloud backup to the user's OWN Drive.
    // The backup file lives in the app's private "appDataFolder" on their
    // Drive — invisible in their file list, tied to this app, and counted
    // against their 15GB but effectively weightless (a backup is a few KB).
    implementation("com.google.android.gms:play-services-auth:21.6.0")
    // Credential Manager for Sign in with Google -- used ONLY to learn which
    // Google account the owner is connecting Drive to, so the backup screen can
    // show that email. The Drive permission itself is a separate step
    // (AuthorizationClient, above). credentials-play-services-auth backs the
    // sign-in on Android 13 and below; googleid provides the Google option.
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.api-client:google-api-client-android:2.2.0") {
        exclude(group = "org.apache.httpcomponents")
        exclude(group = "com.google.guava")
    }
    implementation("com.google.apis:google-api-services-drive:v3-rev20220815-2.0.0") {
        exclude(group = "org.apache.httpcomponents")
        exclude(group = "com.google.guava")
    }
    // Guava, put back deliberately after it crashed the backup screen.
    //
    // The excludes above drop Guava to save weight, and the build stayed green
    // the whole time it was missing: the classes that need it live inside the
    // Google client library, already compiled, so nothing here referenced them
    // and nothing failed to compile. It only broke when the code finally RAN —
    // Drive.Builder and NetHttpTransport reach for com.google.common at the
    // moment a Drive client is constructed, which is the first thing the backup
    // screen does. Hidden behind a disabled flag, that day never came until now.
    //
    // The -android variant rather than the default -jre one: same classes, far
    // less of what a phone cannot use. The excludes stay so only this version
    // arrives, instead of the heavier one being pulled in transitively.
    implementation("com.google.guava:guava:33.4.0-android")

    // Room — offline-first local database
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    // Live sync's wake-up (PushWake): data messages only, no Analytics. BoM 35.0.2 (15 Oct 2026,
    // Firebase's Android release notes): firebase-messaging 26.0.0, minSdk 24 like this app.
    implementation(platform("com.google.firebase:firebase-bom:35.0.2"))
    implementation("com.google.firebase:firebase-messaging")
    // Live sync's live line to the relay (LiveLines, 23 Oct 2026): a WebSocket while the app is on screen.
    // OkHttp 4.12.0 (stable since Oct 2023, minSdk 21) ships its own R8 rules.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    // Room's code is generated in the shared module now, where the database
    // class lives (KMP Phase 3); the app no longer runs Room's KSP.

    testImplementation("junit:junit:4.13.2")

    // Robolectric: the Android framework simulated inside the JVM, so tests that
    // need an Activity, SQLite or org.json run in the same unit-test step as the
    // rest — no emulator. testImplementation only; none of it is compiled into
    // the app. 4.16 supports SDK 23-36; the tests run at SDK 34, pinned in
    // src/test/resources/robolectric.properties, because 36 needs JDK 21 and CI
    // builds with JDK 17.
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.test:core-ktx:1.7.0")
    testImplementation("androidx.test.ext:junit:1.3.0")

    // On-device tests (app/src/androidTest): only what a real Android can show
    // and Robolectric cannot — the real launcher, rotation, going to the
    // background and back, a real tap. Separate configuration from
    // implementation, so none of it reaches the app.
    androidTestImplementation("androidx.test:core-ktx:1.7.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    // Reading the shared Compose screens in on-device tests (KMP Phase 5).
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.11.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.11.2")
}

// ---------- Words for the shared Compose screens (KMP Phase 5a) ----------
//
// The shared screens name their words as W.x / WP.x / WA.x. On the phone they
// are read from these same resources, through WordIds: one R reference per
// word a shared screen uses, found by scanning the shared sources. Holding
// the R references keeps those words through resource shrinking (lesson 17:
// anything found by name must be kept).
val generateWordIds by tasks.registering {
    val sharedSrc = rootProject.file("shared/src")
    val out = layout.buildDirectory.dir("generated/wordIds/kotlin")
    inputs.files(fileTree(sharedSrc) { include("**/*.kt") })
    outputs.dir(out)
    doLast {
        val used = mutableMapOf("string" to sortedSetOf<String>(), "plurals" to sortedSetOf(), "array" to sortedSetOf())
        fileTree(sharedSrc) { include("**/*.kt") }.forEach { f ->
            // Comment lines are left out: a doc comment that says "`W.x`" named a word
            // "x" and the phone failed to compile (16 Nov 2026, BC-105).
            val t = f.readLines().filterNot { it.trimStart().let { l -> l.startsWith("*") || l.startsWith("//") || l.startsWith("/*") } }
                .joinToString("\n")
            Regex("""\bW\.(\w+)""").findAll(t).forEach { used.getValue("string") += it.groupValues[1] }
            Regex("""\bWP\.(\w+)""").findAll(t).forEach { used.getValue("plurals") += it.groupValues[1] }
            Regex("""\bWA\.(\w+)""").findAll(t).forEach { used.getValue("array") += it.groupValues[1] }
        }
        fun whenOf(kind: String, rClass: String) = buildString {
            append("    fun $kind(name: String): Int = when (name) {\n")
            used.getValue(kind).forEach { append("        \"$it\" -> R.$rClass.$it\n") }
            append("        else -> throw IllegalArgumentException(\"No $kind '\$name' for the shared screens: is it in values/strings.xml?\")\n    }\n")
        }
        val file = out.get().file("com/innovation313/roshankhata/data/WordIds.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            "// Generated by :app:generateWordIds from the words the shared screens use. Do not edit.\n" +
                "package com.innovation313.roshankhata.data\n\nimport com.innovation313.roshankhata.R\n\n" +
                "object WordIds {\n" + whenOf("string", "string") + whenOf("plurals", "plurals") + whenOf("array", "array") + "}\n"
        )
    }
}
android.sourceSets.getByName("main").java.srcDir(generateWordIds.map { it.outputs.files.singleFile })

tasks.named("preBuild") { dependsOn(generateWordIds) }

// A test that never ends once held CI for over an hour and no line said which (23 Dec 2026, BC-2921): each class is named as it
// begins, a failure says its own message, as in the shared and desktop modules, and the whole set is stopped after 45 minutes.
tasks.withType<Test>().configureEach {
    timeout.set(Duration.ofMinutes(45))
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStackTraces = false
    }
    addTestListener(object : TestListener {
        override fun beforeSuite(suite: TestDescriptor) { suite.className?.let { println("begins: $it") } }
        override fun afterSuite(suite: TestDescriptor, result: TestResult) = Unit
        override fun beforeTest(testDescriptor: TestDescriptor) = Unit
        override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) = Unit
    })
}
