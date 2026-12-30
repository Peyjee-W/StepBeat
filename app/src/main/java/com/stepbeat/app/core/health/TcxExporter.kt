package com.stepbeat.app.core.health

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.stepbeat.app.core.engine.LevelSpec
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * 纯 Kotlin 零依赖生成标准 Garmin Training Center XML (.tcx)，
 * 适配 Strava / Garmin Connect / COROS 高驰导入，包含逐分钟时间戳、海拔、步频与热量。
 */
object TcxExporter {

    private val isoUtc = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC)

    fun exportAndShareTcx(context: Context, record: WorkoutRecordEntity): Boolean {
        return try {
            val xml = buildTcxXml(record)
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(dir, "StepBeat_${record.id}_${record.completedFloors}floors.tcx")
            file.writeText(xml, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.garmin.tcx+xml"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "StepBeat 爬楼训练记录 (${record.completedFloors}层).tcx")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "导出标准 .TCX 运动文件").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        } catch (_: Exception) {
            false
        }
    }

    fun buildTcxXml(record: WorkoutRecordEntity): String {
        val startInstant = Instant.ofEpochMilli(record.startedAtMillis)
        val startIso = isoUtc.format(startInstant)
        val levels = record.parsedMinuteLevels().ifEmpty { listOf(record.peakLevel.coerceAtLeast(1)) }
        val totalSec = record.durationSeconds.coerceAtLeast(1)
        val totalMeters = record.elevationMeters

        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine(
            """<TrainingCenterDatabase xmlns="http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">""",
        )
        sb.appendLine("""  <Activities>""")
        sb.appendLine("""    <Activity Sport="Other">""")
        sb.appendLine("""      <Id>$startIso</Id>""")
        sb.appendLine("""      <Lap StartTime="$startIso">""")
        sb.appendLine("""        <TotalTimeSeconds>$totalSec</TotalTimeSeconds>""")
        sb.appendLine("""        <DistanceMeters>${"%.1f".format(totalMeters)}</DistanceMeters>""")
        sb.appendLine("""        <Calories>${record.caloriesKcal}</Calories>""")
        sb.appendLine("""        <Intensity>Active</Intensity>""")
        sb.appendLine("""        <TriggerMethod>Manual</TriggerMethod>""")
        sb.appendLine("""        <Track>""")

        val pointCount = levels.size.coerceAtLeast(1)
        levels.forEachIndexed { idx, lvl ->
            val secOffset = ((idx.toDouble() / pointCount) * totalSec).toLong()
            val tIso = isoUtc.format(startInstant.plusSeconds(secOffset))
            val alt = totalMeters * ((idx + 1).toDouble() / pointCount)
            val spm = LevelSpec.of(lvl).spm
            sb.appendLine("""          <Trackpoint>""")
            sb.appendLine("""            <Time>$tIso</Time>""")
            sb.appendLine("""            <AltitudeMeters>${"%.2f".format(alt)}</AltitudeMeters>""")
            sb.appendLine("""            <DistanceMeters>${"%.2f".format(alt)}</DistanceMeters>""")
            sb.appendLine("""            <Cadence>${(spm / 2).coerceIn(12, 120)}</Cadence>""")
            sb.appendLine("""          </Trackpoint>""")
        }

        sb.appendLine("""        </Track>""")
        sb.appendLine("""      </Lap>""")
        sb.appendLine("""      <Notes>StepBeat Stair Climbing - ${record.modeName} - ${record.completedFloors} floors (${record.totalSteps} steps)</Notes>""")
        sb.appendLine("""    </Activity>""")
        sb.appendLine("""  </Activities>""")
        sb.appendLine("""</TrainingCenterDatabase>""")
        return sb.toString()
    }
}
