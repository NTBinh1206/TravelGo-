package com.travelgo.app.ui.profile

import android.widget.Toast
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelgo.app.components.softShadow
import com.travelgo.app.ui.theme.Blue
import com.travelgo.app.ui.theme.BlueLight
import com.travelgo.app.ui.theme.Border
import com.travelgo.app.ui.theme.Danger
import com.travelgo.app.ui.theme.DangerLight
import com.travelgo.app.ui.theme.Muted
import com.travelgo.app.ui.theme.Navy

/** 05 · Cá nhân (Người 1). Thông tin lấy từ tài khoản Firebase đang đăng nhập. */
@Composable
fun ProfileScreen(
    onLogout: () -> Unit,
    onOpenFavorites: () -> Unit,
    viewModel: ProfileViewModel = viewModel { ProfileViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val user = state.user
    val context = LocalContext.current
    var showLanguage by remember { mutableStateOf(false) }
    var showPolicy by remember { mutableStateOf(false) }
    var confirmGuestSignOut by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val favoriteCount by viewModel.favoriteCount.collectAsStateWithLifecycle()
    LaunchedEffect(state.signedOut) {
        if (state.signedOut) onLogout()
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.messageShown()
        }
    }
    val name = user?.name ?: "Khách"
    val email = user?.email.orEmpty()
    val initials = name.split(" ").filter { it.isNotBlank() }.takeLast(2).joinToString("") { it.take(1) }.uppercase()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        Text("Cá nhân", color = Navy, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(22.dp))

        val cardShape = RoundedCornerShape(24.dp)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .softShadow(cardShape)
                .background(Color.White, cardShape)
                .padding(vertical = 28.dp, horizontal = 16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(72.dp).clip(CircleShape).background(BlueLight),
            ) {
                if (user?.photoUrl != null) {
                    AsyncImage(
                        model = user.photoUrl,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(72.dp),
                    )
                } else {
                    Text(initials, color = Blue, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(name, color = Navy, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            if (email.isNotEmpty()) Text(email, color = Muted, fontSize = 14.sp)
            if (user != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Đăng nhập bằng ${user.provider}",
                    color = Blue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.background(BlueLight, CircleShape).padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Text("TÀI KHOẢN & TÙY CHỌN", color = Muted, fontSize = 13.sp, letterSpacing = 0.3.sp)
        Spacer(Modifier.height(12.dp))

        val groupShape = RoundedCornerShape(20.dp)
        Column(Modifier.fillMaxWidth().softShadow(groupShape).background(Color.White, groupShape).clip(groupShape)) {
            SettingRow(
                Icons.Outlined.FavoriteBorder,
                "Địa điểm yêu thích",
                trailingText = if (favoriteCount > 0) "$favoriteCount" else null,
                onClick = onOpenFavorites,
            )
            HorizontalDivider(color = Border, modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(Icons.Outlined.Translate, "Ngôn ngữ", trailingText = "Tiếng Việt", onClick = { showLanguage = true })
            HorizontalDivider(color = Border, modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(Icons.Outlined.VerifiedUser, "Chính sách", onClick = { showPolicy = true })
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().softShadow(groupShape).background(Color.White, groupShape).clip(groupShape)) {
            SettingRow(
                Icons.AutoMirrored.Outlined.Logout,
                "Đăng xuất",
                danger = true,
                enabled = !state.busy,
                onClick = { if (viewModel.isGuest) confirmGuestSignOut = true else viewModel.signOut(context) },
            )
            if (user != null) {
                HorizontalDivider(color = Border, modifier = Modifier.padding(horizontal = 16.dp))
                SettingRow(
                    Icons.Outlined.DeleteForever,
                    "Xoá tài khoản",
                    danger = true,
                    enabled = !state.busy,
                    onClick = { confirmDelete = true },
                )
            }
        }
        if (state.busy) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 14.dp).align(Alignment.CenterHorizontally),
            ) {
                CircularProgressIndicator(color = Blue, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Đang xử lý…", color = Muted, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showLanguage) LanguageDialog(onDismiss = { showLanguage = false })
    if (showPolicy) PolicyDialog(onDismiss = { showPolicy = false })
    if (confirmGuestSignOut) {
        ConfirmDialog(
            title = "Đăng xuất khỏi chế độ Khách?",
            text = "Tài khoản Khách không đăng nhập lại được. Đăng xuất sẽ xoá tài khoản này" +
                (if (favoriteCount > 0) " và $favoriteCount địa điểm yêu thích" else "") +
                ". Muốn giữ lại, hãy đăng nhập bằng Google.",
            confirmText = "Đăng xuất",
            onConfirm = {
                confirmGuestSignOut = false
                viewModel.signOut(context)
            },
            onDismiss = { confirmGuestSignOut = false },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Xoá tài khoản?",
            text = "Tài khoản và danh sách địa điểm yêu thích sẽ bị xoá vĩnh viễn, không khôi phục được. " +
                "Các lần báo quán đã gửi vẫn giữ để đếm đúng, chỉ còn mã ẩn danh, không còn gắn với tên hay email của bạn.",
            confirmText = "Xoá vĩnh viễn",
            onConfirm = {
                confirmDelete = false
                viewModel.deleteAccount(context)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** Hộp thoại hỏi lại trước thao tác không hoàn tác được; nút xác nhận màu đỏ. */
@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(title, color = Navy, fontWeight = FontWeight.Bold) },
        text = { Text(text, color = Muted, fontSize = 15.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmText, color = Danger, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ", color = Blue) } },
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    trailingText: String? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).background(if (danger) DangerLight else BlueLight, RoundedCornerShape(12.dp)),
        ) {
            Icon(icon, contentDescription = null, tint = if (danger) Danger else Blue, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(
            label,
            color = if (danger) Danger else Navy,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (trailingText != null) {
            Text(trailingText, color = Muted, fontSize = 14.sp)
            Spacer(Modifier.width(8.dp))
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = Muted)
    }
}
