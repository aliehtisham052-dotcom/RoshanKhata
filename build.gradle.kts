// Roshan Khata — root build file
//
// Versions are kept in step with Roshan Camera, which already builds green on
// exactly these and on targetSdk 36. Two apps from one shop should not need
// two different toolchains reasoned about separately, and copying a
// combination that is known to work beats picking one that ought to.
//
// 18 Oct 2026, KMP Phase 2 step 1: Kotlin 2.1.21 -> 2.4.21 and KSP
// 2.1.21-2.0.2 -> 2.3.11. Kotlin 2.1.21's Multiplatform plugin is supported
// only up to AGP 8.7.2 and Gradle 8.12.1 (kotlinlang.org KMP compatibility
// guide); this app is on AGP 8.11.2 (23 Dec 2026; was 8.11.1) and CI pins Gradle 8.14.3. Kotlin 2.4.21
// (latest stable, 8 Oct 2026) supports AGP 8.5.2-9.3.1 and Gradle up to 9.7.
// From KSP 2.3 its version no longer starts with Kotlin's; 2.3.10 is the
// release that made it work with Kotlin 2.4. This parts company with Roshan
// Camera's toolchain, on purpose.
plugins {
    id("com.android.application") version "8.11.2" apply false
    id("org.jetbrains.kotlin.android") version "2.4.21" apply false
    id("com.google.devtools.ksp") version "2.3.11" apply false
    // KMP Phase 2: the shared module (Android + desktop).
    id("org.jetbrains.kotlin.multiplatform") version "2.4.21" apply false
    // The Windows app module (:desktop, KMP Phase 6).
    id("org.jetbrains.kotlin.jvm") version "2.4.21" apply false
    id("com.android.library") version "8.11.2" apply false
    // Room's Gradle plugin for the shared module's schema files; same version as Room.
    id("androidx.room") version "2.7.1" apply false
    // Compose Multiplatform (KMP Phase 5): screens written once for the phone and
    // the computer. 1.11.1 (Jetpack Compose 1.11.2): 1.12 needs compileSdk 37,
    // which AGP 8.11 does not support (CI, 18 Oct) - move with the AGP 9 step.
    // The compiler plugin ships with Kotlin, so its version is Kotlin's.
    id("org.jetbrains.compose") version "1.11.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    // Firebase's config reader, for live sync's wake-up (22 Oct 2026). Applied in :app only when
    // CI wrote app/google-services.json from the owner's secret; the version the Firebase console named.
    id("com.google.gms.google-services") version "4.5.0" apply false
}
