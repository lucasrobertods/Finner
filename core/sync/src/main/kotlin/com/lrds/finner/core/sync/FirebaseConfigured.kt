package com.lrds.finner.core.sync

import javax.inject.Qualifier

/**
 * Qualifier providing whether Firebase (`google-services.json`) was configured in the host
 * `:app` build without coupling library modules to `:app`'s `BuildConfig`.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class FirebaseConfigured
