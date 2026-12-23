// "Model Test": a separate little app that tries one small open language model on a real phone, beside the engine in use today
// (23 Dec 2026). It is NOT part of the ledger app: settings.gradle.kts knows it only with -PmodelTest=true, nothing depends on it, it
// has its own package, name, icon and version, and it is built only by .github/workflows/model-test.yml, by hand.
// scripts/check_modeltest.py holds all of that.
//
// The current engine is compiled in from its own source files (tools/prepare.py copies them at build time), not through :shared:
// its readings are internal to its module, and :shared would bring the database and the screens along.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val llamaDir = providers.gradleProperty("llamaDir").orElse(rootProject.layout.projectDirectory.dir("third_party/llama.cpp").asFile.path)

android {
    namespace = "com.innovation313.modeltest"
    compileSdk = 36
    // In GitHub's ubuntu-24.04 image (runner-images, 22 Nov 2026). From r28 the NDK aligns to 16 KB pages by itself.
    ndkVersion = "29.0.14206865"

    defaultConfig {
        applicationId = "com.innovation313.modeltest"
        // The phone's own word for its heat (PowerManager.currentThermalStatus) is there from Android 10; llama.cpp's Android guide
        // builds for android-28.
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            // The phone, and the emulator of the workflow's own try-out (the same APK is tried and then published).
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
        externalNativeBuild {
            cmake {
                // Release even in a debug build: unoptimised, the model would be many times slower and the times worthless.
                arguments += listOf("-DLLAMA_DIR=${llamaDir.get()}", "-DCMAKE_BUILD_TYPE=Release", "-DANDROID_STL=c++_shared")
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.31.5"
        }
    }

    buildTypes {
        debug {
            // Installed by hand, never on Play. Not debuggable, so Android runs its code at full speed.
            isDebuggable = false
        }
    }

    packaging {
        jniLibs {
            // Laid out as files on the phone: llama.cpp looks through that folder for the CPU library that fits (GGML_BACKEND_DL).
            useLegacyPackaging = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

// What the app takes from the rest of the repository: the engine's sources, the prompt, the grammar, the invented sentences.
val prepared = layout.buildDirectory.dir("prepared")
val prepare = tasks.register<Exec>("prepareEngineAndPrompt") {
    inputs.files(
        "tools", "testdata", rootProject.file("scripts/experiments/v2_bakeoff"), rootProject.file("scripts/shared_harness"),
        rootProject.file("docs/hudhud-label-map.tsv"), rootProject.file("shared/src/jvmSharedMain/kotlin"),
        rootProject.file("shared/src/jvmSharedTest/resources/hudhud/pages.tsv"), rootProject.file("app/src/main/assets/hudhud/sense.bin"),
        rootProject.fileTree("shared/src/jvmSharedTest/kotlin") { include("**/HudhudShown.kt", "**/HudhudEntities.kt") },
        rootProject.fileTree("app/src/main/res") { include("values*/strings.xml", "values/arrays.xml") }
    ).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(prepared)
    commandLine("python3", "-I", file("tools/prepare.py").path, prepared.get().asFile.path)
}
android.sourceSets.getByName("main") {
    // The model's side alone, shared with the lab build of the ledger app (app/build.gradle.kts, -PkhataLab).
    java.srcDir("src/reader/java")
    java.srcDir(prepared.map { it.dir("kotlin") })
    assets.srcDir(prepared.map { it.dir("assets") })
}
// MIT asks that the whole notice goes with the program: llama.cpp's own LICENSE file is in the APK.
val licence = tasks.register<Copy>("copyLicence") {
    from(llamaDir.map { file("$it/LICENSE") })
    into(layout.buildDirectory.dir("licence"))
    rename { "llama.cpp-LICENSE.txt" }
}
android.sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("licence"))
// Every compile and merge task of the Android plugin comes after preBuild.
tasks.named("preBuild") { dependsOn(prepare, licence) }

dependencies {
    // The engine names one coroutine type (CancellationException); the version :shared uses.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
