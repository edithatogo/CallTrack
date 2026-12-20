// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R

@Composable
internal fun LoggingCard(
    policyEnabled: Boolean?,
    chosen: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.primaryContainer,
    ) {
        Column(
            Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(44.dp)
                        .clip(CircleShape)
                        .border(1.dp, colors.onPrimaryContainer.copy(alpha = 0.16f), CircleShape),
                ) {
                    // The launcher shows the central 72 of 108 units inside its mask.
                    val layer = Modifier.requiredSize(66.dp)
                    Image(painterResource(R.drawable.ic_launcher_background), null, layer)
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, layer)
                }
                // Reflect the saved switch only. No status is inferred while settings are unknown.
                if (policyEnabled != null) {
                    Surface(shape = MaterialTheme.shapes.large, color = colors.surface) {
                        Text(
                            stringResource(
                                if (policyEnabled) {
                                    R.string.dashboard_on
                                } else {
                                    R.string.dashboard_off
                                },
                            ),
                            modifier =
                                Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("home_automatic_summary"),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            Text(
                stringResource(
                    if (chosen) R.string.dashboard_review else R.string.dashboard_choose,
                ),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            content()
        }
    }
}

@Composable
internal fun DashboardLink(
    @DrawableRes icon: Int,
    label: String,
    tag: String,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerLow) {
        Row(
            Modifier.fillMaxWidth()
                .testTag(tag)
                .semantics {
                    testTagsAsResourceId = true
                    text = AnnotatedString(label)
                }
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = iconTint,
            )
            Text(
                label,
                modifier = Modifier.weight(1f).clearAndSetSemantics {},
                style = MaterialTheme.typography.titleSmall,
            )
            Icon(
                painterResource(R.drawable.material_chevron_right),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun HomeTools(open: (CallTrackRoute) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DashboardLink(
            R.drawable.dashboard_review,
            stringResource(R.string.review_title),
            "open_reviews",
            iconTint = MaterialTheme.colorScheme.secondary,
        ) {
            open(CallTrackRoute.Review)
        }
        SectionHeading(stringResource(R.string.dashboard_tools), Modifier.padding(top = 6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DashboardLink(
                R.drawable.dashboard_journal,
                stringResource(R.string.journal_open),
                "open_journal",
            ) {
                open(CallTrackRoute.Journal)
            }
            DashboardLink(
                R.drawable.dashboard_callback,
                stringResource(R.string.callback_title),
                "open_callbacks",
                iconTint = MaterialTheme.colorScheme.secondary,
            ) {
                open(CallTrackRoute.Callbacks())
            }
            DashboardLink(
                R.drawable.dashboard_follow,
                stringResource(R.string.follow_up_title),
                "open_follow_up",
            ) {
                open(CallTrackRoute.FollowUp)
            }
            DashboardLink(
                R.drawable.dashboard_notes,
                stringResource(R.string.annotations_title),
                "open_annotations",
            ) {
                open(CallTrackRoute.Annotations)
            }
            DashboardLink(
                R.drawable.dashboard_transfer,
                stringResource(R.string.portable_open),
                "open_annotation_portability",
            ) {
                open(CallTrackRoute.AnnotationPortability)
            }
        }
    }
}
