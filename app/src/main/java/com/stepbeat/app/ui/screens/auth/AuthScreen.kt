package com.stepbeat.app.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme

@Composable
fun AuthScreen(
    initialServerUrl: String,
    isLoading: Boolean,
    errorMessage: String?,
    onLogin: (serverUrl: String, username: String, password: String) -> Unit,
    onRegister: (serverUrl: String, username: String, password: String, nickname: String) -> Unit,
    onBack: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    var isRegisterMode by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var serverUrl by remember { mutableStateOf(initialServerUrl) }
    var showServerSetting by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val activeError = localError ?: errorMessage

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
            Text(
                text = "阶拍云账号",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                color = colors.inkBlack,
            )
            Spacer(modifier = Modifier.size(44.dp))
        }

        // 长春花蓝云同步说明主卡
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = StepBeatRadii.HeroCard,
            color = colors.periwinkle,
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = StepBeatPalette.PureWhite,
                    modifier = Modifier.size(50.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.CloudSync,
                            contentDescription = null,
                            tint = colors.inkBlack,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = if (isRegisterMode) "创建专属云端档案" else "欢迎回到阶拍",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkBlack,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "运动记录、地标进度与自定义课程自动加密同步至您的云服务器",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkBlack.copy(alpha = 0.78f),
                    )
                }
            }
        }

        // 登录 / 注册 双胶囊切换
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = StepBeatRadii.Pill,
            color = colors.subtleChipBg,
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                listOf(false to "登录", true to "注册新账号").forEach { (regFlag, label) ->
                    val selected = isRegisterMode == regFlag
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = if (selected) colors.inkBlack else colors.subtleChipBg,
                        modifier = Modifier
                            .weight(1f)
                            .clip(StepBeatRadii.Pill)
                            .clickable {
                                isRegisterMode = regFlag
                                localError = null
                            },
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) StepBeatPalette.PureWhite else colors.inkBlack,
                            )
                        }
                    }
                }
            }
        }

        // 表单卡片
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = StepBeatRadii.StandardCard,
            color = StepBeatPalette.CardSurface,
            border = BorderStroke(1.dp, colors.cardBorder),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        localError = null
                    },
                    label = { Text("账号（用户名或手机号）") },
                    singleLine = true,
                    shape = StepBeatRadii.MetricCard,
                    colors = authFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isRegisterMode) {
                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        label = { Text("昵称（首页展示，选填）") },
                        singleLine = true,
                        shape = StepBeatRadii.MetricCard,
                        colors = authFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        localError = null
                    },
                    label = { Text(if (isRegisterMode) "密码（至少 6 位）" else "密码") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "切换密码可见",
                                tint = colors.textSecondary,
                            )
                        }
                    },
                    shape = StepBeatRadii.MetricCard,
                    colors = authFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = if (showServerSetting) "收起服务器配置 ▲" else "云端服务器地址：${serverUrl.removePrefix("http://")} ▾",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textMuted,
                    modifier = Modifier
                        .clickable { showServerSetting = !showServerSetting }
                        .padding(top = 2.dp),
                )

                if (showServerSetting) {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text("API 服务器地址") },
                        singleLine = true,
                        shape = StepBeatRadii.MetricCard,
                        colors = authFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (!activeError.isNullOrBlank()) {
                    Surface(
                        shape = StepBeatRadii.MetricCard,
                        color = colors.pastelApricot,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = activeError,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkBlack,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        // 纯黑通栏提交按钮
        Surface(
            shape = StepBeatRadii.Pill,
            color = if (isLoading) colors.inkBlack.copy(alpha = 0.65f) else colors.inkBlack,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(StepBeatRadii.Pill)
                .clickable(enabled = !isLoading) {
                    val cleanUser = username.trim()
                    if (cleanUser.length < 3) {
                        localError = "账号至少需要 3 个字符"
                        return@clickable
                    }
                    if (password.length < 6) {
                        localError = "密码至少需要 6 位"
                        return@clickable
                    }
                    if (isRegisterMode) {
                        onRegister(serverUrl.trim().trimEnd('/'), cleanUser, password, nickname.trim())
                    } else {
                        onLogin(serverUrl.trim().trimEnd('/'), cleanUser, password)
                    }
                },
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = StepBeatPalette.PureWhite,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Text(
                        text = if (isRegisterMode) "注册并开启云同步" else "登录并同步数据",
                        style = MaterialTheme.typography.titleMedium,
                        color = StepBeatPalette.PureWhite,
                    )
                }
            }
        }
    }
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = StepBeatPalette.CanvasBackground,
    unfocusedContainerColor = StepBeatPalette.CanvasBackground,
    focusedBorderColor = StepBeatPalette.InkBlack,
    unfocusedBorderColor = StepBeatPalette.CardStroke,
)
