plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.fangyi.classpp"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.fangyi.classpp"
        minSdk = 24
        targetSdk = 37
        versionCode = 9
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

// 组合性能诊断：默认不生成报告（零额外构建开销）。需要时用
// ./gradlew :app:compileDebugKotlin -PcomposeCompilerReports 输出到
// build/compose_compiler（*-composables.txt / *-classes.txt / *-module.json），
// 用于核对 SettingsHomePage / WeekPage / DayDateContent / CourseCard 等的 skippable 与稳定性
composeCompiler {
    // 数据层模型的稳定性声明（compose-stability.conf，一行一个 FQCN 模式，格式不允许注释）：
    // Todo / CourseEntry / Schedule 等全是纯 val 的 data class，集合只整体替换不原地改，
    // 但编译器对 List 字段一律判 Uncertain，卡片作用域只能按引用比较、数据一动就整列重排。
    // 走配置文件而不是给 data/model 加 @Immutable，数据层才能继续零 androidx 依赖
    //（分层口径见 docs/AGENTS.md）。条目失效守卫见 ArchitectureGuardTest。
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf"))
    if (providers.gradleProperty("composeCompilerReports").isPresent) {
        reportsDestination.set(layout.buildDirectory.dir("compose_compiler"))
        metricsDestination.set(layout.buildDirectory.dir("compose_compiler"))
    }
}

dependencies {
    implementation(project(":freshui"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // 首页「今日课程」小组件（Glance）：卡片/行渲染见 ui/widget，取色与字号仍走 ui/theme
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.haze.core)
    implementation(libs.haze.blur)
    implementation(libs.kyant.shapes)
    implementation(libs.kyant.backdrop)
    implementation(libs.coil.compose)
    implementation(libs.androidx.exifinterface)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.markdown.renderer.m3)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    // Glance 小组件的 IDE 预览（Android Studio Koala Feature Drop+），仅 debug 构建引入
    debugImplementation(libs.androidx.glance.preview)
    debugImplementation(libs.androidx.glance.appwidget.preview)
}