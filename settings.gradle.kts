enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    includeBuild("build-logic")
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositories { google(); mavenCentral() }
}
rootProject.name = "tedcmphig"
include(
    ":glass:engine",
    ":hig:tokens",
    ":hig:icons",
    ":hig:components",
    ":sample:composeApp",
    ":sample:androidApp",
    ":tools:icons",
)
