plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.tedd.cmp.hig.sample"
    compileSdk { version = release(libs.versions.compile.sdk.get().toInt()) }
    defaultConfig {
        applicationId = "io.tedd.cmp.hig.sample"
        minSdk = libs.versions.min.sdk.get().toInt()
        targetSdk = libs.versions.compile.sdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
    }
    buildTypes {
        create("benchmark") {
            initWith(getByName("release"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
}

dependencies {
    implementation(projects.sample.composeApp)
    implementation(projects.glass.engine)
    implementation(projects.hig.tokens)
    implementation(projects.hig.components)
    implementation(libs.activity.compose)
}
