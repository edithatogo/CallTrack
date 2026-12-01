// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import org.junit.Assert.assertEquals
import org.junit.Test

internal data class PickerWindowObservation(
    val activeWindowId: Int?,
    val focusedWindowId: Int?,
    val activeCategory: PickerWindowCategory,
    val keyboardVisible: Boolean,
    val activityResumed: Boolean,
    val portabilityRouteVisible: Boolean,
    val focusedIsKeyboard: Boolean = false,
)

internal enum class PickerWindowCategory {
    PICKER,
    APP,
    OTHER,
    UNKNOWN,
}

internal enum class PickerBackAction {
    WAIT,
    BACK_FOR_KEYBOARD,
    BACK_FOR_PICKER,
    RETURNED,
}

/** Makes at most one Back attempt for each observed native window state. */
internal class PickerBackCoordinator(private val pickerWindowId: Int) {
    private var keyboardBackSent = false
    private var pickerBackSent = false

    fun next(observation: PickerWindowObservation): PickerBackAction {
        val returned =
            observation.activeCategory == PickerWindowCategory.APP &&
                observation.activityResumed &&
                observation.portabilityRouteVisible
        val differentPicker =
            observation.activeCategory != PickerWindowCategory.PICKER ||
                observation.activeWindowId != pickerWindowId
        return when {
            returned -> PickerBackAction.RETURNED
            differentPicker -> PickerBackAction.WAIT
            observation.keyboardVisible -> keyboardAction(observation)
            else -> pickerAction(observation)
        }
    }

    private fun keyboardAction(observation: PickerWindowObservation): PickerBackAction {
        val hasValidFocus =
            observation.focusedWindowId == pickerWindowId || observation.focusedIsKeyboard
        return if (!hasValidFocus || keyboardBackSent || pickerBackSent) {
            PickerBackAction.WAIT
        } else {
            keyboardBackSent = true
            PickerBackAction.BACK_FOR_KEYBOARD
        }
    }

    private fun pickerAction(observation: PickerWindowObservation): PickerBackAction =
        if (observation.focusedWindowId != pickerWindowId || pickerBackSent) {
            PickerBackAction.WAIT
        } else {
            pickerBackSent = true
            PickerBackAction.BACK_FOR_PICKER
        }
}

class PickerBackCoordinatorTest {
    @Test
    fun waitsForTheCapturedFocusedPickerOrReturnedRoute() {
        val picker = 42
        val keyboard =
            PickerWindowObservation(picker, picker, PickerWindowCategory.PICKER, true, false, false)
        val focused =
            PickerWindowObservation(
                picker,
                picker,
                PickerWindowCategory.PICKER,
                false,
                false,
                false,
            )
        val returned = PickerWindowObservation(7, 7, PickerWindowCategory.APP, false, true, true)
        val ambiguous =
            PickerWindowObservation(null, null, PickerWindowCategory.UNKNOWN, false, false, false)
        val otherPicker =
            PickerWindowObservation(99, 99, PickerWindowCategory.PICKER, false, false, false)
        val unfocused =
            PickerWindowObservation(picker, 99, PickerWindowCategory.PICKER, false, false, false)

        val keyboardFocus = PickerBackCoordinator(picker)
        assertEquals(
            PickerBackAction.WAIT,
            keyboardFocus.next(keyboard.copy(focusedWindowId = null)),
        )
        assertEquals(PickerBackAction.WAIT, keyboardFocus.next(keyboard.copy(focusedWindowId = 99)))
        assertEquals(
            PickerBackAction.BACK_FOR_KEYBOARD,
            keyboardFocus.next(keyboard.copy(focusedWindowId = 55, focusedIsKeyboard = true)),
        )
        assertEquals(PickerBackAction.RETURNED, keyboardFocus.next(returned))

        val pickerClosesWithKeyboard = PickerBackCoordinator(picker)
        assertEquals(PickerBackAction.BACK_FOR_KEYBOARD, pickerClosesWithKeyboard.next(keyboard))
        assertEquals(PickerBackAction.WAIT, pickerClosesWithKeyboard.next(ambiguous))
        assertEquals(PickerBackAction.RETURNED, pickerClosesWithKeyboard.next(returned))

        val pickerRemains = PickerBackCoordinator(picker)
        assertEquals(PickerBackAction.BACK_FOR_KEYBOARD, pickerRemains.next(keyboard))
        assertEquals(PickerBackAction.WAIT, pickerRemains.next(keyboard))
        assertEquals(PickerBackAction.WAIT, pickerRemains.next(ambiguous))
        assertEquals(PickerBackAction.WAIT, pickerRemains.next(otherPicker))
        assertEquals(PickerBackAction.WAIT, pickerRemains.next(unfocused))
        assertEquals(PickerBackAction.BACK_FOR_PICKER, pickerRemains.next(focused))
        assertEquals(PickerBackAction.WAIT, pickerRemains.next(focused))
        assertEquals(PickerBackAction.RETURNED, pickerRemains.next(returned))

        val noKeyboard = PickerBackCoordinator(picker)
        assertEquals(PickerBackAction.BACK_FOR_PICKER, noKeyboard.next(focused))
        assertEquals(PickerBackAction.WAIT, noKeyboard.next(focused))
        assertEquals(PickerBackAction.RETURNED, noKeyboard.next(returned))
    }
}
