plugins {
    id("kmp-library")
    id("kmp-publish")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    compilerOptions.optIn.add("io.tedd.cmp.hig.glass.ExperimentalGlassApi")
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs { binaries.executable() }
    android {
        withDeviceTest { instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
    }
    sourceSets {
        commonMain.dependencies {
            api(projects.hig.tokens)
            api(projects.hig.icons)
            implementation("org.jetbrains.compose.ui:ui-backhandler:${libs.versions.compose.get()}")
        }
        getByName("androidMain").dependencies { implementation(libs.androidx.window) }
        getByName("desktopTest").dependencies {
            implementation(kotlin("test"))
            implementation(compose.desktop.currentOs)
            implementation("org.jetbrains.compose.ui:ui-test:${libs.versions.compose.get()}")
        }
        getByName("wasmJsTest").dependencies {
            implementation("org.jetbrains.compose.ui:ui-test:${libs.versions.compose.get()}")
        }
        getByName("iosTest").dependencies {
            implementation("org.jetbrains.compose.ui:ui-test:${libs.versions.compose.get()}")
        }
        getByName("androidHostTest") {
            kotlin.srcDir("src/androidDeviceTest/kotlin/glassshot")
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.robolectric)
                implementation(libs.activity.compose)
                implementation(libs.androidx.test.core)
                implementation(libs.androidx.test.junit)
                implementation("org.jetbrains.compose.ui:ui-test-junit4:${libs.versions.compose.get()}")
            }
        }
        getByName("androidDeviceTest").dependencies {
            implementation(kotlin("test"))
            implementation(libs.activity.compose)
            implementation(libs.androidx.test.runner)
            implementation(libs.androidx.test.core)
            implementation(libs.androidx.test.junit)
            implementation("org.jetbrains.compose.ui:ui-test-junit4:${libs.versions.compose.get()}")
        }
    }
}

tasks.matching { it.name == "copyAndroidDeviceTestComposeResourcesToAndroidAssets" }.configureEach { enabled = false }

tasks.withType<Test>().configureEach {
    if (name == "testAndroidHostTest") {
        systemProperty("robolectric.enabledSdks", providers.gradleProperty("robolectricSdks").getOrElse("31,33"))
        systemProperty("glassshot.outDir", layout.buildDirectory.dir("glass-shots").get().asFile.absolutePath)
        outputs.upToDateWhen { false }
        testLogging { events("passed", "skipped", "failed"); showStandardStreams = true }
    }
    if (name == "desktopTest") {
        systemProperty("hig.goldenDir", rootProject.file("goldens/desktop").absolutePath)
        providers.gradleProperty("fitTint").orNull?.let { systemProperty("fitTint", it) }
        systemProperty("hig.recordGoldens", providers.gradleProperty("recordGoldens").isPresent.toString())
        systemProperty("hig.reportDir", layout.buildDirectory.dir("snapshot-reports").get().asFile.absolutePath)
        outputs.upToDateWhen { false }
    }
}

mavenPublishing {
    coordinates(artifactId = "hig-components")
    pom {
        name.set("teddcmphig HIG Components")
        description.set("Apple HIG-style Liquid Glass UI components for Compose Multiplatform.")
    }
}
