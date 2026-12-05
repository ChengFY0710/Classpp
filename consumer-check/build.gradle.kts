plugins {
    alias(libs.plugins.android.library)
}

// 独立 consumer 编译测试：只依赖 :freshui，**不**声明 haze / kyant 任何依赖。
// 若 :freshui 把公开签名里出现的第三方类型（dev.chrisbanes.haze.*、com.kyant.**）
// 降回 implementation，本模块编译期将解析不到这些类型，compileDebugKotlin 即失败——
// 以此守住「公开 API 暴露的第三方类型必须以 api 传递」的约束（issue：库公开 API
// 泄露第三方类型，依赖却声明为 implementation）。
android {
    namespace = "com.fangyi.consumercheck"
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
}

dependencies {
    implementation(project(":freshui"))
}
