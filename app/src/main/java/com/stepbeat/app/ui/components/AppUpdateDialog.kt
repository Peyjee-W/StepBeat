package com.stepbeat.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.stepbeat.app.core.update.AppUpdateInfo
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme

@Composable
fun AppUpdateDialog(
    info: AppUpdateInfo,
    onDismiss: () -> Unit,
    onDownloadNow: (AppUpdateInfo) -> Unit,
) {
    val colors = StepBeatTheme.colors
    val formattedNotes = remember(info.releaseNotes) {
        parseSimpleMarkdown(info.releaseNotes, colors.inkBlack, colors.textSecondary)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = StepBeatRadii.HeroCard,
            color = StepBeatPalette.CardSurface,
            border = BorderStroke(1.dp, colors.cardBorder),
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.pastelBlue,
                ) {
                    Text(
                        text = "✨ 发现新版本 v${info.latestVersion}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkBlack,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "阶拍 StepBeat 有新版本啦",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.inkBlack,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "当前版本 v${info.currentVersion} → 最新版本 v${info.latestVersion}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    shape = StepBeatRadii.MetricCard,
                    color = colors.subtleChipBg,
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                    ) {
                        Text(
                            text = formattedNotes,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                            color = colors.inkBlack,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.subtleChipBg,
                        modifier = Modifier
                            .weight(1f)
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onDismiss),
                    ) {
                        Text(
                            text = "稍后再说",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkBlack,
                            modifier = Modifier
                                .padding(vertical = 12.dp)
                                .fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier
                            .weight(1.35f)
                            .clip(StepBeatRadii.Pill)
                            .clickable { onDownloadNow(info) },
                    ) {
                        Text(
                            text = "立即下载更新",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = StepBeatPalette.PureWhite,
                            modifier = Modifier
                                .padding(vertical = 12.dp)
                                .fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 轻量零依赖 Markdown 渲染器：
 * 支持 # / ## / ### 标题、- / * 列表圆点、**加粗**、以及 `行内代码` 样式渲染。
 */
private fun parseSimpleMarkdown(raw: String, ink: Color, secondary: Color): AnnotatedString {
    val lines = raw.replace("\r\n", "\n").split("\n")
    return buildAnnotatedString {
        var firstEmitted = false
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (firstEmitted) append("\n")
                return@forEach
            }
            if (firstEmitted) append("\n")
            firstEmitted = true

            when {
                trimmed.startsWith("### ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = ink)) {
                        appendInlineMarkdown(trimmed.removePrefix("### "), ink)
                    }
                }
                trimmed.startsWith("## ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = ink)) {
                        appendInlineMarkdown(trimmed.removePrefix("## "), ink)
                    }
                }
                trimmed.startsWith("# ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = ink)) {
                        appendInlineMarkdown(trimmed.removePrefix("# "), ink)
                    }
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = secondary)) {
                        append("• ")
                    }
                    appendInlineMarkdown(trimmed.drop(2), ink)
                }
                else -> {
                    appendInlineMarkdown(trimmed, ink)
                }
            }
        }
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(text: String, ink: Color) {
    val tokenRegex = Regex("""(\*\*[^*]+\*\*|`[^`]+`)""")
    var lastIdx = 0
    for (match in tokenRegex.findAll(text)) {
        if (match.range.first > lastIdx) {
            append(text.substring(lastIdx, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("**") && token.endsWith("**") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = ink)) {
                    append(token.substring(2, token.length - 2))
                }
            }
            token.startsWith("`") && token.endsWith("`") -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        background = StepBeatPalette.PastelBlue.copy(alpha = 0.75f),
                        color = ink,
                    ),
                ) {
                    append(" ${token.substring(1, token.length - 1)} ")
                }
            }
            else -> append(token)
        }
        lastIdx = match.range.last + 1
    }
    if (lastIdx < text.length) {
        append(text.substring(lastIdx))
    }
}
