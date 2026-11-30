plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.fangyi.freshui"
    compileSdk {
        version = release(37)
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

dependencies {
    // 组件签名会暴露 Compose 类型（Modifier / Color / @Composable），必须 api：
    // 宿主拿到的是库的公开 API，implementation 会让宿主编译期取不到这些类型。
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.foundation)
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.animation)
    api(libs.androidx.lifecycle.runtime.compose)

    // 仅出现在实现体（Modifier.hazeSource / drawBackdrop / 形状封装都在库内），用 implementation
    implementation(libs.haze.core)
    implementation(libs.haze.blur)
    implementation(libs.kyant.shapes)
    implementation(libs.kyant.backdrop)
    implementation(libs.androidx.compose.ui.tooling.preview)
    // AiChatInputBar 的待发送图片缩略图：AsyncImage 只在实现体里用，不进公开签名
    implementation(libs.coil.compose)
    // BackHandlerHidesKeyboard 的 BackHandler：只在实现体里调用，不进公开签名
    implementation(libs.androidx.activity.compose)

    testImplementation(libs.junit)
    // FreshShowcase（src/debug）的预览渲染靠它；release AAR 不含 preview 与 tooling
    debugImplementation(libs.androidx.compose.ui.tooling)
}
