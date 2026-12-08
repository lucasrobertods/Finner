plugins {
    alias(libs.plugins.finner.android.library)
    alias(libs.plugins.finner.android.room)
    alias(libs.plugins.finner.hilt)
}

android {
    namespace = "com.lrds.finner.core.database"
}

dependencies {
    implementation(projects.core.model)
    implementation(libs.kotlinx.coroutines.android)
}
