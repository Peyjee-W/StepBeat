package com.stepbeat.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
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
import androidx.glance.layout.fillMaxWidth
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
import com.stepbeat.app.data.repository.PresetCatalog
import com.stepbeat.app.domain.model.PetCompanionState
import com.stepbeat.app.ui.illustrations.PetWidgetBitmapRenderer
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * 2×2 马卡龙桌面小组件：真机渲染可爱线条小宠图形 + 地标真实进度条（点击直达首页）
 */
class LandmarkPetWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as StepBeatApplication
        val records = app.container.repository.allRecordsFlow.first()
        val prefs = app.container.preferencesStore.preferencesFlow.first()
        val progressMap = app.container.repository.landmarkProgressMapFlow.first()

        val landmark = PresetCatalog.landmarkById(PresetCatalog.DEFAULT_LANDMARK_ID)
        val meters = progressMap[landmark.id]?.accumulatedMeters ?: 0.0
        val progress = (meters / landmark.heightMeters.toDouble()).coerceIn(0.0, 1.0).toFloat()
        val pct = (progress * 100f).roundToInt()
        val pet = PetCompanionState.compute(prefs.petType, prefs.equippedAccessoriesCsv, records)
        val petBitmap = PetWidgetBitmapRenderer.renderPetAvatar(
            species = pet.species,
            mood = pet.mood,
            equipped = pet.equippedAccessories,
            sizePx = 180,
        )

        val openHomeIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(24.dp)
                    .background(ColorProvider(Color(0xFF9EB1F6)))
                    .clickable(actionStartActivity(openHomeIntent))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = landmark.name,
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF111111)),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(50.dp)
                            .background(ColorProvider(Color(0xFF111111)))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "$pct%",
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(4.dp))
                LinearProgressIndicator(
                    progress = progress.coerceAtLeast(0.03f),
                    modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                    color = ColorProvider(Color(0xFF111111)),
                    backgroundColor = ColorProvider(Color(0x88FFFFFF)),
                )
                Spacer(modifier = GlanceModifier.height(3.dp))
                Text(
                    text = "${meters.roundToInt()}m / ${landmark.heightMeters}m",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF232732)),
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )

                Spacer(modifier = GlanceModifier.height(8.dp))
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .cornerRadius(16.dp)
                        .background(ColorProvider(Color(0xFFFFFFFF)))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(petBitmap),
                        contentDescription = pet.species.displayName,
                        modifier = GlanceModifier.size(40.dp),
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = pet.species.displayName,
                            style = TextStyle(
                                color = ColorProvider(Color(0xFF111111)),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                        Text(
                            text = pet.altitudeLayer.label,
                            style = TextStyle(
                                color = ColorProvider(Color(0xFF5F6573)),
                                fontSize = 10.sp,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

class LandmarkPetWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LandmarkPetWidget()
}
