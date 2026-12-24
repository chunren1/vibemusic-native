plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.cyk666.vibemusic"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.cyk666.vibemusic"
        minSdk = 26
        targetSdk = 35
        versionCode = 152
        versionName = "3.2.16-ai"
    }

    // 只有真正打包/签名 Release 的任务才强制要求 keystore 密码；
    // lintRelease / testReleaseUnitTest 只检查代码，无密钥环境也必须能跑。
    val releasePackagingTasks = setOf(
        "assemblerelease", "bundlerelease", "packagerelease",
        "signreleasewithapksigner", "validatesigningrelease"
    )
    val wantsRelease = gradle.startParameter.taskNames.any {
        it.substringAfterLast(':').lowercase() in releasePackagingTasks
    }
    val releaseKeystorePassword = System.getenv("VIBEMUSIC_KEYSTORE_PASSWORD")
        ?: if (wantsRelease) throw GradleException(
            "VIBEMUSIC_KEYSTORE_PASSWORD env not set: " +
                "export it with the release keystore password before assembling a release build"
        ) else "debug-placeholder-only"
    signingConfigs {
        create("release") {
            storeFile = file(
                System.getenv("VIBEMUSIC_KEYSTORE_PATH")
                    ?: "/home/user/.dsh/keystores/vibemusic-native-release.jks"
            )
            storePassword = releaseKeystorePassword
            keyAlias = "vibemusic"
            keyPassword = releaseKeystorePassword
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // Lint 门禁（CI release.yml 的 "Lint (release gate)" 步骤跑 lintRelease）。
    // 2026-10-22 首次接入时实测 80 errors / 50 warnings（历史债，如 NewApi），直接开必红。
    // 策略：历史问题一次性快照进 lint-baseline.xml；abortOnError 保持 true，
    // 因此**新增**的 error 立刻中断构建，旧债不阻塞发版。
    // 修掉旧债后请跑 `./gradlew updateLintBaseline` 收缩基线，不要手工编辑该文件。
    lint {
        baseline = file("lint-baseline.xml")
        abortOnError = true
        checkReleaseBuilds = true
        // GradleDependency 只报"有新版本可用"，而且把**旧版本号写进 message**——
        // baseline 按 message 匹配，所以每次依赖升级都会让整批条目失效、冒出成堆
        // 新 warning（2026-10-29 升 media3 1.9.4 后实测 8 条）。上游发新版也会同样失效。
        // 版本升级在本仓库由 AGENTS.md（工具链冻结）+ `scripts/verify-deps.sh`
        // （断言 minCompileSdk ≤ compileSdk）管，不靠 lint 提示；关掉换取确定性的 lint 输出。
        disable += "GradleDependency"
        // 同理会腐化：message 里写着"比 8.13 新的版本是 8.14.6"，升一次 Gradle 就失效，
        // 上游发新版也会失效。工具链版本由 AGENTS.md + scripts/verify-deps.sh 管。
        disable += "AndroidGradlePluginVersion"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Robolectric 在测试**运行时**自己下载 nativeruntime-dist-compat；
                // GitHub Actions 共享出口打 Maven Central 频繁 429（3.2.6 连续三次发版失败）。
                // 指到阿里云镜像（同一份 jar，HTTP 200 已验证），避免 CI 被上游限流卡住。
                it.systemProperty("robolectric.dependency.repo.url", "https://maven.aliyun.com/repository/public")
                it.systemProperty("robolectric.dependency.repo.id", "aliyun")
                // 2026-12-16：全量单测（1288 例、含 Compose UI 测试）串行约 11 分钟；
                // 按核数并行分片（上限 4，避免 Robolectric 内存峰值把机器打满）。
                it.maxParallelForks = Runtime.getRuntime().availableProcessors().coerceAtMost(4)
            }
        }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(project.layout.projectDirectory.file("compose-stability.conf"))
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.ui)
    implementation(libs.media3.common)
    implementation(libs.retrofit)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.datastore.preferences)
    implementation(libs.bugly.crashreport)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
