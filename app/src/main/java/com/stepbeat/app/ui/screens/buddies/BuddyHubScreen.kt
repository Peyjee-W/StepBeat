package com.stepbeat.app.ui.screens.buddies

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.data.network.BuddyRankItem
import com.stepbeat.app.domain.model.AchievementBadge
import com.stepbeat.app.domain.model.HandDrawnBadgeIcon
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme

/**
 * 云端「爬楼搭子」联机中心：
 * - 我的 6 位搭子码 & 互加好友
 * - 实时「共爬房间」（2-6人，创建/输入 4 位房间号）
 * - 异步「影子战书」（输入搭子 6 位战书口令离线同屏竞速）
 * - 搭子本周总爬升排行 + 超过 2 天未练一键「催一催」
 */
@Composable
fun BuddyHubScreen(
    isLoggedIn: Boolean,
    myBuddyCode: String,
    ranking: List<BuddyRankItem>,
    unlockedBadges: List<AchievementBadge> = emptyList(),
    onOpenAuth: () -> Unit,
    onAddBuddy: (String) -> Unit,
    onNudgeBuddy: (Long, String) -> Unit,
    onCreateCoClimbRoom: () -> Unit,
    onJoinCoClimbRoom: (String) -> Unit,
    onAcceptGhostCode: (String) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    var buddyCodeInput by remember { mutableStateOf("") }
    var roomCodeInput by remember { mutableStateOf("") }
    var ghostCodeInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 顶栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = CircleShape,
                color = StepBeatPalette.CardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "返回",
                        tint = colors.inkBlack,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Text("爬楼搭子联机", style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp), color = colors.inkBlack)
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.subtleChipBg,
                modifier = Modifier
                    .clip(StepBeatRadii.Pill)
                    .clickable(onClick = onRefresh),
            ) {
                Text(
                    text = "刷新",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkBlack,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }

        // 个人彩蛋成就徽章展示墙
        if (unlockedBadges.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.StandardCard,
                color = StepBeatPalette.CardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "🏅 我的爬楼勋章墙（已解锁 ${unlockedBadges.size} 枚）",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkBlack,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        unlockedBadges.forEach { badge ->
                            Surface(shape = StepBeatRadii.Pill, color = badge.bgColor) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    HandDrawnBadgeIcon(badge = badge, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(badge.title, style = MaterialTheme.typography.labelMedium, color = colors.inkBlack)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!isLoggedIn) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.HeroCard,
                color = colors.periwinkle,
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Text("登录后解锁云端搭子联机", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "生成你的专属 6 位搭子码，创建 2–6 人实时共爬房间（支持拍一拍加油）、互发影子战书与周榜催练。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkBlack.copy(alpha = 0.80f),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onOpenAuth),
                    ) {
                        Text(
                            text = "前往登录 / 注册 →",
                            style = MaterialTheme.typography.labelLarge,
                            color = StepBeatPalette.PureWhite,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                        )
                    }
                }
            }
        } else {
            // 1. 我的搭子码 & 加好友
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.HeroCard,
                color = colors.periwinkle,
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("我的专属搭子码", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                        Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                            Text(
                                text = myBuddyCode.ifBlank { "同步中..." },
                                style = MaterialTheme.typography.titleSmall,
                                color = StepBeatPalette.PureWhite,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = buddyCodeInput,
                            onValueChange = { buddyCodeInput = it.uppercase() },
                            placeholder = { Text("输入搭子码（如 SB8291）") },
                            singleLine = true,
                            shape = StepBeatRadii.MetricCard,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = StepBeatRadii.Pill,
                            color = colors.inkBlack,
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .clip(StepBeatRadii.Pill)
                                .clickable {
                                    if (buddyCodeInput.isNotBlank()) {
                                        onAddBuddy(buddyCodeInput)
                                        buddyCodeInput = ""
                                    }
                                },
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text("加搭子", style = MaterialTheme.typography.labelLarge, color = StepBeatPalette.PureWhite, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 2. 实时共爬房间（2-6人）
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.StandardCard,
                color = colors.lavender,
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🔥 实时共爬房间（2–6 人）", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                    Text(
                        text = "实时同屏查看搭子爬楼进度条，点击头像即可「拍一拍加油」（双震动 + 语音播报），楼梯间断网不影响本地训练。",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkBlack.copy(alpha = 0.78f),
                    )
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onCreateCoClimbRoom),
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text("创建共爬房间并开练 →", style = MaterialTheme.typography.labelLarge, color = StepBeatPalette.PureWhite)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = roomCodeInput,
                            onValueChange = { roomCodeInput = it.filter(Char::isDigit).take(4) },
                            placeholder = { Text("输入 4 位房间号") },
                            singleLine = true,
                            shape = StepBeatRadii.MetricCard,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = StepBeatRadii.Pill,
                            color = StepBeatPalette.CardSurface,
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .clip(StepBeatRadii.Pill)
                                .clickable {
                                    if (roomCodeInput.length == 4) {
                                        onJoinCoClimbRoom(roomCodeInput)
                                        roomCodeInput = ""
                                    }
                                },
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text("加入房间", style = MaterialTheme.typography.labelLarge, color = colors.inkBlack, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 3. 异步影子战书口令
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.StandardCard,
                color = colors.pastelBlue,
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("👻 接收搭子影子战书", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                    Text(
                        text = "输入搭子从战报页生成的战书口令，下载配速轨迹即可离线同屏竞速！",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = ghostCodeInput,
                            onValueChange = { ghostCodeInput = it.uppercase() },
                            placeholder = { Text("输入 6 位战书口令") },
                            singleLine = true,
                            shape = StepBeatRadii.MetricCard,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = StepBeatRadii.Pill,
                            color = colors.inkBlack,
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .clip(StepBeatRadii.Pill)
                                .clickable {
                                    if (ghostCodeInput.isNotBlank()) {
                                        onAcceptGhostCode(ghostCodeInput)
                                        ghostCodeInput = ""
                                    }
                                },
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text("迎战 →", style = MaterialTheme.typography.labelLarge, color = StepBeatPalette.PureWhite, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 4. 搭子本周爬升排行榜 & 催练
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.StandardCard,
                color = StepBeatPalette.CardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🏆 搭子本周总爬升榜", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                    if (ranking.isEmpty()) {
                        Text("暂无排行数据，快添加搭子一起冲榜吧！", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    } else {
                        ranking.forEachIndexed { idx, item ->
                            Surface(
                                shape = StepBeatRadii.MetricCard,
                                color = if (item.isMe) colors.pastelLavender else colors.canvas,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("#${idx + 1}", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = if (item.isMe) "${item.nickname}（我）" else item.nickname,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.inkBlack,
                                            )
                                            Text(
                                                text = "本周 ${item.weeklyMeters}m · ${item.weeklyFloors} 层",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary,
                                            )
                                        }
                                    }
                                    if (item.canNudge) {
                                        Surface(
                                            shape = StepBeatRadii.Pill,
                                            color = colors.apricotOrange,
                                            modifier = Modifier
                                                .clip(StepBeatRadii.Pill)
                                                .clickable { onNudgeBuddy(item.userId, item.nickname) },
                                        ) {
                                            Text(
                                                text = "催一催",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.inkBlack,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
