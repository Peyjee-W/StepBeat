package com.stepbeat.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.stepbeat.app.MainActivity
import com.stepbeat.app.StepBeatApplication
import kotlinx.coroutines.flow.first

/**
 * 4×1 马卡龙桌面小组件：完整展示周一至周日 7 个打卡圆点（绝不截断）+ 右侧纯黑「开练」
 */
class WeeklyCheckInWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as StepBeatApplication
        val weekly = app.container.repository.weeklyCheckInFlow.first()
        val days = listOf("一", "二", "三", "四", "五", "六", "日")

        val quickStartIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_QUICK_START, true)
        }

        provideContent {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(24.dp)
                    .background(ColorProvider(Color(0xFFFFFFFF)))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = if (weekly.streakDays > 0) "阶拍 · 连续打卡 ${weekly.streakDays} 天" else "阶拍 · 本周打卡",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF111111)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        days.forEachIndexed { idx, label ->
                            val checked = idx in weekly.checkedDayIndices
                            Box(
                                modifier = GlanceModifier
                                    .size(19.dp)
                                    .cornerRadius(9.5.dp)
                                    .background(
                                        ColorProvider(
                                            if (checked) Color(0xFFF2A359) else Color(0xFFEEF0F4),
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = TextStyle(
                                        color = ColorProvider(if (checked) Color.White else Color(0xFF8E95A3)),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                            if (idx < days.lastIndex) {
                                Spacer(modifier = GlanceModifier.width(3.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                Box(
                    modifier = GlanceModifier
                        .cornerRadius(50.dp)
                        .background(ColorProvider(Color(0xFF111111)))
                        .clickable(actionStartActivity(quickStartIntent))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "开练",
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

class WeeklyCheckInWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeeklyCheckInWidget()
}
