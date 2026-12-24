pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    // 依赖仓库只认本块声明（项目级 repositories 一律不生效）。
    // 用 PREFER_SETTINGS 而非 FAIL_ON_PROJECT_REPOS：Kotlin/Wasm 工具链任务
    // （Node.js / Yarn / Binaryen 下载）解析期会临时往根工程挂一个 ivy 下载仓库再移除，
    // FAIL_ON_PROJECT_REPOS 会把它直接拦成构建失败——这里改为忽略项目级仓库、统一在下方登记。
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        // :freshui:web 的 Kotlin/Wasm 工具链下载源（按模块坐标精确过滤，不参与常规依赖解析）
        ivy("https://nodejs.org/dist") {
            name = "NodeJsDist"
            patternLayout { artifact("v[revision]/[artifact](-v[revision]-[classifier]).[ext]") }
            metadataSources { artifact() }
            content { includeModule("org.nodejs", "node") }
        }
        ivy("https://github.com/yarnpkg/yarn/releases/download") {
            name = "YarnDist"
            patternLayout { artifact("v[revision]/[artifact](-v[revision]).[ext]") }
            metadataSources { artifact() }
            content { includeModule("com.yarnpkg", "yarn") }
        }
        ivy("https://github.com/WebAssembly/binaryen/releases/download") {
            name = "BinaryenDist"
            patternLayout { artifact("version_[revision]/binaryen-version_[revision]-[classifier].[ext]") }
            metadataSources { artifact() }
            content { includeModule("com.github.webassembly", "binaryen") }
        }
    }
}

rootProject.name = "Classpp"
include(":app")
include(":freshui")
// FreshUI 展示画廊网页（:freshui:web，目录 freshui/web）：Kotlin/Wasm 目标直接编译 freshui 源码，用 Compose 渲染到浏览器。
// 嵌套路径 :freshui:web 的默认工程目录即 freshui/web，无需另指 projectDir；:freshui 本体仍是纯 Android 库
include(":freshui:web")
// 独立 consumer 编译探针：只依赖 :freshui，验证库公开 API 的第三方类型随 api 传递
include(":consumer-check")
// Baseline Profile 规则生成与 Macrobenchmark 启动基准测量（仅本机连设备时运行）
include(":baselineprofile")

// Haze fork（E:\VibeCoding\Freshaze，分支 fork/detached-sampling）以 composite build 接入：
// 三个 Haze 坐标（haze / haze-blur / haze-glass）的依赖解析替换为 fork 源码工程
includeBuild("../Freshaze") {
    dependencySubstitution {
        substitute(module("dev.chrisbanes.haze:haze")).using(project(":haze"))
        substitute(module("dev.chrisbanes.haze:haze-blur")).using(project(":haze-blur"))
        substitute(module("dev.chrisbanes.haze:haze-glass")).using(project(":haze-glass"))
    }
}
