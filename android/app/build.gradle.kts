import java.net.URI
import java.util.Locale
import java.util.Properties
import javax.inject.Inject
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val versionProperties = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val appVersionCode = versionProperties.getProperty("VERSION_CODE")
    ?.trim()
    ?.toIntOrNull()
    ?.takeIf { it > 0 }
    ?: throw GradleException("version.properties 的 VERSION_CODE 必须是正整数")
val appVersionName = versionProperties.getProperty("VERSION_NAME")
    ?.trim()
    ?.takeIf { it.matches(Regex("^(20\\d{2}|21[0-4]\\d)\\.[1-4]\\.[1-9]\\d{0,3}$")) }
    ?: throw GradleException("version.properties 的 VERSION_NAME 必须为 YYYY.季度.序号，例如 2026.4.1")
val expectedVersionCode = Regex("^(20\\d{2}|21[0-4]\\d)\\.([1-4])\\.([1-9]\\d{0,3})$")
    .matchEntire(appVersionName)!!
    .let { match ->
        match.groupValues[1].toLong() * 1_000_000L +
            match.groupValues[2].toLong() * 10_000L +
            match.groupValues[3].toLong()
    }
if (appVersionCode.toLong() != expectedVersionCode) {
    throw GradleException(
        "version.properties 的 VERSION_CODE 必须为 $expectedVersionCode（由 $appVersionName 按季度规则生成）",
    )
}

val localHosts = setOf("localhost", "127.0.0.1", "10.0.2.2")

fun normalizeSiteOrigin(raw: String, allowLocalHttp: Boolean): String {
    if (raw.isEmpty() || raw != raw.trim()
        || raw.any { it.isWhitespace() || it.isISOControl() || it == '\\' || it == '"' }
    ) {
        throw GradleException("HUNDUN_SITE_ORIGIN 含有空白、控制字符或非法字符")
    }
    val uri = try {
        URI(raw)
    } catch (error: Exception) {
        throw GradleException("HUNDUN_SITE_ORIGIN 不是合法 URL：${error.message}")
    }
    val scheme = uri.scheme?.lowercase(Locale.ROOT)
        ?: throw GradleException("HUNDUN_SITE_ORIGIN 缺少协议")
    val host = uri.host?.lowercase(Locale.ROOT)
        ?: throw GradleException("HUNDUN_SITE_ORIGIN 缺少主机名")
    val allowedScheme = scheme == "https" ||
        (allowLocalHttp && scheme == "http" && host in localHosts)
    if (!allowedScheme) {
        throw GradleException("HUNDUN_SITE_ORIGIN 必须使用 HTTPS；仅 Debug 允许本机回环 HTTP")
    }
    if (uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) {
        throw GradleException("HUNDUN_SITE_ORIGIN 不能包含账号、查询参数或片段")
    }
    if (!uri.rawPath.isNullOrEmpty() && uri.rawPath != "/") {
        throw GradleException("HUNDUN_SITE_ORIGIN 只能填写完整源，不能包含子路径")
    }
    val port = uri.port
    if (port < -1 || port == 0 || port > 65535) {
        throw GradleException("HUNDUN_SITE_ORIGIN 端口非法")
    }
    val effectivePort = when {
        port != -1 -> port
        scheme == "https" -> 443
        else -> 80
    }
    val authority = if ((scheme == "https" && effectivePort == 443) ||
        (scheme == "http" && effectivePort == 80)
    ) {
        host
    } else {
        "$host:$effectivePort"
    }
    return "$scheme://$authority/"
}

val siteOriginProperty = providers.gradleProperty("HUNDUN_SITE_ORIGIN")
val debugSiteOrigin = normalizeSiteOrigin(
    siteOriginProperty.orNull ?: "https://hundun.fashion/",
    allowLocalHttp = true,
)
val releaseSiteOrigin = if (siteOriginProperty.isPresent) {
    try {
        normalizeSiteOrigin(siteOriginProperty.get(), allowLocalHttp = false)
    } catch (_: GradleException) {
        "https://invalid.local/"
    }
} else {
    "https://invalid.local/"
}

