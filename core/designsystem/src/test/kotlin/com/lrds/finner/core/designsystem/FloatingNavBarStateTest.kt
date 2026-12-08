package com.lrds.finner.core.designsystem

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.lrds.finner.core.designsystem.component.FloatingNavBarState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingNavBarStateTest {

    @Test
    fun `initial state is expanded`() {
        val state = FloatingNavBarState(collapseThresholdPx = 60f, expandThresholdPx = 60f)
        assertFalse(state.isCompact)
    }

    @Test
    fun `scroll deltas below threshold do not toggle state and direction reversal resets hysteresis`() {
        val state = FloatingNavBarState(collapseThresholdPx = 60f, expandThresholdPx = 60f)

        state.connection.onPostScroll(
            consumed = Offset(0f, -35f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput,
        )
        assertFalse(state.isCompact)

        state.connection.onPostScroll(
            consumed = Offset(0f, 10f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput,
        )
        assertFalse(state.isCompact)

        state.connection.onPostScroll(
            consumed = Offset(0f, -35f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput,
        )
        assertFalse(state.isCompact)
    }

    @Test
    fun `accumulated downward scroll compacts and accumulated upward scroll expands`() {
        val state = FloatingNavBarState(collapseThresholdPx = 60f, expandThresholdPx = 60f)

        repeat(2) {
            state.connection.onPostScroll(
                consumed = Offset(0f, -25f),
                available = Offset.Zero,
                source = NestedScrollSource.UserInput,
            )
            assertFalse(state.isCompact)
        }
        state.connection.onPostScroll(
            consumed = Offset(0f, -25f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput,
        )
        assertTrue(state.isCompact)

        state.connection.onPostScroll(
            consumed = Offset(0f, -300f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput,
        )
        assertTrue(state.isCompact)

        state.connection.onPostScroll(
            consumed = Offset(0f, 40f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput,
        )
        assertTrue(state.isCompact)

        state.connection.onPostScroll(
            consumed = Offset(0f, 25f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput,
        )
        assertFalse(state.isCompact)
    }

    @Test
    fun `unconsumed downward scroll does not compact non-scrollable screens`() {
        val state = FloatingNavBarState(collapseThresholdPx = 40f)

        state.connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, -120f),
            source = NestedScrollSource.UserInput,
        )
        assertFalse(state.isCompact)
    }

    @Test
    fun `upward overscroll expands bar when already at top of list`() {
        val state = FloatingNavBarState(collapseThresholdPx = 40f, expandThresholdPx = 40f)
        state.compact()
        assertTrue(state.isCompact)

        state.connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, 50f),
            source = NestedScrollSource.UserInput,
        )
        assertFalse(state.isCompact)
    }

    @Test
    fun `expand resets compact state and pending accumulator`() {
        val state = FloatingNavBarState(collapseThresholdPx = 50f)
        state.compact()
        assertTrue(state.isCompact)

        state.expand()
        assertFalse(state.isCompact)

        state.connection.onPostScroll(
            consumed = Offset(0f, -30f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput,
        )
        assertFalse(state.isCompact)
    }
}
