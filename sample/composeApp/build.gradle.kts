import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    id("kmp-library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    compilerOptions.optIn.add("io.tedd.cmp.hig.glass.ExperimentalGlassApi")
    iosArm64 { binaries.framework { baseName = "ComposeApp"; isStatic = true; export(projects.hig.components) } }
    iosSimulatorArm64 { binaries.framework { baseName = "ComposeApp"; isStatic = true; export(projects.hig.components) } }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "composeApp"
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.glass.engine)
            implementation(projects.hig.tokens)
            api(projects.hig.components)
            implementation(projects.hig.icons)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
        }
        getByName("desktopMain").dependencies { implementation(compose.desktop.currentOs) }
    }
}

compose.desktop {
    application {
        mainClass = "io.tedd.cmp.hig.sample.MainKt"
        nativeDistributions {
            packageName = "teddcmphig"
            macOS { iconFile.set(project.file("icons/icon.icns")) }
            windows { iconFile.set(project.file("icons/icon.ico")) }
            linux { iconFile.set(project.file("icons/icon.png")) }
        }
    }
}

val desktopMain = kotlin.targets.getByName("desktop").compilations.getByName("main")
tasks.register<JavaExec>("renderGoldens") {
    group = "verification"
    description = "헤드리스 골든 장면 렌더: -Pout=<dir> -Pdensity=3 -Pvariant=regular|clear|tint|none -Pscenes=a,b"
    dependsOn(desktopMain.compileTaskProvider)
    classpath = files(desktopMain.output.allOutputs, desktopMain.runtimeDependencyFiles)
    mainClass = "io.tedd.cmp.hig.sample.GoldenRenderKt"
    jvmArgs("-Djava.awt.headless=true")
    args(
        providers.gradleProperty("out").getOrElse(layout.buildDirectory.dir("goldens").get().asFile.path),
        providers.gradleProperty("density").getOrElse("3"),
        providers.gradleProperty("variant").getOrElse("regular"),
    )
    args(providers.gradleProperty("scenes").map { it.split(',') }.getOrElse(emptyList()))
}
