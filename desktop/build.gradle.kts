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
            packageVersion = "2.3.0"
            description = "Offline-first Islamic prayer times, Adhan alerts, desktop widgets, and astronomical observatory"
            vendor = "AdzanNotif"

            modules(
                "java.desktop",
                "java.logging",
                "java.naming",
                "java.sql",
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
                debMaintainer = "AdzanNotif <noreply@adzannotif.local>"
                menuGroup = "Utility"
                iconFile.set(project.file("src/main/resources/icons/app_icon.png"))
            }
        }
    }
}
