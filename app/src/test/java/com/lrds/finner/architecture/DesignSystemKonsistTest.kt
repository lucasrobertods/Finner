package com.lrds.finner.architecture

import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignSystemKonsistTest {

    private val rawHexColorRegex = Regex("""\bColor\s*\(\s*0[xX][0-9A-Fa-f_]+""")
    private val hardcodedNamedColorRegex = Regex(
        """\bColor\.(Black|White|Red|Green|Blue|Yellow|Cyan|Magenta|Gray|DarkGray|LightGray)\b""",
    )
    private val blockCommentRegex = Regex("""/\*[\s\S]*?\*/""")
    private val lineCommentRegex = Regex("""//.*""")

    private val nonThemeFiles by lazy {
        KonsistScopes.finnerFiles.filterNot { file ->
            val pkg = file.packagee?.name.orEmpty()
            pkg == "com.lrds.finner.core.designsystem.theme" ||
                pkg.startsWith("com.lrds.finner.core.designsystem.theme.")
        }
    }

    @Test
    fun `no raw hex Color literals outside designsystem theme package`() {
        assertTrue("Expected production files outside designsystem.theme", nonThemeFiles.isNotEmpty())

        nonThemeFiles.assertTrue(
            additionalMessage = "Raw Color(0x...) literals are forbidden outside " +
                "com.lrds.finner.core.designsystem.theme. Use MaterialTheme.colorScheme or FinnerTheme.colors tokens instead.",
        ) { file ->
            !rawHexColorRegex.containsMatchIn(stripComments(file.text))
        }
    }

    @Test
    fun `no hardcoded Compose named Color constants outside designsystem theme package`() {
        assertTrue("Expected production files outside designsystem.theme", nonThemeFiles.isNotEmpty())

        nonThemeFiles.assertTrue(
            additionalMessage = "Hardcoded Compose Color constants (e.g. Color.White, Color.Black, Color.Red) " +
                "are forbidden outside com.lrds.finner.core.designsystem.theme. Use semantic theme tokens instead.",
        ) { file ->
            !hardcodedNamedColorRegex.containsMatchIn(stripComments(file.text))
        }
    }

    private fun stripComments(source: String): String =
        source
            .replace(blockCommentRegex, "")
            .replace(lineCommentRegex, "")
}
