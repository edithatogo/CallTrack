package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AutomaticDestinationPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun twoExpandedSectionsTargetTheSameCalendarIndependently() {
        val sources = listOf("SIM 1", "Chat")
        var selected by mutableStateOf(emptyMap<String, RouteChoice>())
        compose.setContent {
            val sections = sources.map { source ->
                val row =
                    RouteRow(
                        "one",
                        "Local",
                        selected[source] ?: RouteChoice.OFF,
                        true,
                        null,
                        "Unverified",
                    )
                RouteSection(source, source, "Shared calls seen", listOf(row))
            }
            Column(Modifier.verticalScroll(rememberScrollState())) {
                RouteSections(RoutingSections(sections), enabled = true) { edit ->
                    assertEquals("one", edit.destination)
                    selected = selected + (edit.source to edit.choice)
                }
            }
        }
        fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
        tap("auto_source_0")
        tap("auto_source_1")
        tap("route_0_0_automatic")
        tap("route_1_0_review")
        compose.onNodeWithTag("route_0_0_automatic").assertIsSelected()
        compose.onNodeWithTag("route_1_0_review").assertIsSelected()
        tap("auto_source_1")
        tap("route_0_0_off")
        compose.runOnIdle {
            assertEquals(mapOf("Chat" to RouteChoice.REVIEW, "SIM 1" to RouteChoice.OFF), selected)
        }
    }

    @Test
    fun providerChoiceIsDeliveredOnlyAfterExplicitSelection() {
        val opaqueToken = "load-token-1"
        var state by
            mutableStateOf(
                CalendarDestinationUiState(
                    options = listOf(CalendarDestinationOption(opaqueToken, "Work calendar")),
                    enabled = true,
                ),
            )
        var selectedToken: String? = null

        compose.setContent {
            CalendarDestinationPicker(state, "Choose calendar", "auto_calendar") { token ->
                selectedToken = token
                state = state.copy(selectedToken = token)
            }
        }

        compose.runOnIdle {
            assertEquals(null, selectedToken)
            assertTrue(state.selectedToken == null)
        }
        compose.onNodeWithTag("auto_calendar_picker").assertIsDisplayed().performClick()
        compose.onNodeWithTag("auto_calendar_option_0").assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(opaqueToken, selectedToken)
            assertEquals(opaqueToken, state.selectedToken)
        }
    }
}
