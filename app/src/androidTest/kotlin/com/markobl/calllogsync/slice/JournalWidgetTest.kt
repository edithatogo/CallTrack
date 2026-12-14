// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.res.Configuration
import android.os.Process
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import com.markobl.calllogsync.settings.CallTrackSettings
import com.markobl.calllogsync.settings.PendingReview
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalWidgetTest {
    @Test
    fun widgetRecoveryUsesOnlyCurrentAggregateStateAfterOptIn() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val settings = ActivationControl.Settings(4, true, 91, "UTC", 0, true, true, true)
        val model =
            CallTrackSettings.newBuilder()
                .setAutomatic(AndroidActivationStore.encode(settings))
                .addReviews(
                    PendingReview.newBuilder()
                        .setGeneration(4)
                        .setSource("sensitive-source")
                        .setHeld(true),
                )
        val attempt = WorkStatus(4, 12, "private-token", WorkStatus.Code.FAILED, 2, 1, 1)
        model.setExecution(attempt.toProto())
        assertEquals(
            app.getString(R.string.shortcut_journal_short),
            widgetSummary(app, model.build()),
        )
        model.setWidgetStatus(true)
        val label = widgetSummary(app, model.build())
        val warning = app.getString(R.string.recovery_title)
        assertTrue(label.contains(warning))
        assertTrue(label.contains(app.getString(R.string.tile_active)))
        assertFalse(label.contains("sensitive-source"))
        assertFalse(label.contains("private-token"))
        model.clearExecution()
        assertTrue(widgetSummary(app, model.build()).contains(warning))
        model.clearReviews().setExecution(attempt.toProto().toBuilder().setReview(0))
        assertTrue(widgetSummary(app, model.build()).contains(warning))
        model.setExecution(attempt.toProto().toBuilder().setGeneration(3))
        assertFalse(widgetSummary(app, model.build()).contains(warning))
        model.setExecution(attempt.toProto().toBuilder().setCode("COMPLETE").setReview(0))
        assertEquals(
            app.getString(R.string.widget_summary, app.getString(R.string.tile_active), 2, 0),
            widgetSummary(app, model.build()),
        )
    }

    @Test
    fun journalWidgetIsDiscoverableAndHasNoPeriodicRefresh() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val component = ComponentName(context, CallTrackJournalWidgetReceiver::class.java)
        val manager = AppWidgetManager.getInstance(context)
        val provider =
            manager
                .getInstalledProvidersForPackage(context.packageName, Process.myUserHandle())
                .single { it.provider == component }
        assertEquals(0, provider.updatePeriodMillis)
        assertTrue(provider.minHeight > 0)
        assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
    }

    @Test
    fun journalWidgetFitsLargeTextAtMinimumSizeInRtl() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val target = instrumentation.targetContext
        val configuration =
            Configuration(target.resources.configuration).apply {
                fontScale = 2f
                setLayoutDirection(Locale.forLanguageTag("ar"))
            }
        val context = target.createConfigurationContext(configuration)
        val widget = CallTrackJournalWidget()
        assertNull(widget.stateDefinition)
        val provider =
            AppWidgetManager.getInstance(context)
                .getInstalledProvidersForPackage(context.packageName, Process.myUserHandle())
                .single {
                    it.provider ==
                        ComponentName(context, CallTrackJournalWidgetReceiver::class.java)
                }
        val density = context.resources.displayMetrics.density
        val width = provider.minWidth
        val height = provider.minHeight
        val size = DpSize((width / density).dp, (height / density).dp)
        val remote = runBlocking { widget.compose(context, size = size) }
        instrumentation.runOnMainSync {
            val host = FrameLayout(context)
            host.addView(remote.apply(context, host))
            host.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
            )
            host.layout(0, 0, width, height)
            val labels = textViews(host)
            val matches = labels.filter {
                it.text.toString() == context.getString(R.string.shortcut_journal_short)
            }
            assertEquals("Rendered widget labels: ${labels.map { it.text }}", 1, matches.size)
            val button = matches.single()
            assertEquals(
                context.getString(R.string.shortcut_journal_long),
                button.contentDescription.toString(),
            )
            assertTrue(button.isClickable)
            assertTrue(button.width >= (48 * density).roundToInt())
            assertTrue(button.height >= (48 * density).roundToInt())
            val text = checkNotNull(button.layout)
            assertEquals(1, text.lineCount)
            assertEquals(0, text.getEllipsisCount(0))
            assertTrue(
                "Widget text needs ${text.height}px, available " +
                    "${button.height - button.compoundPaddingTop - button.compoundPaddingBottom}px",
                text.height <=
                    button.height - button.compoundPaddingTop - button.compoundPaddingBottom,
            )
        }
    }

    private fun textViews(view: View): List<TextView> = buildList {
        if (view is TextView) add(view)
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) addAll(textViews(view.getChildAt(index)))
        }
    }
}
