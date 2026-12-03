plugins {
    id("kmp-library")
    id("kmp-publish")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    android { androidResources { enable = true } }
    sourceSets {
        commonMain.dependencies {
            api(projects.glass.engine)
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.compose.foundation)
            implementation(compose.components.resources)
        }
        create("javaMain") {
            dependsOn(commonMain.get())
            getByName("androidMain").dependsOn(this)
            getByName("desktopMain").dependsOn(this)
        }
        getByName("desktopTest").dependencies {
            implementation(kotlin("test"))
            implementation(compose.desktop.currentOs)
        }
    }
}

compose.resources {
    packageOfResClass = "io.tedd.cmp.hig.tokens.res"
}

tasks.withType<Test>().configureEach {
    if (name == "desktopTest") {
        systemProperty("hig.nativeGoldenDir", rootProject.file("goldens/ios-native").absolutePath)
        systemProperty("hig.renderDir", layout.buildDirectory.dir("shape-render").get().asFile.absolutePath)
    }
}

mavenPublishing {
    coordinates(artifactId = "hig-tokens")
    pom {
        name.set("teddcmphig HIG Tokens")
        description.set("Apple HIG design tokens (colors, motion, shapes, material fills) for Compose Multiplatform.")
    }
}
