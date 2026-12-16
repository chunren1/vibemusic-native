// 2026-12-16：GitHub Actions 共享出口打 Maven Central 频繁 429（发版/CI 多次失败）。
// 依赖解析在 mavenCentral 前加阿里云镜像作主源，mavenCentral 保留回退（镜像缺包/滞后时兜底）。
// 注：pluginManagement 不动 —— 实测把镜像加进插件仓库会让插件 marker（Kotlin/AGP）解析失败，
// 插件仍走原来的 google/mavenCentral/gradlePluginPortal。
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        mavenCentral()
    }
}
rootProject.name = "VibeMusic"
include(":app")
