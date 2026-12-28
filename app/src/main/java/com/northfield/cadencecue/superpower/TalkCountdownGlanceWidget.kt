package com.northfield.cadencecue.superpower

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.northfield.cadencecue.MainActivity
import com.northfield.cadencecue.R
import com.northfield.cadencecue.data.local.CadenceDatabase
import com.northfield.cadencecue.data.local.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class WidgetSnapshot(
    val talkTitle: String,
    val countdownLabel: String,
    val lastTakeSummary: String,
)

class TalkCountdownGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            TalkCountdownWidgetContent(context, snapshot)
        }
    }

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot = withContext(Dispatchers.IO) {
        val prefs = UserPreferencesRepository(context).getSnapshot()
        val latestTake = runCatching {
            CadenceDatabase.getInstance(context).cadenceDao().getLatestTake()
        }.getOrNull()

        val countdownLabel = formatCountdown(context, prefs.upcomingTalkEpochMs)
        val lastSummary = if (latestTake != null) {
            context.getString(
                R.string.widget_last_take_stats,
                latestTake.averageWpm,
                latestTake.fillerCount,
            )
        } else {
            context.getString(R.string.widget_ready_prompt)
        }

        WidgetSnapshot(
            talkTitle = prefs.upcomingTalkTitle.ifBlank { context.getString(R.string.app_name) },
            countdownLabel = countdownLabel,
            lastTakeSummary = lastSummary,
        )
    }

    private fun formatCountdown(context: Context, targetEpochMs: Long): String {
        if (targetEpochMs <= 0L) return context.getString(R.string.widget_countdown_unscheduled)
        val diffMs = targetEpochMs - System.currentTimeMillis()
        if (diffMs <= 0L) return context.getString(R.string.widget_countdown_today)
        val days = TimeUnit.MILLISECONDS.toDays(diffMs)
        val hours = TimeUnit.MILLISECONDS.toHours(diffMs) % 24L
        return if (days > 0L) {
            context.getString(R.string.widget_countdown_days_hours, days.toInt(), hours.toInt())
        } else {
            context.getString(R.string.widget_countdown_hours, hours.coerceAtLeast(1L).toInt())
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            runCatching {
                val manager = GlanceAppWidgetManager(context)
                val ids = manager.getGlanceIds(TalkCountdownGlanceWidget::class.java)
                ids.forEach { glanceId ->
                    TalkCountdownGlanceWidget().update(context, glanceId)
                }
            }
        }
    }
}

@Composable
private fun TalkCountdownWidgetContent(context: Context, snapshot: WidgetSnapshot) {
    val launchIntent = Intent(context, MainActivity::class.java).apply {
        action = QuickRehearsalTileService.ACTION_INSTANT_REHEARSAL
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Color(0xFF0F1218))
            .padding(14.dp)
            .clickable(actionStartActivity(launchIntent)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = context.getString(R.string.app_name),
                style = TextStyle(
                    color = ColorProvider(Color(0xFFF08C36)),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = snapshot.countdownLabel,
                style = TextStyle(
                    color = ColorProvider(Color(0xFF4DB3C4)),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
        Text(
            text = snapshot.talkTitle,
            maxLines = 1,
            style = TextStyle(
                color = ColorProvider(Color(0xFFF0F3F8)),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = snapshot.lastTakeSummary,
            maxLines = 1,
            style = TextStyle(
                color = ColorProvider(Color(0xFFB8C0CC)),
                fontSize = 12.sp,
            ),
        )
    }
}

class TalkCountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TalkCountdownGlanceWidget()
}
