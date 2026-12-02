plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.1.0"
    id("org.jetbrains.intellij.platform") version "2.0.1"
}

group = property("pluginGroup").toString()
version = property("pluginVersion").toString()

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        intellijIdeaCommunity("2024.2.4")
        bundledPlugin("com.intellij.java")
        instrumentationTools()
    }
    implementation("com.google.code.gson:gson:2.10.1")
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(21)
}

intellijPlatform {
    pluginConfiguration {
        id.set("com.gitlab.mr.counter")
        name.set("GitLab Merge Request Counter")
        version.set(property("pluginVersion").toString())
        vendor {
            name.set("GitLab Counter Team")
        }
        description.set("""
            Zeigt die Anzahl deiner offenen GitLab Merge Requests in der Statusleiste von IntelliJ IDEA an,
            mit Farbindikator (Ampelsystem) und direktem Dropdown-Popup für schnellen Zugriff.
        """.trimIndent())
        changeNotes.set("Version 1.1.0: Filter options to exclude already approved MRs and Drafts/WIP.")
        ideaVersion {
            sinceBuild.set(property("pluginSinceBuild").toString())
            untilBuild.set(provider { null })
        }
    }
}
