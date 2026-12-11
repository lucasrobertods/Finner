package com.lrds.finner.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.container.KoScope
import com.lemonappdev.konsist.api.declaration.KoClassDeclaration
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.declaration.KoInterfaceDeclaration

internal object KonsistScopes {
    private val productionScope: KoScope by lazy {
        Konsist.scopeFromProduction()
    }

    val finnerFiles: List<KoFileDeclaration> by lazy {
        productionScope.files.filter { file ->
            file.packagee?.name?.startsWith("com.lrds.finner") == true &&
                !file.path.contains("/build-logic/")
        }
    }

    val finnerClasses: List<KoClassDeclaration> by lazy {
        finnerFiles.flatMap { it.classes(includeNested = true) }
    }

    val finnerInterfaces: List<KoInterfaceDeclaration> by lazy {
        finnerFiles.flatMap { it.interfaces(includeNested = true) }
    }
}
