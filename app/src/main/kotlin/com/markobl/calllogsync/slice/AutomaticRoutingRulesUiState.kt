// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

internal data class AutomaticRoutingRulesUiState(
    val destinations: CalendarDestinationUiState = CalendarDestinationUiState(),
    val draft: RouteRuleDraft = RouteRuleDraft(),
    val valid: Boolean = true,
    val previewEnabled: Boolean = false,
    val preview: String = "",
)
