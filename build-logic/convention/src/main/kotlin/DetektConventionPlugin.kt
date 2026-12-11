import com.lrds.finner.buildlogic.libs
import dev.detekt.gradle.Detekt
import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType

class DetektConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("dev.detekt")

            extensions.configure<DetektExtension> {
                buildUponDefaultConfig.set(true)
                parallel.set(true)
                config.setFrom(rootProject.layout.projectDirectory.file("config/detekt/detekt.yml"))
                basePath.set(rootProject.layout.projectDirectory)
            }

            tasks.withType<Detekt>().configureEach {
                reports {
                    checkstyle.required.set(true)
                    sarif.required.set(true)
                    html.required.set(true)
                }
            }

            dependencies {
                add("detektPlugins", libs.findLibrary("detekt.compose.rules").get())
            }
        }
    }
}
