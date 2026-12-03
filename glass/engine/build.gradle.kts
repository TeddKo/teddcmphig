plugins {
    id("kmp-library")
    id("kmp-publish")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    compilerOptions.optIn.add("io.tedd.cmp.hig.glass.ExperimentalGlassApi")
    sourceSets {
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.compose.foundation)
        }
        getByName("desktopTest").dependencies { implementation(compose.desktop.currentOs) }
    }
}

mavenPublishing {
    coordinates(artifactId = "glass-engine")
    pom {
        name.set("teddcmphig Glass Engine")
        description.set("Kotlin Multiplatform Liquid Glass rendering engine for Compose Multiplatform.")
    }
}
