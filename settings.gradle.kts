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
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Classpp"
include(":app")
include(":freshui")
// 独立 consumer 编译探针：只依赖 :freshui，验证库公开 API 的第三方类型随 api 传递
include(":consumer-check")
// Baseline Profile 规则生成与 Macrobenchmark 启动基准测量（仅本机连设备时运行）
include(":baselineprofile")
