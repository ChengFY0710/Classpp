plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.fangyi.classpp"
    compileSdk {
        // backdrop 2.0.2 要求 compileSdk ≥ 37.2（compose 1.13.1 要求 37.1），四个模块同口径
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.fangyi.classpp"
        minSdk = 24
        targetSdk = 37
        versionCode = 10
        versionName = "1.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
        // Baseline Profile 插件的采集变体。AGP 9 的 optimization DSL 优先于 isMinifyEnabled：
        // 插件默认只把 nonMinifiedRelease 的 isMinifyEnabled 置 false，R8 仍会执行并把规则
        // 记录成混淆名，插件后续的规则重写无法把它映射回 release。这里预创建该变体并显式
        // 关闭 optimization；插件检测到已存在后会跳过自己的默认配置，因此 profileable /
        // debuggable / signing 等属性按插件同一套值一并补齐。
        create("nonMinifiedRelease") {
            initWith(getByName("release"))
            optimization {
                enable = false
            }
            isMinifyEnabled = false
            isShrinkResources = false
            isDebuggable = false
            isJniDebuggable = false
            isProfileable = true
            enableAndroidTestCoverage = false
            enableUnitTestCoverage = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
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

// Baseline Profile 消费端：生成结果（本机连设备跑 :baselineprofile 的采集测试）写回
// app/src/release/generated/baselineProfiles 并随源码提交，日常构建只合并已提交的规则，
// 不再触发采集。
baselineProfile {
    saveInSrc = true
    // 只保留应用自身规则：依赖库的 profile 由 AGP 从 AAR 合并，落盘里再带一份会让
    // 生成文件膨胀数倍且难以审阅。com.fangyi.** 同时覆盖 :app 与 :freshui 两个模块
    //（freshui 组件编译进 app，属于应用自身代码）。
    filter {
        include("com.fangyi.**")
    }
    // 只生成 baseline profile；startup profile 按上面的理由不生成，关掉对应告警
    warnings {
        noStartupProfileRulesGenerated = false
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
    baselineProfile(project(":baselineprofile"))
    implementation(project(":freshui"))
    implementation(libs.androidx.profileinstaller)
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

// Profile 合并守卫：release 的 merged_art_profile 必须包含应用自身规则。
// 生成文件缺失/未被 AGP 拾取时 assembleRelease 直接失败，避免静默退化成「只有库 profile」。
val mergedReleaseArtProfile = layout.buildDirectory.file(
    "intermediates/merged_art_profile/release/mergeReleaseArtProfile/baseline-prof.txt",
)
val checkBaselineProfile = tasks.register("checkBaselineProfile") {
    group = "verification"
    description = "Asserts the merged release ART profile contains com.fangyi app rules"
    dependsOn("mergeReleaseArtProfile")
    val profileFile = mergedReleaseArtProfile.map { it.asFile }
    inputs.file(profileFile)
    doLast {
        val file = profileFile.get()
        check(file.isFile) {
            "Baseline profile not found at ${file.absolutePath}. " +
                "Run ./gradlew :app:generateReleaseBaselineProfile and commit the generated rules."
        }
        val appRuleCount = file.useLines { lines -> lines.count { it.contains("com/fangyi/") } }
        logger.lifecycle("checkBaselineProfile: com.fangyi rules = $appRuleCount")
        check(appRuleCount > 0) {
            "Baseline profile contains no com.fangyi rules; app classes are uncovered. " +
                "Run ./gradlew :app:generateReleaseBaselineProfile and commit " +
                "app/src/release/generated/baselineProfiles/baseline-prof.txt."
        }
    }
}
// assembleRelease 由 AGP 在项目评估后注册，用 matching 延迟接线（tasks.named 此刻还找不到）
tasks.matching { it.name == "assembleRelease" }.configureEach {
    dependsOn(checkBaselineProfile)
}