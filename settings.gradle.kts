// 2026-12-16：GitHub Actions 共享出口打 Maven Central 频繁 429（发版/CI 多次失败），
// 在 Maven Central 之前加阿里云镜像作为主源，mavenCentral 保留为回退（镜像缺包/滞后时兜底）。
pluginManagement {
    repositories {
        google()
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        mavenCentral()
        maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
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
