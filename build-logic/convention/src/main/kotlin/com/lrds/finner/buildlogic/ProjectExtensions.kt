package com.lrds.finner.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal object FinnerSdkConfig {
    const val COMPILE_SDK = 37
    const val MIN_SDK = 26
    const val TARGET_SDK = 37
    val JAVA_VERSION: JavaVersion = JavaVersion.VERSION_11
}

internal val FINNER_I18N_LINT_ERRORS: Set<String> = setOf(
    "MissingTranslation",
    "ExtraTranslation",
    "StringFormatInvalid",
    "StringFormatMatches",
    "HardcodedText",
)

internal val FINNER_SECURITY_LINT_ERRORS: Set<String> = setOf(
    "BadHostnameVerifier",
    "CleartextTraffic",
    "ExportedActivity",
    "ExportedContentProvider",
    "ExportedReceiver",
    "ExportedService",
    "HardcodedDebugMode",
    "PackageManagerGetSignatures",
    "SetJavaScriptEnabled",
    "TrustAllX509TrustManager",
    "UsingHttp",
    "WorldReadableFiles",
    "WorldWriteableFiles",
)

internal val FINNER_ACCESSIBILITY_LINT_ERRORS: Set<String> = setOf(
    "ClickableViewAccessibility",
    "ContentDescription",
    "EditableContentDescCheck",
    "LabelFor",
    "SpeakableTextPresentCheck",
    "TouchTargetSizeCheck",
)

internal fun Project.configureCommonAndroid(commonExtension: CommonExtension) {
    commonExtension.apply {
        compileSdk {
            version = release(FinnerSdkConfig.COMPILE_SDK)
        }
        defaultConfig.minSdk = FinnerSdkConfig.MIN_SDK
        compileOptions.sourceCompatibility = FinnerSdkConfig.JAVA_VERSION
        compileOptions.targetCompatibility = FinnerSdkConfig.JAVA_VERSION
        lint.apply {
            error += FINNER_I18N_LINT_ERRORS
            error += FINNER_SECURITY_LINT_ERRORS
            error += FINNER_ACCESSIBILITY_LINT_ERRORS
            abortOnError = true
            baseline = file("lint-baseline.xml").takeIf { it.exists() }
        }
    }

    dependencies {
        add("testImplementation", libs.findLibrary("junit").get())
        add("testImplementation", libs.findLibrary("kotlinx.coroutines.test").get())
    }
}

internal fun Project.configureAndroidCompose(commonExtension: CommonExtension) {
    commonExtension.buildFeatures.compose = true

    dependencies {
        val bom = libs.findLibrary("androidx.compose.bom").get()
        add("implementation", platform(bom))
        add("androidTestImplementation", platform(bom))
        add("implementation", libs.findLibrary("androidx.compose.ui").get())
        add("implementation", libs.findLibrary("androidx.compose.ui.graphics").get())
        add("implementation", libs.findLibrary("androidx.compose.ui.tooling.preview").get())
        add("implementation", libs.findLibrary("androidx.compose.material3").get())
        add("debugImplementation", libs.findLibrary("androidx.compose.ui.tooling").get())
        add("debugImplementation", libs.findLibrary("androidx.compose.ui.test.manifest").get())
    }
}
