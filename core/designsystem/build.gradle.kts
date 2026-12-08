plugins {
    alias(libs.plugins.finner.android.library)
    alias(libs.plugins.finner.android.compose)
}

android {
    namespace = "com.lrds.finner.core.designsystem"
}

dependencies {
    implementation(libs.androidx.compose.material.icons.extended)
}
