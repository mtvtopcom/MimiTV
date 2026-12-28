package com.mimitv.ui.settings

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.*
import com.mimitv.ui.common.rememberReplayInteractionSource
import com.mimitv.ui.common.requestFocusWhenAttached
import com.mimitv.ui.theme.*

/** SharedPreferences 存储键 */
private const val PREFS_NAME = "mimitv_settings"
private const val KEY_PASSWORD_ENABLED = "password_enabled"
private const val KEY_PASSWORD = "password"

/** 软件密码固定位数（纯数字） */
private const val PASSWORD_LENGTH = 6

/**
 * 密码输入框允许输入的最大位数
 * 新密码固定为 [PASSWORD_LENGTH] 位；校验已保存的密码时兼容此前版本保存的 4-8 位密码，
 * 避免旧密码无法输入而被锁在应用外
 * @param savedPassword 已保存的密码，设置新密码时无需传入
 * @return 允许输入的最大位数
 */
private fun passwordInputLimit(savedPassword: String = ""): Int =
    maxOf(PASSWORD_LENGTH, savedPassword.length)

/**
 * 设置页面
 * 目前包含：软件密码保护功能
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    var passwordEnabled by remember { mutableStateOf(prefs.getBoolean(KEY_PASSWORD_ENABLED, false)) }
    var currentPassword by remember { mutableStateOf(prefs.getString(KEY_PASSWORD, "") ?: "") }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var dialogMode by remember { mutableStateOf(PasswordDialogMode.SET) }

    val toggleFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { toggleFocusRequester.requestFocusWhenAttached() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 24.dp)
        ) {
            // 标题栏
            Text(
                text = "⚙ 设置",
                color = AccentPink,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            // 密码保护开关
            Surface(
                onClick = {
                    if (passwordEnabled) {
                        // 关闭密码：清除密码并禁用
                        prefs.edit()
                            .putBoolean(KEY_PASSWORD_ENABLED, false)
                            .putString(KEY_PASSWORD, "")
                            .apply()
                        passwordEnabled = false
                        currentPassword = ""
                    } else {
                        // 开启密码：弹出设置密码对话框
                        dialogMode = PasswordDialogMode.SET
                        showPasswordDialog = true
                    }
                },
                interactionSource = rememberReplayInteractionSource(),
                shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = CardBackground,
                    focusedContainerColor = DarkSurfaceVariant
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
                modifier = Modifier
                    .focusRequester(toggleFocusRequester)
                    .fillMaxWidth()
                    .height(72.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "软件密码",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (passwordEnabled) "已开启，每次进入需输入密码" else "未开启",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                    Text(
                        text = if (passwordEnabled) "● 已开启" else "○ 未开启",
                        color = if (passwordEnabled) AccentPink else TextSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 修改密码（仅在已开启时显示）
            if (passwordEnabled) {
                Surface(
                    onClick = {
                        dialogMode = PasswordDialogMode.CHANGE
                        showPasswordDialog = true
                    },
                    interactionSource = rememberReplayInteractionSource(),
                    shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = CardBackground,
                        focusedContainerColor = DarkSurfaceVariant
                    ),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "修改密码",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // 密码设置/修改对话框
        if (showPasswordDialog) {
            PasswordSetupDialog(
                mode = dialogMode,
                currentPassword = currentPassword,
                onConfirm = { newPassword ->
                    prefs.edit()
                        .putBoolean(KEY_PASSWORD_ENABLED, true)
                        .putString(KEY_PASSWORD, newPassword)
                        .apply()
                    passwordEnabled = true
                    currentPassword = newPassword
                    showPasswordDialog = false
                },
                onDismiss = { showPasswordDialog = false }
            )
        }
    }
}

/** 密码对话框模式 */
enum class PasswordDialogMode { SET, CHANGE }

