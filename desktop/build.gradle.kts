// Roshan Khata for Windows (KMP Phase 6, 18 Oct 2026).
//
// A desktop window around the shared module: the same database (Room,
// the phone's schema, in one SQLite file), the same backup format, the same words in
// the same nine languages, the same Compose screens as the phone. Packaged as
// an MSI by GitHub's Windows runner (desktop.yml); the MSI becomes an MSIX for
// the Microsoft Store with Microsoft's free MSIX Packaging Tool.
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    // Dispatchers.Main on the desktop is Swing's event thread.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    // The business cards' QR (the phone's own library, pure Java).
    implementation("com.google.zxing:core:3.5.3")
    // PDFs on the computer (1.8.4): every sheet kept as a file, its pages as pictures
    // (PdfFiles). Apache 2.0, pure Java; brings fontbox, pdfbox-io and commons-logging.
    implementation("org.apache.pdfbox:pdfbox:3.0.4")
    // The title bar follows the dark theme (DwmTitleBar): the same JNA the shared module already carries, named here too.
    implementation("net.java.dev.jna:jna:5.17.0")
    testImplementation("junit:junit:4.13.2")
}

// Only Windows' SQLite in the MSI (20 Oct): androidx.sqlite:sqlite-bundled carries its native
// library for five systems (Linux x64/arm64, macOS x64/arm64, Windows x64), 4.7 MB of them never
// loaded on Windows. On the Windows runner, which builds the MSI and runs the tests there, the
// app's runtime classpath gets a copy of that jar with the other systems' natives left out;
// every other jar passes through untouched. The Linux CI keeps the whole jar for its tests.
abstract class WindowsOnlySqlite : TransformAction<TransformParameters.None> {
    @get:InputArtifact abstract val input: Provider<FileSystemLocation>
    override fun transform(outputs: TransformOutputs) {
        val file = input.get().asFile
        if (!file.name.startsWith("sqlite-bundled")) { outputs.file(input); return }
        val out = outputs.file(file.nameWithoutExtension + "-windows.jar")
        ZipInputStream(file.inputStream().buffered()).use { zin ->
            ZipOutputStream(out.outputStream().buffered()).use { zout ->
                while (true) {
                    val e = zin.nextEntry ?: break
                    val keep = !e.name.startsWith("natives/") || e.name == "natives/" || e.name.startsWith("natives/windows_x64")
                    if (keep) { zout.putNextEntry(ZipEntry(e.name)); zin.copyTo(zout); zout.closeEntry() }
                }
            }
        }
    }
}
if (System.getProperty("os.name").orEmpty().startsWith("Windows")) {
    val windowsNatives = Attribute.of("roshankhata.windowsNatives", Boolean::class.javaObjectType)
    dependencies {
        attributesSchema { attribute(windowsNatives) }
        artifactTypes.getByName("jar") { attributes.attribute(windowsNatives, false) }
        registerTransform(WindowsOnlySqlite::class) {
            from.attribute(windowsNatives, false).attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, "jar")
            to.attribute(windowsNatives, true).attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, "jar")
        }
    }
    configurations.named("runtimeClasspath") { attributes.attribute(windowsNatives, true) }
}

compose.desktop {
    application {
        mainClass = "com.innovation313.roshankhata.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "Roshan Khata"
            // MSI versions are MAJOR.MINOR.BUILD with MAJOR above 0. The BUILD number is
            // stamped by CI (desktop.yml, the run number) so every MSI the owner downloads
            // installs over the last one: an MSI of the same version does not (21 Oct 2026).
            packageVersion = "1.20.0"
            vendor = "Innovation 313"
            description = "Roshan Khata - the shopkeeper's udhar khata"
            copyright = "Innovation 313"
            // java.sql for Room's driver plumbing; jdk.unsupported for SQLite's native loader.
            // jdk.localedata (21 Oct 2026, the critical review): without it the MSI's Java knew only
            // English, and Urdu, Arabic, Sindhi... month and day names, AM/PM and the date picker came out
            // in English. CI's full JDK always had it, so every test already ran with it.
            // java.net.http (23 Oct 2026): live sync's line to the relay (JdkLines) is the JDK's own WebSocket.
            // jdk.crypto.ec (23 Oct 2026, R06): the SunEC provider. On JDK 17 (the toolchain and the
            // runner's JDK) EC is a module of its own that jlink adds only when named; without it TLS
            // has no ECDHE suite and no key-share group, so every HTTPS/WSS call (relays, kill switch,
            // update check, the live line) failed in the handshake. JDK 22+ moved it into java.base
            // (JDK-8308398) and keeps the module as an empty, deprecated one. desktop.yml's
            // "Packaged runtime check" runs RuntimeSelfCheck inside the app image's own Java.
            // jdk.accessibility (22 Dec 2026): the Java Access Bridge, the only way a Windows screen reader (NVDA,
            // Narrator) reads the window; without the module there is no bridge to turn on.
            modules("java.sql", "jdk.unsupported", "java.logging", "jdk.localedata", "java.net.http", "jdk.crypto.ec", "jdk.accessibility")
            windows {
                menu = true
                menuGroup = "Innovation 313"
                shortcut = true
                perUserInstall = true
                // No folder question (21 Oct 2026): a per-user install into a folder of the
                // owner's choosing was the one way the update could land beside the old copy.
                dirChooser = false
                // Fixed for ever: Windows recognises a newer MSI as an upgrade of this app by it.
                upgradeUuid = "01886a20-ce3b-43ee-936c-7ee93f78839e"
                // The book icon (the phone's launcher icon, 18 Oct).
                iconFile.set(project.file("icons/roshan_khata.ico"))
            }
        }
    }
}

