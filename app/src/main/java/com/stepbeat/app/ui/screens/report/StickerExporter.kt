package com.stepbeat.app.ui.screens.report

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.stepbeat.app.core.location.BuildingLocationHelper
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import com.stepbeat.app.data.repository.LandmarkSpec
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

enum class StickerTemplate(val label: String) {
    VERTICAL_STATS("竖版数据条"),
    INTENSITY_BADGE("强度柱徽章"),
    LANDMARK_STAMP("地标进度印章"),
}

enum class StickerThemeMode(val label: String) {
    WHITE_HIGHLIGHT("纯白高光（贴暗图）"),
    DARK_MACARON("深黑马卡龙（贴亮图）"),
}

/**
 * 3x 高清透明底 PNG 战报贴纸渲染与导出器：
 * 严格使用 Bitmap.Config.ARGB_8888 + Color.TRANSPARENT，无损导出保留 Alpha 通道，相册绝无黑底。
 */
object StickerExporter {

    fun saveAndShareSticker(
        context: Context,
        record: WorkoutRecordEntity,
        landmark: LandmarkSpec,
        accumulatedMeters: Double,
        template: StickerTemplate,
        themeMode: StickerThemeMode,
        customLocationName: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        showLocationWatermark: Boolean = true,
        showCoordinates: Boolean = false,
        badgeStampText: String? = null,
    ): Boolean {
        return try {
            val bitmap = renderTransparentSticker(
                record = record,
                landmark = landmark,
                accumulatedMeters = accumulatedMeters,
                template = template,
                themeMode = themeMode,
                customLocationName = customLocationName,
                latitude = latitude,
                longitude = longitude,
                showLocationWatermark = showLocationWatermark,
                showCoordinates = showCoordinates,
                badgeStampText = badgeStampText,
            )
            val fileName = "StepBeat_Sticker_${template.name.lowercase()}_${record.id}.png"
            savePngToGallery(context, bitmap, fileName)

            val shareDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val shareFile = File(shareDir, fileName)
            FileOutputStream(shareFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享透明底战报贴纸").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun savePngToGallery(context: Context, bitmap: Bitmap, fileName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/StepBeat")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
    }

    fun renderTransparentSticker(
        record: WorkoutRecordEntity,
        landmark: LandmarkSpec,
        accumulatedMeters: Double,
        template: StickerTemplate,
        themeMode: StickerThemeMode,
        customLocationName: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        showLocationWatermark: Boolean = true,
        showCoordinates: Boolean = false,
        badgeStampText: String? = null,
    ): Bitmap {
        val (w, h) = when (template) {
            StickerTemplate.VERTICAL_STATS -> 900 to 1260
            StickerTemplate.INTENSITY_BADGE -> 1080 to 900
            StickerTemplate.LANDMARK_STAMP -> 1020 to 1020
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bmp)

        val isWhite = themeMode == StickerThemeMode.WHITE_HIGHLIGHT
        val primary = if (isWhite) Color.WHITE else Color.parseColor("#111111")
        val secondary = if (isWhite) Color.argb(200, 255, 255, 255) else Color.parseColor("#5F6573")
        val accentBlue = if (isWhite) Color.parseColor("#C7D4FF") else Color.parseColor("#9EB1F6")
        val accentOrange = Color.parseColor("#F2A359")

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val mins = record.durationSeconds / 60
        val secs = record.durationSeconds % 60
        val durationStr = "%02d:%02d".format(mins, secs)

        when (template) {
            StickerTemplate.VERTICAL_STATS -> {
                // 品牌小胶囊
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 6f
                paint.color = primary
                canvas.drawRoundRect(RectF(80f, 80f, 440f, 152f), 36f, 36f, paint)
                paint.style = Paint.Style.FILL
                paint.textSize = 36f
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                canvas.drawText("阶拍 STEPBEAT", 122f, 129f, paint)

                // 超大层数（先以 210f 精确测量宽度再绘制单位「层」，杜绝 1~3 位数重叠或偏移）
                paint.textSize = 210f
                val floorsText = "${record.completedFloors}"
                val floorsWidth = paint.measureText(floorsText)
                canvas.drawText(floorsText, 80f, 380f, paint)
                paint.textSize = 68f
                canvas.drawText("层", 80f + floorsWidth + 18f, 380f, paint)

                // 竖向 3 组极简指标
                val rows = listOf(
                    "累计攀升" to "${"%.1f".format(record.elevationMeters)} m",
                    "运动时长" to durationStr,
                    "平均步频" to "${record.averageSpm} SPM",
                    "消耗热量" to "${record.caloriesKcal} kcal",
                )
                var y = 520f
                rows.forEach { (label, value) ->
                    paint.color = secondary
                    paint.textSize = 38f
                    paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    canvas.drawText(label, 84f, y, paint)
                    paint.color = primary
                    paint.textSize = 68f
                    paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    canvas.drawText(value, 84f, y + 74f, paint)
                    y += 168f
                }

                // 底部阶梯装饰线
                paint.color = accentOrange
                paint.strokeWidth = 10f
                paint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(84f, h - 90f, 320f, h - 90f, paint)
            }

            StickerTemplate.INTENSITY_BADGE -> {
                // 半透明描边徽章框（内部保持全透明）
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 8f
                paint.color = primary
                canvas.drawRoundRect(RectF(56f, 56f, w - 56f, h - 56f), 72f, 72f, paint)
                paint.style = Paint.Style.FILL

                paint.color = primary
                paint.textSize = 54f
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                canvas.drawText("STEPBEAT · ${record.completedFloors} 层", 116f, 158f, paint)

                paint.color = secondary
                paint.textSize = 38f
                canvas.drawText("$durationStr  ·  ${"%.1f".format(record.elevationMeters)}m  ·  ${record.caloriesKcal} kcal", 116f, 224f, paint)

                // 强度圆角柱状图
                val levels = record.parsedMinuteLevels()
                val leftX = 116f
                val rightX = w - 116f
                val bottomY = h - 180f
                val maxH = 380f
                val slotW = (rightX - leftX) / levels.size.coerceAtLeast(1)
                val barW = (slotW * 0.62f).coerceIn(16f, 44f)
                levels.forEachIndexed { idx, lvl ->
                    val bh = maxH * (lvl / 20f).coerceIn(0.18f, 1f)
                    val cx = leftX + idx * slotW + slotW / 2f
                    paint.color = if (lvl >= 12) accentOrange else accentBlue
                    canvas.drawRoundRect(RectF(cx - barW / 2f, bottomY - bh, cx + barW / 2f, bottomY), barW / 2f, barW / 2f, paint)
                }

                paint.color = primary
                paint.textSize = 36f
                canvas.drawText("PEAK LEVEL ${record.peakLevel}  ·  AVG ${record.averageSpm} SPM", 116f, h - 102f, paint)
            }

            StickerTemplate.LANDMARK_STAMP -> {
                val cx = w / 2f
                val cy = h / 2f
                // 双层圆环印章框
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 10f
                paint.color = primary
                canvas.drawCircle(cx, cy, 430f, paint)
                paint.strokeWidth = 4f
                canvas.drawCircle(cx, cy, 396f, paint)
                paint.style = Paint.Style.FILL

                val pct = ((accumulatedMeters / landmark.heightMeters.toDouble()).coerceIn(0.0, 1.0) * 100.0).roundToInt()

                paint.textAlign = Paint.Align.CENTER
                paint.color = secondary
                paint.textSize = 38f
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                canvas.drawText("STEPBEAT LANDMARK", cx, cy - 220f, paint)

                paint.color = primary
                paint.textSize = 72f
                canvas.drawText(landmark.name, cx, cy - 110f, paint)

                paint.color = accentOrange
                paint.textSize = 180f
                canvas.drawText("$pct%", cx, cy + 70f, paint)

                paint.color = primary
                paint.textSize = 44f
                canvas.drawText("${accumulatedMeters.roundToInt()}m / ${landmark.heightMeters}m", cx, cy + 165f, paint)

                paint.color = secondary
                paint.textSize = 36f
                canvas.drawText("本次攀登 ${record.completedFloors} 层 · $durationStr", cx, cy + 245f, paint)
            }
        }
        // 可选自定义运动地点水印（若未选择楼栋则自动隐藏且不留空）
        val locName = customLocationName?.trim()?.takeIf { it.isNotBlank() }
        if (showLocationWatermark && locName != null) {
            drawLocationWatermark(
                canvas = canvas,
                width = w,
                height = h,
                locationName = locName,
                coordText = if (showCoordinates && latitude != null && longitude != null) {
                    BuildingLocationHelper.formatCoordinates(latitude, longitude)
                } else {
                    null
                },
                primaryColor = primary,
                secondaryColor = secondary,
            )
        }
        // 可选彩蛋成就徽章印章（位于左下角，与右下角地点水印平衡）
        val stamp = badgeStampText?.trim()?.takeIf { it.isNotBlank() }
        if (stamp != null) {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primary
                textSize = 32f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val tw = badgePaint.measureText(stamp)
            val rect = RectF(80f, h - 142f, 80f + tw + 56f, h - 76f)
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primary
                style = Paint.Style.STROKE
                strokeWidth = 4.5f
            }
            canvas.drawRoundRect(rect, 33f, 33f, pillPaint)
            canvas.drawText(stamp, rect.left + 28f, rect.bottom - 20f, badgePaint)
        }
        return bmp
    }

    private fun drawLocationWatermark(
        canvas: Canvas,
        width: Int,
        height: Int,
        locationName: String,
        coordText: String?,
        primaryColor: Int,
        secondaryColor: Int,
    ) {
        val rightX = width - 84f
        val baseY = if (coordText != null) height - 118f else height - 88f

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val nameWidth = textPaint.measureText(locationName)
        canvas.drawText(locationName, rightX, baseY, textPaint)

        // 极简线条定位图钉图标（位于自定义地点名左侧）
        val pinX = rightX - nameWidth - 28f
        val pinY = baseY - 14f
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawCircle(pinX, pinY - 6f, 11f, pinPaint)
        canvas.drawCircle(pinX, pinY - 6f, 3.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor })
        canvas.drawLine(pinX - 8f, pinY + 2f, pinX, pinY + 14f, pinPaint)
        canvas.drawLine(pinX + 8f, pinY + 2f, pinX, pinY + 14f, pinPaint)

        if (coordText != null) {
            val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryColor
                textSize = 24f
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(coordText, rightX, baseY + 34f, coordPaint)
        }
    }
}
