import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

/** API 服务器地址：默认指向开发机局域网 IP，可通过 -PapiBaseUrl=http://x.x.x.x:8000 覆盖 */
val apiBaseUrl: String = providers.gradleProperty("apiBaseUrl").getOrElse("http://192.168.1.215:8000")

android {
    namespace = "com.mimitv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mimitv"
        minSdk = 21
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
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
        // 单元测试中的 android.util.Log 等框架方法返回默认值，不抛出 "not mocked" 异常
        unitTests.isReturnDefaultValues = true
    }

    sourceSets {
        getByName("main") {
            // 私有源扩展点：本地可在仓库根目录 android-private-sources/src/main/java 放置未提交的私有实现
            java.srcDir(rootProject.file("../android-private-sources/src/main/java"))
        }
    }
}

/**
 * 数据源文件夹插件：将 sources/<站点>/source.json 同步到 assets/sources/<站点>/source.json。
 *
 * 下划线开头的文件夹只作模板，不打包；使用同步而非复制，已删除的站点不会残留在 APK 中。
 */
abstract class SyncSourceConfigsTask @Inject constructor(
    private val fileSystemOperations: FileSystemOperations
) : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val configFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun syncConfigs() {
        fileSystemOperations.sync {
            from(configFiles) { into("sources") }
            into(outputDirectory)
        }
    }
}

androidComponents {
    onVariants { variant ->
        val variantName = variant.name.replaceFirstChar { it.uppercase() }
        val syncTask = tasks.register<SyncSourceConfigsTask>("sync${variantName}SourceConfigs") {
            configFiles.from(
                fileTree(rootProject.file("../sources")) {
                    include("*/source.json")
                    exclude("_*/**")
                }
            )
        }
        variant.sources.assets?.addGeneratedSourceDirectory(syncTask, SyncSourceConfigsTask::outputDirectory)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)

    // TV Compose
    implementation(libs.androidx.tv.material)

    // Navigation
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Network
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)

    // Image Loading
    implementation(libs.coil.compose)

    // ExoPlayer (Media3)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.ui)
    implementation(libs.media3.session)

    // Coroutines
    implementation(libs.kotlinx.coroutines)

    // HTML Parser (内置爬虫)
    implementation(libs.jsoup)

    // Room (本地缓存数据库)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Unit Test
    testImplementation(libs.junit)
}
