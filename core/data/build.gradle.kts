plugins {
    alias(libs.plugins.finner.android.library)
    alias(libs.plugins.finner.hilt)
}

android {
    namespace = "com.lrds.finner.core.data"
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.domain)
    implementation(projects.core.database)
    implementation(projects.core.sync)

    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
}
