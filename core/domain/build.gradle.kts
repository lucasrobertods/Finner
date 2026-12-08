plugins {
    alias(libs.plugins.finner.jvm.library)
    alias(libs.plugins.finner.hilt)
}

dependencies {
    api(projects.core.model)
    implementation(libs.kotlinx.coroutines.core)
}
