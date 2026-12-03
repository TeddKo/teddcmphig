plugins {
    id("kmp-library")
    id("kmp-publish")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    sourceSets {
        commonMain.dependencies { api(libs.compose.ui) }
    }
}

mavenPublishing {
    coordinates(artifactId = "hig-icons")
    pom {
        name.set("teddcmphig HIG Icons")
        description.set("HIG-style vector icon set for Compose Multiplatform.")
    }
}