/**
 * 密码设置/修改对话框
 * 使用数字键盘输入 6 位数字密码，适配 TV 遥控器
 * 按返回键只关闭本对话框，不退出设置页
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PasswordSetupDialog(
    mode: PasswordDialogMode,
    currentPassword: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    // 对话框显示期间拦截返回键，仅关闭对话框（后注册的 BackHandler 优先于导航的返回处理）
    BackHandler(onBack = onDismiss)

    /** 对话框阶段：修改密码需先验证旧密码 */
    var step by remember {
        mutableStateOf(if (mode == PasswordDialogMode.CHANGE) DialogStep.VERIFY_OLD else DialogStep.INPUT_NEW)
    }
    var inputPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    val firstKeyFocusRequester = remember { FocusRequester() }

    /** 当前阶段允许输入的最大位数：验证旧密码时兼容旧版本保存的密码长度 */
    val inputLimit = if (step == DialogStep.VERIFY_OLD) passwordInputLimit(currentPassword) else PASSWORD_LENGTH

    LaunchedEffect(step) { firstKeyFocusRequester.requestFocusWhenAttached() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.8f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(400.dp)
                .background(DarkSurface, RoundedCornerShape(16.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 标题
            Text(
                text = when (step) {
                    DialogStep.VERIFY_OLD -> "验证当前密码"
                    DialogStep.INPUT_NEW -> if (mode == PasswordDialogMode.SET) "设置密码" else "输入新密码"
                    DialogStep.CONFIRM_NEW -> "确认密码"
                },
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 密码显示（圆点）
            val displayPassword = when (step) {
                DialogStep.VERIFY_OLD, DialogStep.INPUT_NEW -> inputPassword
                DialogStep.CONFIRM_NEW -> confirmPassword
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                repeat(inputLimit) { i ->
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(
                                if (i < displayPassword.length) AccentPink else DarkSurfaceVariant,
                                RoundedCornerShape(12.dp)
                            )
                    )
                }
            }

            // 错误提示
            if (errorMessage.isNotEmpty()) {
                Text(
                    text = errorMessage,
                    color = Color.Red,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            Text(
                text = "请输入 $PASSWORD_LENGTH 位数字",
                color = TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // 数字键盘（适配 TV 遥控器 D-pad 导航）
            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("删除", "0", "确定")
            )

            keys.forEachIndexed { rowIdx, row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    row.forEachIndexed { colIdx, key ->
                        val isConfirm = key == "确定"
                        val isDelete = key == "删除"
                        Surface(
                            onClick = {
                                errorMessage = ""
                                when {
                                    isDelete -> {
                                        when (step) {
                                            DialogStep.VERIFY_OLD, DialogStep.INPUT_NEW -> {
                                                if (inputPassword.isNotEmpty()) {
                                                    inputPassword = inputPassword.dropLast(1)
                                                }
                                            }
                                            DialogStep.CONFIRM_NEW -> {
                                                if (confirmPassword.isNotEmpty()) {
                                                    confirmPassword = confirmPassword.dropLast(1)
                                                }
                                            }
                                        }
                                    }
                                    isConfirm -> {
                                        when (step) {
                                            DialogStep.VERIFY_OLD -> {
                                                if (inputPassword == currentPassword) {
                                                    inputPassword = ""
                                                    step = DialogStep.INPUT_NEW
                                                } else {
                                                    errorMessage = "密码错误"
                                                    inputPassword = ""
                                                }
                                            }
                                            DialogStep.INPUT_NEW -> {
                                                if (inputPassword.length == PASSWORD_LENGTH) {
                                                    step = DialogStep.CONFIRM_NEW
                                                } else {
                                                    errorMessage = "请输入 $PASSWORD_LENGTH 位数字"
                                                }
                                            }
                                            DialogStep.CONFIRM_NEW -> {
                                                if (confirmPassword == inputPassword) {
                                                    onConfirm(confirmPassword)
                                                } else {
                                                    errorMessage = "两次密码不一致"
                                                    confirmPassword = ""
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        when (step) {
                                            DialogStep.VERIFY_OLD, DialogStep.INPUT_NEW -> {
                                                if (inputPassword.length < inputLimit) {
                                                    inputPassword += key
                                                }
                                            }
                                            DialogStep.CONFIRM_NEW -> {
                                                if (confirmPassword.length < inputLimit) {
                                                    confirmPassword += key
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            interactionSource = rememberReplayInteractionSource(),
                            shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(8.dp)),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = when {
                                    isConfirm -> AccentPink
                                    isDelete -> DarkSurfaceVariant
                                    else -> CardBackground
                                },
                                focusedContainerColor = when {
                                    isConfirm -> AccentPinkDark
                                    else -> AccentPink.copy(alpha = 0.3f)
                                }
                            ),
                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .then(
                                    if (rowIdx == 0 && colIdx == 0) {
                                        Modifier.focusRequester(firstKeyFocusRequester)
                                    } else Modifier
                                )
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = key,
                                    color = Color.White,
                                    fontSize = if (isDelete || isConfirm) 14.sp else 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 取消按钮
            Surface(
                onClick = onDismiss,
                interactionSource = rememberReplayInteractionSource(),
                shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(8.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = DarkSurfaceVariant,
                    focusedContainerColor = DarkSurfaceVariant
                ),
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("取消", color = TextSecondary, fontSize = 16.sp)
                }
            }
        }
    }
}

/** 密码对话框步骤 */
private enum class DialogStep { VERIFY_OLD, INPUT_NEW, CONFIRM_NEW }

/**
 * 密码验证屏幕（App 启动时显示）
 * 通过后回调 onUnlocked
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PasswordLockScreen(
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val savedPassword = remember { prefs.getString(KEY_PASSWORD, "") ?: "" }
    val inputLimit = passwordInputLimit(savedPassword)

    var inputPassword by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    val firstKeyFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { firstKeyFocusRequester.requestFocusWhenAttached() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(400.dp)
                .background(DarkSurface, RoundedCornerShape(16.dp))
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "MimiTV",
                color = AccentPink,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "请输入密码",
                color = TextPrimary,
                fontSize = 18.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 密码圆点
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                repeat(inputLimit) { i ->
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(
                                if (i < inputPassword.length) AccentPink else DarkSurfaceVariant,
                                RoundedCornerShape(12.dp)
                            )
                    )
                }
            }

            if (errorMessage.isNotEmpty()) {
                Text(
                    text = errorMessage,
                    color = Color.Red,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 数字键盘
            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("删除", "0", "确定")
            )

            keys.forEachIndexed { rowIdx, row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    row.forEachIndexed { colIdx, key ->
                        val isConfirm = key == "确定"
                        val isDelete = key == "删除"
                        Surface(
                            onClick = {
                                errorMessage = ""
                                when {
                                    isDelete -> {
                                        if (inputPassword.isNotEmpty()) {
                                            inputPassword = inputPassword.dropLast(1)
                                        }
                                    }
                                    isConfirm -> {
                                        if (inputPassword == savedPassword) {
                                            onUnlocked()
                                        } else {
                                            errorMessage = "密码错误，请重试"
                                            inputPassword = ""
                                        }
                                    }
                                    else -> {
                                        if (inputPassword.length < inputLimit) {
                                            inputPassword += key
                                        }
                                    }
                                }
                            },
                            interactionSource = rememberReplayInteractionSource(),
                            shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(8.dp)),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = when {
                                    isConfirm -> AccentPink
                                    isDelete -> DarkSurfaceVariant
                                    else -> CardBackground
                                },
                                focusedContainerColor = when {
                                    isConfirm -> AccentPinkDark
                                    else -> AccentPink.copy(alpha = 0.3f)
                                }
                            ),
                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .then(
                                    if (rowIdx == 0 && colIdx == 0) {
                                        Modifier.focusRequester(firstKeyFocusRequester)
                                    } else Modifier
                                )
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = key,
                                    color = Color.White,
                                    fontSize = if (isDelete || isConfirm) 14.sp else 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 检查是否需要密码验证
 */
fun isPasswordEnabled(context: Context): Boolean {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getBoolean(KEY_PASSWORD_ENABLED, false) &&
            !prefs.getString(KEY_PASSWORD, "").isNullOrEmpty()
}
