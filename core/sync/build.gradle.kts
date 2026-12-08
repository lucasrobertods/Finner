plugins {
    alias(libs.plugins.finner.android.library)
    alias(libs.plugins.finner.hilt)
}

android {
    namespace = "com.lrds.finner.core.sync"
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.domain)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
}
