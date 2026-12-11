package com.lrds.finner.architecture

import com.lemonappdev.konsist.api.ext.list.withParentNamed
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewModelKonsistTest {

    private val viewModels by lazy {
        KonsistScopes.finnerClasses.withParentNamed("ViewModel")
    }

    @Test
    fun `ViewModels reside in feature or ui packages and end with ViewModel`() {
        assertTrue("Expected at least one ViewModel in the project", viewModels.isNotEmpty())

        viewModels.assertTrue(
            additionalMessage = "All ViewModel subclasses must reside in com.lrds.finner.feature.. or " +
                "com.lrds.finner.ui.. and end with 'ViewModel'.",
        ) { viewModel ->
            val inAllowedPackage = viewModel.resideInPackage("com.lrds.finner.feature..") ||
                viewModel.resideInPackage("com.lrds.finner.ui..")
            inAllowedPackage && viewModel.name.endsWith("ViewModel")
        }
    }

    @Test
    fun `ViewModels are annotated with HiltViewModel`() {
        assertTrue("Expected at least one ViewModel in the project", viewModels.isNotEmpty())

        viewModels.assertTrue(
            additionalMessage = "All ViewModel subclasses must be annotated with @HiltViewModel for Hilt DI.",
        ) { viewModel ->
            viewModel.hasAnnotationWithName("HiltViewModel")
        }
    }

    @Test
    fun `ViewModels expose immutable StateFlow and never expose public MutableStateFlow`() {
        assertTrue("Expected at least one ViewModel in the project", viewModels.isNotEmpty())

        viewModels.assertTrue(
            additionalMessage = "ViewModels must keep all MutableStateFlow properties private and expose " +
                "immutable StateFlow for public state streams.",
        ) { viewModel ->
            val allProperties = viewModel.properties()
            val noPublicMutableStateFlow = allProperties.none { prop ->
                val isMutableStateFlow = prop.type?.name?.startsWith("MutableStateFlow") == true ||
                    prop.text.contains("MutableStateFlow")
                isMutableStateFlow && !prop.hasPrivateModifier
            }
            val exposesImmutableStateFlow = allProperties.any { prop ->
                !prop.hasPrivateModifier && prop.type?.name?.startsWith("StateFlow") == true
            }
            noPublicMutableStateFlow && exposesImmutableStateFlow
        }
    }

    @Test
    fun `ViewModels never import Android Context`() {
        assertTrue("Expected at least one ViewModel in the project", viewModels.isNotEmpty())

        viewModels.assertTrue(
            additionalMessage = "ViewModels must not import android.content.Context to avoid lifecycle leaks " +
                "and preserve pure unit testability.",
        ) { viewModel ->
            viewModel.containingFile.imports.none { importDecl ->
                importDecl.name == "android.content.Context"
            }
        }
    }
}
