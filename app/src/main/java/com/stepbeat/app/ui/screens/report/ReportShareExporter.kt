package com.stepbeat.app.ui.screens.report

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import com.stepbeat.app.data.repository.LandmarkSpec
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * 原生 Canvas 离线渲染 1080×1720 阶拍马卡龙战报长图，支持保存到相册并调起系统分享。
 */
object ReportShareExporter {

    fun saveAndShareReport(
        context: Context,
        record: WorkoutRecordEntity,
        landmark: LandmarkSpec,
        accumulatedLandmarkMeters: Double,
    ): Boolean {
        return try {
            val bitmap = renderReportBitmap(record, landmark, accumulatedLandmarkMeters)
            saveToGallery(context, bitmap, "StepBeat_Report_${record.id}.png")

            val shareDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val shareFile = File(shareDir, "stepbeat_report_${record.id}.png")
            FileOutputStream(shareFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "我在阶拍 StepBeat 完成了 ${record.completedFloors} 层攀登（${"%.1f".format(record.elevationMeters)}m · 消耗 ${record.caloriesKcal} kcal）！",
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "分享阶拍训练战报").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun saveToGallery(context: Context, bitmap: Bitmap, fileName: String) {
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
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
    }

    private fun renderReportBitmap(
        record: WorkoutRecordEntity,
        landmark: LandmarkSpec,
        accumulatedLandmarkMeters: Double,
    ): Bitmap {
        val width = 1080
        val height = 1660
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 背景画布 #F8F9FB
        canvas.drawColor(Color.parseColor("#F8F9FB"))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val ink = Color.parseColor("#111111")
        val white = Color.WHITE
        val muted = Color.parseColor("#5F6573")

        // 顶部品牌标题
        paint.color = ink
        paint.textSize = 52f
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("阶拍 StepBeat · 训练战报", width / 2f, 110f, paint)

        // 1. 香芋紫主视觉卡
        val heroRect = RectF(64f, 160f, width - 64f, 540f)
        paint.shader = LinearGradient(
            heroRect.left,
            heroRect.top,
            heroRect.right,
            heroRect.bottom,
            Color.parseColor("#DFB5F5"),
            Color.parseColor("#E5C1F8"),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(heroRect, 72f, 72f, paint)
        paint.shader = null

        paint.textAlign = Paint.Align.LEFT
        paint.color = ink
        paint.textSize = 40f
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        canvas.drawText("太棒了！今日攀登完成", 120f, 245f, paint)

        paint.textSize = 140f
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        canvas.drawText("${record.completedFloors} 层", 120f, 400f, paint)

        // 纯黑胶囊副标签
        val pillRect = RectF(120f, 435f, 650f, 505f)
        paint.color = ink
        canvas.drawRoundRect(pillRect, 35f, 35f, paint)
        paint.color = white
        paint.textSize = 34f
        canvas.drawText(
            "均速 ${record.averageSpm} SPM · ${"%.1f".format(record.elevationMeters)} m",
            156f,
            482f,
            paint,
        )

        // 2. 全程强度分布卡片
        val chartCard = RectF(64f, 590f, width - 64f, 1020f)
        paint.color = white
        canvas.drawRoundRect(chartCard, 64f, 64f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.parseColor("#ECEEF2")
        canvas.drawRoundRect(chartCard, 64f, 64f, paint)
        paint.style = Paint.Style.FILL

        paint.color = ink
        paint.textSize = 42f
        canvas.drawText("全程强度分布", 116f, 668f, paint)

        val peakPill = RectF(width - 370f, 622f, width - 110f, 686f)
        paint.color = ink
        canvas.drawRoundRect(peakPill, 32f, 32f, paint)
        paint.color = white
        paint.textSize = 32f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("峰值 Level ${record.peakLevel}", peakPill.centerX(), 666f, paint)

        // 绘制圆角强度柱
        val levels = record.parsedMinuteLevels()
        val barAreaLeft = 116f
        val barAreaRight = width - 116f
        val barAreaBottom = 960f
        val barMaxHeight = 220f
        val count = levels.size.coerceAtLeast(1)
        val slotW = (barAreaRight - barAreaLeft) / count
        val barW = (slotW * 0.62f).coerceIn(14f, 44f)
        val peakThreshold = (record.peakLevel - 1).coerceAtLeast(10)

        levels.forEachIndexed { idx, lvl ->
            val h = barMaxHeight * (lvl / 20f).coerceIn(0.18f, 1.0f)
            val cx = barAreaLeft + idx * slotW + slotW / 2f
            val r = RectF(cx - barW / 2f, barAreaBottom - h, cx + barW / 2f, barAreaBottom)
            paint.color = if (lvl >= 12 || lvl >= peakThreshold) {
                Color.parseColor("#F2A359")
            } else {
                Color.parseColor("#9EB1F6")
            }
            canvas.drawRoundRect(r, barW / 2f, barW / 2f, paint)
        }

        // 3. 三列马卡龙小卡
        val kpiTop = 1068f
        val kpiBottom = 1268f
        val gap = 24f
        val colW = (width - 128f - gap * 2) / 3f
        val mins = record.durationSeconds / 60
        val secs = record.durationSeconds % 60
        val kpis = listOf(
            Triple("#E9F0FE", "总时长", "%02d:%02d".format(mins, secs)),
            Triple("#FDEEE0", "总台阶", "${record.totalSteps} 步"),
            Triple("#EBF7F0", "消耗", "${record.caloriesKcal} kcal"),
        )
        kpis.forEachIndexed { idx, (bgHex, label, value) ->
            val left = 64f + idx * (colW + gap)
            val rect = RectF(left, kpiTop, left + colW, kpiBottom)
            paint.color = Color.parseColor(bgHex)
            canvas.drawRoundRect(rect, 48f, 48f, paint)

            paint.textAlign = Paint.Align.LEFT
            paint.color = muted
            paint.textSize = 32f
            canvas.drawText(label, left + 36f, kpiTop + 72f, paint)

            paint.color = ink
            paint.textSize = 52f
            canvas.drawText(value, left + 36f, kpiTop + 150f, paint)
        }

        // 4. 地标累计进度卡
        val lmCard = RectF(64f, 1316f, width - 64f, 1546f)
        paint.color = white
        canvas.drawRoundRect(lmCard, 64f, 64f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.parseColor("#ECEEF2")
        canvas.drawRoundRect(lmCard, 64f, 64f, paint)
        paint.style = Paint.Style.FILL

        val progressRatio = (accumulatedLandmarkMeters / landmark.heightMeters.toDouble()).coerceIn(0.0, 1.0)
        val pct = (progressRatio * 100.0).roundToInt()

        paint.textAlign = Paint.Align.LEFT
        paint.color = ink
        paint.textSize = 42f
        canvas.drawText("${landmark.name}累计进度", 120f, 1396f, paint)

        paint.color = muted
        paint.textSize = 34f
        canvas.drawText("${accumulatedLandmarkMeters.roundToInt()}m / ${landmark.heightMeters}m", 120f, 1448f, paint)

        val trackRect = RectF(120f, 1476f, width - 120f, 1516f)
        paint.color = Color.parseColor("#ECEEF2")
        canvas.drawRoundRect(trackRect, 20f, 20f, paint)

        val fillW = (trackRect.width() * progressRatio.toFloat()).coerceAtLeast(48f)
        val fillRect = RectF(trackRect.left, trackRect.top, trackRect.left + fillW, trackRect.bottom)
        paint.color = Color.parseColor("#9EB1F6")
        canvas.drawRoundRect(fillRect, 20f, 20f, paint)

        val badgeX = (fillRect.right).coerceIn(trackRect.left + 70f, trackRect.right - 70f)
        val badgeRect = RectF(badgeX - 64f, 1468f, badgeX + 64f, 1524f)
        paint.color = ink
        canvas.drawRoundRect(badgeRect, 28f, 28f, paint)
        paint.color = white
        paint.textSize = 30f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("$pct%", badgeRect.centerX(), 1506f, paint)

        // 底部轻水印
        paint.color = muted
        paint.textSize = 28f
        canvas.drawText("阶拍 StepBeat · 每一阶都有节奏", width / 2f, height - 42f, paint)

        return bitmap
    }
}
