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
import kotlin.math.max

class TalkCountdownWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = UserPreferencesRepository(context).getSnapshot()
        val latestTake = runCatching {
            CadenceDatabase.getInstance(context).takeDao().getLatestTake()
        }.getOrNull()
        val daysLeft = if (prefs.upcomingTalkEpochMs > System.currentTimeMillis()) {
            max(1L, (prefs.upcomingTalkEpochMs - System.currentTimeMillis()) / 86_400_000L)
        } else {
            0L
        }

        provideContent {
            TalkWidgetContent(
                context = context,
                talkTitle = prefs.upcomingTalkTitle,
                daysLeft = daysLeft,
                lastWpm = latestTake?.averageWpm ?: 0,
                lastFillers = latestTake?.fillerCount ?: 0,
            )
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            val manager = GlanceAppWidgetManager(context)
            val ids = manager.getGlanceIds(TalkCountdownWidget::class.java)
            ids.forEach { glanceId ->
                TalkCountdownWidget().update(context, glanceId)
            }
        }
    }
}

@Composable
private fun TalkWidgetContent(
    context: Context,
    talkTitle: String,
    daysLeft: Long,
    lastWpm: Int,
    lastFillers: Int,
) {
    val bgSlate = ColorProvider(Color(0xFF0F1218))
    val cardBg = ColorProvider(Color(0xFF161B24))
    val amber = ColorProvider(Color(0xFFF08C36))
    val teal = ColorProvider(Color(0xFF4DB3C4))
    val ink = ColorProvider(Color(0xFFF0F3F8))
    val muted = ColorProvider(Color(0xFFB8C0CC))

    val rehearseIntent = Intent(context, MainActivity::class.java).apply {
        action = QuickRehearsalTileService.ACTION_INSTANT_REHEARSAL
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgSlate)
            .padding(12.dp)
            .clickable(actionStartActivity(rehearseIntent)),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(
            text = talkTitle,
            style = TextStyle(color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            val countdownLabel = if (daysLeft > 0L) {
                context.getString(R.string.widget_days_left, daysLeft.toInt())
            } else {
                context.getString(R.string.widget_today_label)
            }
            Text(
                text = countdownLabel,
                style = TextStyle(color = amber, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = if (lastWpm > 0) "$lastWpm WPM · $lastFillers" else "-- WPM",
                style = TextStyle(color = teal, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            )
        }
        Spacer(modifier = GlanceModifier.height(8.dp))
        Text(
            text = context.getString(R.string.widget_rehearse_cta),
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(cardBg)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            style = TextStyle(color = muted, fontSize = 12.sp, fontWeight = FontWeight.Bold),
        )
    }
}

class TalkCountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TalkCountdownWidget()
}
