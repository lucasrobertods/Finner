package com.lrds.finner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.lrds.finner.data.local.entity.CurrencyCode
import com.lrds.finner.data.local.entity.GoalEntity
import com.lrds.finner.data.local.entity.GoalPriority
import com.lrds.finner.ui.goals.GoalsScreen
import com.lrds.finner.ui.theme.FinnerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GoalsScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun goalCard_omitsQuickIncrementButtonAndKeepsOverflowActions() {
        val goal = GoalEntity(
            id = "goal-1",
            title = "Emergency Reserve",
            targetAmountCents = 15_000_00L,
            currentSavedCents = 9_200_00L,
            currency = CurrencyCode.EUR,
            priority = GoalPriority.LONG_TERM,
            bucketName = "Reserve",
            notes = "6 months of essential household expenses",
        )
        var editedGoal: GoalEntity? = null
        var deletedGoal: GoalEntity? = null

        composeRule.setContent {
            FinnerTheme {
                GoalsScreen(
                    goals = listOf(goal),
                    selectedYear = 2026,
                    selectedMonth = 12,
                    monthlyDataByMonth = emptyMap(),
                    onAddGoal = {},
                    onEditGoal = { editedGoal = it },
                    onDeleteGoal = { deletedGoal = it },
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithText("Emergency Reserve").assertIsDisplayed()
        composeRule.onNodeWithText("+100", substring = true).assertDoesNotExist()

        composeRule.onNodeWithContentDescription(context.getString(R.string.goals_actions_cd)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.goals_edit)).performClick()
        assertEquals(goal, editedGoal)

        composeRule.onNodeWithContentDescription(context.getString(R.string.goals_actions_cd)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.goals_delete)).performClick()
        assertEquals(goal, deletedGoal)
    }
}
