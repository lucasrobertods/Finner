plugins {
    alias(libs.plugins.finner.android.library)
    alias(libs.plugins.finner.android.compose)
}

android {
    namespace = "com.lrds.finner.core.ui"
}

dependencies {
    api(projects.core.model)
    api(projects.core.designsystem)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material.icons.extended)
}
