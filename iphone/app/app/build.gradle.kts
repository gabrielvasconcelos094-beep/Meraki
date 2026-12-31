plugins { id("org.jetbrains.kotlin.multiplatform"); id("org.jetbrains.kotlin.plugin.compose"); id("org.jetbrains.kotlin.plugin.serialization"); id("org.jetbrains.compose") }
@OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
kotlin {
    js { outputModuleName = "meraki"; browser { testTask { enabled = false } }; binaries.executable() }
    wasmJs { outputModuleName = "meraki"; browser { testTask { enabled = false } }; binaries.executable() }
    applyDefaultHierarchyTemplate()
    sourceSets { val webMain by getting { dependencies {
        implementation("org.jetbrains.androidx.navigationevent:navigationevent-compose:1.1.0")
        implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
        implementation("org.jetbrains.compose.material3:material3:1.13.0")
        implementation("org.jetbrains.compose.ui:ui:1.13.0")
        implementation("org.jetbrains.kotlinx:kotlinx-browser:0.5.0")
        implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    } } }
}
kotlin { compilerOptions { freeCompilerArgs.add("-Xallow-kotlin-package") } }
