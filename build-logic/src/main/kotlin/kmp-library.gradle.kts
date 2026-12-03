import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.multiplatform")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

kotlin {
    applyDefaultHierarchyTemplate()

    android {
        namespace = "io.tedd.cmp.hig" + path.removePrefix(":hig").replace(':', '.')
        compileSdk { version = release(libs.findVersion("compile-sdk").get().requiredVersion.toInt()) }
        minSdk = libs.findVersion("min-sdk").get().requiredVersion.toInt()
        if (project.file("src/commonTest").isDirectory) withHostTest { isIncludeAndroidResources = true }
        compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
    }

    iosArm64()
    iosSimulatorArm64()
    jvm("desktop") { compilerOptions.jvmTarget.set(JvmTarget.JVM_17) }
    js { browser() }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs { browser() }

    sourceSets {
        commonTest.dependencies { implementation(kotlin("test")) }
        create("skikoMain") {
            dependsOn(commonMain.get())
            iosMain.get().dependsOn(this)
            getByName("desktopMain").dependsOn(this)
            jsMain.get().dependsOn(this)
            getByName("wasmJsMain").dependsOn(this)
        }
    }
}
