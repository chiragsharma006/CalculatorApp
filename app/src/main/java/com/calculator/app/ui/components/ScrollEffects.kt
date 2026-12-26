package com.calculator.app.ui.components

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.flow.Flow

/**
 * Prevents fast downward scrolls/flings inside a bottom sheet's scrollable list
 * from bubbling unconsumed offsets/velocities up to Material 3's ModalBottomSheet
 * and accidentally dismissing the sheet. Dragging the sheet handle/header outside
 * the list still dismisses normally.
 */
private object BlockSheetNestedDismissConnection : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset = if (available.y > 0f) Offset(0f, available.y) else Offset.Zero

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        if (available.y > 0f) Velocity(0f, available.y) else Velocity.Zero
}

fun Modifier.blockSheetNestedDismiss(): Modifier =
    nestedScroll(BlockSheetNestedDismissConnection)

private suspend fun Flow<Triple<Boolean, Boolean, Boolean>>.collectBoundaryHaptics(
    view: View,
    haptics: HapticFeedback
) {
    var initialized = false
    var wasInProgress = false
    var wasAtTop = true
    var wasAtBottom = true

    collect { (inProgress, atTop, atBottom) ->
        if (!initialized) {
            initialized = true
            wasInProgress = inProgress
            wasAtTop = atTop
            wasAtBottom = atBottom
            return@collect
        }

        val isScrollable = !atTop || !atBottom
        val userScrolling = inProgress || wasInProgress
        if (userScrolling && isScrollable && ((atTop && !wasAtTop) || (atBottom && !wasAtBottom))) {
            if (!view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }

        wasInProgress = inProgress
        wasAtTop = atTop
        wasAtBottom = atBottom
    }
}

@Composable
fun LazyListBoundaryHaptics(listState: LazyListState) {
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(listState) {
        snapshotFlow {
            Triple(
                listState.isScrollInProgress,
                !listState.canScrollBackward,
                !listState.canScrollForward
            )
        }.collectBoundaryHaptics(view, haptics)
    }
}

@Composable
fun rememberHapticLazyListState(): LazyListState {
    val listState = rememberLazyListState()
    LazyListBoundaryHaptics(listState)
    return listState
}

@Composable
fun ScrollStateBoundaryHaptics(scrollState: ScrollState) {
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(scrollState) {
        snapshotFlow {
            Triple(
                scrollState.isScrollInProgress,
                !scrollState.canScrollBackward,
                !scrollState.canScrollForward
            )
        }.collectBoundaryHaptics(view, haptics)
    }
}

@Composable
fun Modifier.verticalScrollWithBoundaryHaptics(): Modifier {
    val scrollState = rememberScrollState()
    ScrollStateBoundaryHaptics(scrollState)
    return verticalScroll(scrollState)
}
