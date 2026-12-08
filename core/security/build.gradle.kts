plugins {
    alias(libs.plugins.finner.android.library)
    alias(libs.plugins.finner.hilt)
}

android {
    namespace = "com.lrds.finner.core.security"
}

dependencies {
    implementation(projects.core.model)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
}
