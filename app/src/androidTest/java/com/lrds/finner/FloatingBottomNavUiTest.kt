package com.lrds.finner

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.test.platform.app.InstrumentationRegistry
import com.lrds.finner.core.designsystem.component.FinnerFloatingScaffold
import com.lrds.finner.core.designsystem.component.FloatingBottomNav
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.ui.navigation.FinnerRoute
import com.lrds.finner.ui.navigation.TOP_LEVEL_DESTINATIONS
import com.lrds.finner.ui.navigation.TOP_LEVEL_NAV_ITEMS
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FloatingBottomNavUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun compactNav_preservesTouchTargetsContentDescriptionsSelectionAndClicks() {
        var selected: NavKey = FinnerRoute.Dashboard

        composeRule.setContent {
            FinnerTheme {
                FloatingBottomNav(
                    items = TOP_LEVEL_NAV_ITEMS,
                    selectedKey = selected,
                    onSelected = { selected = it },
                    visible = true,
                    isCompact = true,
                )
            }
        }

        composeRule.onNodeWithTag("floating_bottom_nav").assertIsDisplayed()

        val context = InstrumentationRegistry.getInstrumentation().targetContext

        TOP_LEVEL_DESTINATIONS.forEach { destination ->
            val label = context.getString(destination.labelRes)
            composeRule.onNodeWithText(label).assertDoesNotExist()
            composeRule.onNodeWithContentDescription(label)
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
                .assertWidthIsAtLeast(48.dp)
        }

        composeRule.onNodeWithTag("nav_tab_months").assertIsSelected()
        composeRule.onNodeWithTag("nav_tab_goals").assertIsNotSelected()

        composeRule.onNodeWithContentDescription(context.getString(R.string.nav_goals)).performClick()
        assertEquals(FinnerRoute.Goals, selected)
    }

    @Test
    fun scaffoldScrollDownCompactsAndScrollUpRestoresLabels() {
        composeRule.setContent {
            FinnerTheme {
                FinnerFloatingScaffold(
                    navItems = TOP_LEVEL_NAV_ITEMS,
                    selectedKey = FinnerRoute.Dashboard,
                    onDestinationSelected = {},
                    showBottomBar = true,
                    fabLabel = null,
                    onFabClick = {},
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("scrollable_content"),
                    ) {
                        items(40) { index ->
                            Text(
                                text = "Row $index",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(16.dp),
                            )
                        }
                    }
                }
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val monthsLabel = context.getString(R.string.nav_months)
        val goalsLabel = context.getString(R.string.nav_goals)

        composeRule.onNodeWithTag("floating_bottom_nav").assertIsDisplayed()
        composeRule.onNodeWithText(monthsLabel).assertIsDisplayed()
        composeRule.onNodeWithText(goalsLabel).assertIsDisplayed()

        composeRule.onNodeWithTag("scrollable_content").performTouchInput {
            swipeUp()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("floating_bottom_nav").assertIsDisplayed()
        composeRule.onNodeWithText(monthsLabel).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(monthsLabel).assertIsDisplayed().assertIsSelected()

        composeRule.onNodeWithTag("scrollable_content").performTouchInput {
            swipeDown()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("floating_bottom_nav").assertIsDisplayed()
        composeRule.onNodeWithText(monthsLabel).assertIsDisplayed()
        composeRule.onNodeWithText(goalsLabel).assertIsDisplayed()
    }
}
