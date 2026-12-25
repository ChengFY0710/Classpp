plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

// 公开 API 收口：public 声明必须显式写出可见性与返回类型，避免无意扩大对外面。
// 存量声明暂以 warning 起步（新增 public API 不应再引入告警），清零后再切 strict。
kotlin {
    explicitApiWarning()
}

android {
    namespace = "com.fangyi.freshui"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }
}

// 与 :app 同一口径的组合性能诊断开关：默认不生成报告（零额外构建开销），需要时
// ./gradlew :freshui:compileDebugKotlin -PcomposeCompilerReports 输出到
// build/compose_compiler。库内的 OverlaySheet / motion / 滚轮是每帧成本最高的地方，
// 此前从未被测过（见《优化指导-流畅度复查与增量优化-2026-12-01》§2.1 验收口径）
composeCompiler {
    if (providers.gradleProperty("composeCompilerReports").isPresent) {
        reportsDestination.set(layout.buildDirectory.dir("compose_compiler"))
        metricsDestination.set(layout.buildDirectory.dir("compose_compiler"))
    }
}

dependencies {
    // 组件签名会暴露 Compose 类型（Modifier / Color / @Composable），必须 api：
    // 宿主拿到的是库的公开 API，implementation 会让宿主编译期取不到这些类型。
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.foundation)
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.animation)
    api(libs.androidx.lifecycle.runtime.compose)

    // 组件公开签名直接暴露第三方类型（glassSurface / PopupGlassCard / PopupMenuPopup 等的 HazeState、
    // Shape.kt 的 RoundedRectangle 系与 glassSurface 接受的 kyant Shape、hazeGlassStyle 返回的
    // GlassStyle（内部映射为 ContinuousCurvatureShape 圆弧光学形状）、hazeSources/hazeTopBarStyle 的
    // HazeState/HazeBlurStyle、OverlaySheet 的玻璃 CompositionLocal），必须 api：
    // 宿主编译期要能解析这些类型，implementation 只靠 app 重复声明才侥幸通过。
    // 守卫见 :consumer-check 编译探针。
    api(libs.haze.core)
    api(libs.haze.blur)
    api(libs.haze.glass)
    api(libs.kyant.shapes)
    implementation(libs.androidx.compose.ui.tooling.preview)
    // AiChatInputBar 的待发送图片缩略图：AsyncImage 只在实现体里用，不进公开签名
    implementation(libs.coil.compose)
    // BackHandlerHidesKeyboard 的 BackHandler：只在实现体里调用，不进公开签名
    implementation(libs.androidx.activity.compose)

    testImplementation(libs.junit)
    // FreshShowcase（src/debug）的预览渲染靠它；release AAR 不含 preview 与 tooling
    debugImplementation(libs.androidx.compose.ui.tooling)
}