// The phone's own Home tile icons and their day/night colours, copied at build
// time (never by hand), so the computer's sections wear the same pictures.
val syncTileIcons by tasks.registering(Sync::class) {
    from(rootProject.file("app/src/main/res")) {
        include(
            "drawable/ic_tile_*.xml", "values/colors.xml", "values-night/colors.xml",
            // The header's glyphs (20 Oct redesign): the shop, the bell, the eye, the phone.
            "drawable/ic_storefront.xml", "drawable/ic_bell.xml", "drawable/ic_eye_open.xml",
            "drawable/ic_eye_closed.xml", "drawable/ic_phone.xml", "drawable/ic_search.xml",
            // The Fluent controls' glyphs (1.10.0): plus, more, print, PDF, calendar, close,
            // check, chevron, the gave/got arrows, edit, share — the phone's own white glyphs.
            "drawable/ic_add_plain.xml", "drawable/ic_more_vert.xml", "drawable/ic_print.xml",
            "drawable/ic_pdf_doc.xml", "drawable/ic_calendar.xml", "drawable/ic_close.xml",
            "drawable/ic_check_plain.xml", "drawable/ic_chevron_down.xml", "drawable/ic_chevron_right.xml",
            "drawable/ic_arrow_gave.xml", "drawable/ic_arrow_got.xml", "drawable/ic_edit.xml", "drawable/ic_share.xml",
            // The rail's own picture for every place (Marhala 2, 25 Oct 2026: eleven places shared one) and
            // the header's backup cloud — the phone's two-tone menu icons and one-colour glyphs.
            "drawable/ic_menu_home.xml", "drawable/ic_menu_help.xml", "drawable/ic_menu_duplicate.xml",
            "drawable/ic_qr_scan.xml", "drawable/ic_register_sales.xml", "drawable/ic_register_stock.xml",
            "drawable/ic_feature_stock.xml", "drawable/ic_truck.xml",
            "drawable/ic_list_all.xml", "drawable/ic_people.xml", "drawable/ic_seal_stamp.xml",
            "drawable/ic_shield_check.xml", "drawable/ic_tune.xml", "drawable/ic_feature_backup.xml",
            // The Khata page's tools (Marhala 4): WhatsApp, Filter, Order, Excel, choosing several.
            "drawable/ic_action_whatsapp.xml", "drawable/ic_filter_sliders.xml", "drawable/ic_sort_arrows.xml",
            "drawable/ic_download.xml", "drawable/ic_check_circle.xml",
            // Invoices (Marhala 4, part 5): delete beside the invoice's other actions.
            "drawable/ic_delete.xml",
            // Schema 43 (4 Nov 2026): a cashbook row's and a cheque's picture, and a party's private note.
            "drawable/ic_camera.xml", "drawable/ic_note_small.xml",
            // 8 Nov 2026 (the owner's test): the Calculator's Copy and Add to a khata wear their own glyphs.
            "drawable/ic_copy.xml", "drawable/ic_khata_add.xml",
            // Hudhud's panel (31 Dec 2026): Send on its round button, and the way back from his settings.
            "drawable/ic_hudhud_send.xml", "drawable/ic_arrow_back.xml",
            // His card's choices as rows, each with the glyph of its kind, and a face that is not on this computer (2 Jan 2027).
            "drawable/ic_hudhud_opt_*.xml", "drawable/ic_person.xml", "drawable/ic_image.xml",
            // The shop-type picker's twenty-five trade icons (TradeKit).
            "drawable/ic_trade_*.xml"
        )
    }
    into(layout.buildDirectory.dir("tileRes/tiles"))
}
sourceSets["main"].resources.srcDir(syncTileIcons.map { it.destinationDir.parentFile })

// The phone's invoice fonts and the Roshan Khata mark, copied at build time
// (never by hand): the ten invoice designs draw with them (Phase 10).
val syncPrintAssets by tasks.registering(Sync::class) {
    from(rootProject.file("app/src/main/res/font")) {
        include(
            "sora_variable.ttf", "manrope_regular.ttf", "manrope_bold.ttf", "playfair_display_variable.ttf",
            "ibm_plex_mono_regular.ttf", "ibm_plex_mono_bold.ttf",
            // Urdu business cards are set in Nastaliq, as on the phone.
            "noto_nastaliq_urdu.ttf",
            // The posters' Arabic-script greetings (عید مبارک), in calligraphy.
            "aref_ruqaa_bold.ttf"
        )
        into("fonts")
    }
    from(rootProject.file("app/src/main/assets")) { include("roshan_logo.png") }
    // Hudhud's learnt sense (about 365 KB), the phone's own file: the computer's typed Hudhud reads
    // /hudhud/sense.bin; without it he reads by his rules alone (16 Nov 2026, audit T23).
    from(rootProject.file("app/src/main/assets/hudhud")) {
        // kind.bin (about 350 KB): what kind of thing was said, read before the book is opened (24 Dec 2026, BC-3880).
        // meaning.bin (about 40 MB): the understanding model; without it the rules answer alone (2 Jan 2027).
        include("sense.bin", "kind.bin", "bird.pack", "meaning.bin")
        into("hudhud")
    }
    into(layout.buildDirectory.dir("printAssets"))
}
sourceSets["main"].resources.srcDir(syncPrintAssets)

// A failing test's own message in the log, so the workflow's annotation carries it
// (the log itself is not readable from outside).
tasks.withType<Test>().configureEach {
    // What the app's own Java takes on a 4 GB laptop (a quarter of the memory; the MSI sets no -Xmx), so
    // BigBookDesktopPerfTest reads the big book's backup with the room the owner's computer has, not
    // Gradle's 512 MB for a test (3 Nov 2026).
    maxHeapSize = "1g"
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStackTraces = false
    }
}
