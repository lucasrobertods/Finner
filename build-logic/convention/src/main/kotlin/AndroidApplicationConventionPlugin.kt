import com.android.build.api.dsl.ApplicationExtension
import com.lrds.finner.buildlogic.FinnerSdkConfig
import com.lrds.finner.buildlogic.configureCommonAndroid
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("finner.detekt")

            extensions.configure<ApplicationExtension> {
                configureCommonAndroid(this)
                defaultConfig.targetSdk = FinnerSdkConfig.TARGET_SDK
                defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
        }
    }
}
