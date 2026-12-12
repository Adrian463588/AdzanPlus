import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":core-prayer"))
    implementation(project(":core-astronomy"))
    implementation(project(":shared"))

    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(compose.foundation)
    implementation(compose.ui)
    implementation(compose.runtime)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.jna)
    implementation(libs.jna.platform)
    implementation(libs.jlayer)

    testImplementation(kotlin("test"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

tasks.processResources {
    from(rootProject.file("app/src/main/res/raw")) {
        into("audio")
        include("*.mp3")
    }
}

compose.desktop {
    application {
        mainClass = "com.adzannotif.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Dmg, TargetFormat.Deb)
            packageName = "AdzanNotif Desktop"
            packageVersion = "2.3.2"
            description = "Offline-first Islamic prayer times, Adhan alerts, desktop widgets, and astronomical observatory"
            vendor = "AdzanNotif"
            if (System.getProperty("os.name").lowercase().contains("linux")) {
                outputBaseDir.set(project.layout.buildDirectory.dir("compose/linux-binaries"))
            }

            modules(
                "java.desktop",
                "java.logging",
                "java.naming",
                "java.net.http",
                "java.sql",
                "jdk.crypto.ec",
                "jdk.unsupported",
            )

            windows {
                menuGroup = "AdzanNotif"
                shortcut = true
                perUserInstall = true
                upgradeUuid = "38D5B4E2-8B1C-4E12-9F50-1A7D2C6E4B91"
                iconFile.set(project.file("src/main/resources/icons/app_icon.ico"))
            }

            macOS {
                bundleID = "com.adzannotif.desktop"
                iconFile.set(project.file("src/main/resources/icons/app_icon.png"))
            }

            linux {
                packageName = "adzanotif-desktop"
                debMaintainer = "noreply@adzannotif.local"
                menuGroup = "Utility"
                appCategory = "Utility"
                shortcut = true
                debPackageVersion = "2.3.2"
                iconFile.set(project.file("src/main/resources/icons/app_icon.png"))
            }
        }
    }
}

tasks.register("packageNsis") {
    group = "compose desktop"
    description = "Packages the Windows distributable image into a single NSIS setup .exe bundle."
    dependsOn("createDistributable")

    val nsisDir = layout.buildDirectory.dir("compose/binaries/main/nsis")
    val appImageDir = layout.buildDirectory.dir("compose/binaries/main/app/AdzanNotif Desktop")
    val nsiScript = layout.projectDirectory.file("packaging/windows/installer.nsi")
    val iconFile = layout.projectDirectory.file("src/main/resources/icons/app_icon.ico")

    inputs.dir(appImageDir)
    inputs.file(nsiScript)
    outputs.file(nsisDir.map { it.file("AdzanNotif-Desktop-2.3.2-setup.exe") })

    doLast {
        val localAppData = System.getenv("LOCALAPPDATA")
        val candidates = listOfNotNull(
            System.getenv("MAKENSIS_PATH")?.takeIf { it.isNotBlank() },
            localAppData?.let { "$it\\tauri\\NSIS\\makensis.exe" },
            "C:\\Program Files (x86)\\NSIS\\makensis.exe",
            "C:\\Program Files\\NSIS\\makensis.exe",
            "makensis",
        )
        val makensis = candidates.firstOrNull { path ->
            path == "makensis" || file(path).exists()
        } ?: error("makensis.exe not found. Set MAKENSIS_PATH or install NSIS.")

        val outFolder = nsisDir.get().asFile
        outFolder.mkdirs()
        val outFile = outFolder.resolve("AdzanNotif-Desktop-2.3.2-setup.exe")

        val proc = ProcessBuilder(
            makensis,
            "/V2",
            "/DAPP_VERSION=2.3.2",
            "/DSOURCE_DIR=${appImageDir.get().asFile.absolutePath}",
            "/DOUT_FILE=${outFile.absolutePath}",
            "/DICON_FILE=${iconFile.asFile.absolutePath}",
            nsiScript.asFile.absolutePath,
        ).inheritIO().start()
        val exitCode = proc.waitFor()
        if (exitCode != 0) {
            error("makensis failed with exit code $exitCode")
        }
    }
}

tasks.register<Zip>("packagePortableZip") {
    group = "compose desktop"
    description = "Packages the Windows standalone distributable image as a portable ZIP archive."
    dependsOn("createDistributable")
    from(layout.buildDirectory.dir("compose/binaries/main/app/AdzanNotif Desktop")) {
        into("AdzanNotif-Desktop-2.3.2")
    }
    destinationDirectory.set(layout.buildDirectory.dir("compose/binaries/main/portable"))
    archiveFileName.set("AdzanNotif-Desktop-2.3.2-win64-portable.zip")
}
