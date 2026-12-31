import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val signingProperties = Properties().apply {
    val config = rootProject.file("signing.properties")
    if (config.isFile) config.reader(Charsets.UTF_8).use { load(it) }
}
fun signingValue(key: String, env: String): String? =
    providers.environmentVariable(env).orNull ?: signingProperties.getProperty(key)

val releaseStorePassword = signingValue("storePassword", "FANGSHEN_STORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "FANGSHEN_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "FANGSHEN_KEY_PASSWORD")
// 仅供本地覆盖已使用本机调试证书安装的版本，保留 Release 的优化和非调试配置。
val useLocalDebugSigning = providers.gradleProperty("kusuri.localDebugSigning").orNull == "true"

android {
    namespace = "com.fangshen.manual"
    compileSdk = 36

    if (releaseStorePassword != null && releaseKeyAlias != null && releaseKeyPassword != null) {
        signingConfigs {
            create("release") {
                storeFile = file("fangshen.jks")
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    defaultConfig {
        applicationId = "com.kusuri.memo"
        minSdk = 24
        targetSdk = 35
        versionCode = 22
        versionName = "2.1.3"
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (useLocalDebugSigning) signingConfigs.getByName("debug")
                else signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.foundation)
    implementation(libs.mochi.ios)
    // 芳沈手册原版界面
    implementation("androidx.compose.material3:material3:1.5.0-alpha14")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.patrykandpatrick.vico:compose:2.0.3")
    implementation("com.patrykandpatrick.vico:compose-m3:2.0.3")
    implementation(libs.collections.immutable)
    implementation(libs.coroutines.android)
    implementation(libs.mochi.icons)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)

    debugImplementation(libs.androidx.ui.tooling)
}
