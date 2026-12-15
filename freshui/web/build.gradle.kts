import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    // Kotlin Gradle 插件已由根工程 plugins 块（kotlin.compose）载入 classpath，这里不能再带版本
    id("org.jetbrains.kotlin.multiplatform")
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

// FreshUI 展示画廊网页（:freshui:web，目录 freshui/web）：Kotlin/Wasm 直接编译 :freshui 的源码
// （主库 + src/debug 陈列），用 Compose Multiplatform 渲染到浏览器 canvas。:freshui 本身仍是纯 Android 库，不改一行。
//
// 复用口径：
// - `../src/main/java`：组件、主题、动效、图标全部原样参与 wasm 编译（相对本模块目录 freshui/web）；
// - `../src/debug/java`：六组 Gallery（@Preview 陈列）原样复用，Web 只提供 @Preview 注解垫片；
// - `src/wasmJsMain/kotlin/compat/`：Android 专属 API 的最小 Web 兼容层（R / stringResource / Font /
//   BackHandler / Context / Build 等），让库源码不经分支即可编译；
// - `src/wasmJsMain/kotlin/web/`：画廊页面本身（壳、导航、主题切换），只消费 FreshUI 公开组件与 token。
//
// 文案与字体字节由 `tools/gen_web_resources.py` 从 `freshui/src/main/res` 生成到 `generated/`。
kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "freshuiGallery"
        browser {
            commonWebpackConfig {
                outputFileName = "freshuiGallery.js"
            }
        }
        binaries.executable()
    }

    sourceSets {
        wasmJsMain {
            kotlin.srcDir("../src/main/java")
            kotlin.srcDir("../src/debug/java")
            // TiltParallax 是纯 Android 重力传感器视差（无其他 freshui 文件引用、也不在陈列里）：
            // 源码里直接用 JVM 专属的 @Volatile，wasm 侧不参与编译。
            kotlin.exclude("**/motion/TiltParallax.kt")
            // theme/Fonts.kt 的 Android 版无法在 Web 提供非系统字族；由
            // compat/com/fangyi/freshui/theme/WebFonts.kt 同名替代（FreshSans = MiSans）。
            kotlin.exclude("**/theme/Fonts.kt")
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.ui)
                implementation(compose.animation)
                // 与 :freshui 的 api 依赖同版本：玻璃材质、连续曲率形状在多平台上都有 wasmJs 变体
                implementation(libs.haze.core)
                implementation(libs.haze.blur)
                implementation(libs.haze.glass)
                implementation(libs.kyant.shapes)
                // TiltParallax 用到 androidx.lifecycle.compose.LocalLifecycleOwner（JetBrains 多平台版）
                implementation(libs.jetbrains.lifecycle.runtime.compose)
            }
        }
    }
}