abstract class SyncFrontendWebAssets @Inject constructor(
    private val fileSystem: FileSystemOperations,
) : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val frontendDist: DirectoryProperty

    @get:OutputDirectory
    abstract val generatedAssets: DirectoryProperty

    @TaskAction
    fun sync() {
        if (!frontendDist.file("index.html").get().asFile.isFile) {
            throw GradleException("缺少 frontend/dist/index.html：请先在 frontend/ 目录执行 npm run build")
        }
        fileSystem.sync {
            into(generatedAssets)
            into("web") {
                from(frontendDist)
                exclude("**/.*", "**/.*/**")
            }
        }
    }
}

val releaseStorePath = providers.environmentVariable("HUNDUN_RELEASE_STORE_FILE").orNull?.trim()
val releaseStorePassword = providers.environmentVariable("HUNDUN_RELEASE_STORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("HUNDUN_RELEASE_KEY_ALIAS").orNull?.trim()
val releaseKeyPassword = providers.environmentVariable("HUNDUN_RELEASE_KEY_PASSWORD").orNull
val releaseSigningReady = !releaseStorePath.isNullOrEmpty() &&
    !releaseStorePassword.isNullOrEmpty() &&
    !releaseKeyAlias.isNullOrEmpty() &&
    !releaseKeyPassword.isNullOrEmpty() &&
    rootProject.file(releaseStorePath).isFile

android {
    namespace = "com.hundun.server.android"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.hundun.server.android"
        minSdk = 29
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        if (releaseSigningReady) {
            create("release") {
                storeFile = rootProject.file(releaseStorePath!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "SITE_ORIGIN", "\"$debugSiteOrigin\"")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("String", "SITE_ORIGIN", "\"$releaseSiteOrigin\"")
            signingConfig = if (releaseSigningReady) signingConfigs.getByName("release") else null
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = false
    }
}

androidComponents {
    onVariants { variant ->
        val copyFrontend = tasks.register<SyncFrontendWebAssets>(
            "sync${variant.name.replaceFirstChar { it.uppercaseChar() }}FrontendWebAssets",
        ) {
            group = "build"
            description = "把 frontend/dist 同步到 APK assets/web"
            frontendDist.set(rootProject.layout.projectDirectory.dir("../frontend/dist"))
            generatedAssets.set(layout.buildDirectory.dir("generated/frontend-web/${variant.name}"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(copyFrontend, SyncFrontendWebAssets::generatedAssets)
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-ktx:1.12.4")
    implementation("androidx.webkit:webkit:1.14.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

val validateReleaseConfig = tasks.register("validateReleaseConfig") {
    group = "verification"
    description = "校验 Release 门厅源与仓库外签名配置"
    doLast {
        if (!siteOriginProperty.isPresent) {
            throw GradleException("Release 构建必须提供 -PHUNDUN_SITE_ORIGIN=https://...")
        }
        normalizeSiteOrigin(siteOriginProperty.get(), allowLocalHttp = false)
        val missing = mutableListOf<String>()
        if (releaseStorePath.isNullOrEmpty()) missing += "HUNDUN_RELEASE_STORE_FILE"
        if (releaseStorePassword.isNullOrEmpty()) missing += "HUNDUN_RELEASE_STORE_PASSWORD"
        if (releaseKeyAlias.isNullOrEmpty()) missing += "HUNDUN_RELEASE_KEY_ALIAS"
        if (releaseKeyPassword.isNullOrEmpty()) missing += "HUNDUN_RELEASE_KEY_PASSWORD"
        if (missing.isNotEmpty()) {
            throw GradleException("Release 构建缺少仓库外签名配置：${missing.joinToString(", ")}")
        }
        val storeFile = rootProject.file(releaseStorePath!!)
        if (!storeFile.isFile) {
            throw GradleException("HUNDUN_RELEASE_STORE_FILE 指向的文件不存在或不可读")
        }
    }
}

tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    dependsOn(validateReleaseConfig)
}
