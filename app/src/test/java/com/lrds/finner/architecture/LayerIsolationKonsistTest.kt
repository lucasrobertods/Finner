package com.lrds.finner.architecture

import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Assert.assertTrue
import org.junit.Test

class LayerIsolationKonsistTest {

    @Test
    fun `domain and model layers have zero imports from Android, data, database, sync, security, Firebase, or UI`() {
        val domainPackages = listOf(
            "com.lrds.finner.core.domain",
            "com.lrds.finner.core.model",
            "com.lrds.finner.core.currency",
            "com.lrds.finner.core.i18n",
        )
        val forbiddenImportPrefixes = listOf(
            "android.",
            "androidx.",
            "com.google.firebase.",
            "com.lrds.finner.core.data.",
            "com.lrds.finner.core.database.",
            "com.lrds.finner.core.sync.",
            "com.lrds.finner.core.security.",
            "com.lrds.finner.core.designsystem.",
            "com.lrds.finner.core.ui.",
            "com.lrds.finner.ui.",
            "com.lrds.finner.feature.",
        )

        val domainFiles = KonsistScopes.finnerFiles.filter { file ->
            val pkg = file.packagee?.name.orEmpty()
            domainPackages.any { prefix -> pkg == prefix || pkg.startsWith("$prefix.") }
        }
        assertTrue("Expected at least one file in domain/model layers", domainFiles.isNotEmpty())

        domainFiles.assertTrue(
            additionalMessage = "Domain and model layers must remain pure Kotlin JVM code with zero imports " +
                "from android.*, androidx.*, Firebase, data, database, sync, security, or UI packages.",
        ) { file ->
            file.imports.none { importDecl ->
                forbiddenImportPrefixes.any { prefix -> importDecl.name.startsWith(prefix) }
            }
        }
    }

    @Test
    fun `ui and feature layers never import Room DAOs, database, data implementations, Firebase, or FirestoreSyncDataSource`() {
        val uiAndFeaturePackages = listOf(
            "com.lrds.finner.ui",
            "com.lrds.finner.core.ui",
            "com.lrds.finner.core.designsystem",
            "com.lrds.finner.feature",
        )
        val forbiddenImportPrefixes = listOf(
            "androidx.room.",
            "com.lrds.finner.core.database.",
            "com.lrds.finner.core.data.",
            "com.google.firebase.",
        )
        val forbiddenExactImports = setOf(
            "com.lrds.finner.core.sync.FirestoreSyncDataSource",
        )

        val uiFiles = KonsistScopes.finnerFiles.filter { file ->
            val pkg = file.packagee?.name.orEmpty()
            uiAndFeaturePackages.any { prefix -> pkg == prefix || pkg.startsWith("$prefix.") }
        }
        assertTrue("Expected at least one file in UI/feature layers", uiFiles.isNotEmpty())

        uiFiles.assertTrue(
            additionalMessage = "UI and feature layers must depend only on domain abstractions and design system tokens; " +
                "direct imports of Room DAOs, core.database, core.data, Firebase, or FirestoreSyncDataSource are forbidden.",
        ) { file ->
            file.imports.none { importDecl ->
                forbiddenImportPrefixes.any { prefix -> importDecl.name.startsWith(prefix) } ||
                    importDecl.name in forbiddenExactImports ||
                    importDecl.name.endsWith("Dao")
            }
        }
    }

    @Test
    fun `feature modules never import from other feature modules`() {
        val featurePrefix = "com.lrds.finner.feature."
        val featureFiles = KonsistScopes.finnerFiles.filter { file ->
            file.packagee?.name?.startsWith(featurePrefix) == true
        }
        assertTrue("Expected at least one file in feature modules", featureFiles.isNotEmpty())

        featureFiles.assertTrue(
            additionalMessage = "Feature modules must remain independent and never import classes from sibling feature modules.",
        ) { file ->
            val ownFeature = file.packagee?.name
                ?.removePrefix(featurePrefix)
                ?.substringBefore('.')
                .orEmpty()
            file.imports.none { importDecl ->
                if (!importDecl.name.startsWith(featurePrefix)) {
                    false
                } else {
                    val importedFeature = importDecl.name
                        .removePrefix(featurePrefix)
                        .substringBefore('.')
                    importedFeature != ownFeature
                }
            }
        }
    }

    @Test
    fun `sync layer never imports Room or database layer directly`() {
        val syncFiles = KonsistScopes.finnerFiles.filter { file ->
            val pkg = file.packagee?.name.orEmpty()
            pkg == "com.lrds.finner.core.sync" || pkg.startsWith("com.lrds.finner.core.sync.")
        }
        assertTrue("Expected at least one file in core.sync", syncFiles.isNotEmpty())

        syncFiles.assertTrue(
            additionalMessage = "core.sync must remain decoupled from Room and core.database; use RemoteSyncSink instead.",
        ) { file ->
            file.imports.none { importDecl ->
                importDecl.name.startsWith("androidx.room.") ||
                    importDecl.name.startsWith("com.lrds.finner.core.database.")
            }
        }
    }
}
