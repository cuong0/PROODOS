package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

const val PRIVACY_POLICY_URL = "https://sites.google.com/view/proodos-chnhschbomt/trang-ch%E1%BB%A7"

fun getPrivacyPolicyUrl(context: Context): String {
    return try {
        context.getString(R.string.privacy_policy_url).takeIf { it.isNotBlank() } ?: PRIVACY_POLICY_URL
    } catch (_: Exception) {
        PRIVACY_POLICY_URL
    }
}

fun openPrivacyPolicy(context: Context, urlOverride: String? = null) {
    try {
        val targetUrl = urlOverride?.takeIf { it.isNotBlank() } ?: getPrivacyPolicyUrl(context)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(
            context,
            "Không thể mở trình duyệt để xem chính sách quyền riêng tư".t(),
            Toast.LENGTH_SHORT
        ).show()
    }
}

data class CroppedAvatarResult(
    val bitmap: Bitmap,
    val localUri: String,
    val base64DataUri: String
)

/**
 * Hiển thị ảnh đại diện hỗ trợ mọi nguồn dữ liệu: Bitmap, chuỗi Data URI Base64, file://, content://, hoặc web URL
 */
@Composable
fun UserAvatarView(
    avatarUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    avatarBitmap: Bitmap? = null
) {
    if (avatarBitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = avatarBitmap.asImageBitmap(),
            contentDescription = "Avatar",
            modifier = modifier
                .size(size)
                .clip(CircleShape),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High
        )
        return
    }

    if (avatarUrl.isNullOrBlank()) {
        Surface(
            modifier = modifier
                .size(size)
                .clip(CircleShape),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = "Avatar",
                    modifier = Modifier.size(size * 0.78f),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        return
    }

    val decodedLocalOrBase64Bitmap = remember(avatarUrl) {
        try {
            when {
                avatarUrl.startsWith("data:image/") || avatarUrl.startsWith("data:application/") -> {
                    val base64Part = avatarUrl.substringAfter("base64,")
                    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                    val opts = BitmapFactory.Options().apply {
                        inScaled = false
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                }
                avatarUrl.startsWith("file://") -> {
                    val path = Uri.parse(avatarUrl).path ?: avatarUrl.removePrefix("file://")
                    val file = File(path)
                    if (file.exists()) {
                        val opts = BitmapFactory.Options().apply {
                            inScaled = false
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        }
                        BitmapFactory.decodeFile(file.absolutePath, opts)
                    } else null
                }
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    if (decodedLocalOrBase64Bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = decodedLocalOrBase64Bitmap.asImageBitmap(),
            contentDescription = "Avatar",
            modifier = modifier
                .size(size)
                .clip(CircleShape),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High
        )
    } else if (avatarUrl.startsWith("data:image/") || avatarUrl.startsWith("data:application/")) {
        Surface(
            modifier = modifier
                .size(size)
                .clip(CircleShape),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = "Avatar",
                    modifier = Modifier.size(size * 0.78f),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    } else {
        AsyncImage(
            model = avatarUrl,
            contentDescription = "Avatar",
            modifier = modifier
                .size(size)
                .clip(CircleShape),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High
        )
    }
}

/**
 * Hiển thị ảnh mã QR nhận tiền tỉ lệ 1:1 với độ phân giải gốc siêu sắc nét (FilterQuality.High, không nén)
 */
@Composable
fun UserQrCodeView(
    qrCodeUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 108.dp,
    qrBitmap: Bitmap? = null
) {
    val shape = RoundedCornerShape(12.dp)
    if (qrBitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = qrBitmap.asImageBitmap(),
            contentDescription = "Mã QR nhận tiền".t(),
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color.White),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High
        )
        return
    }

    if (qrCodeUrl.isNullOrBlank()) {
        Surface(
            modifier = modifier
                .size(size)
                .clip(shape),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = "Mã QR nhận tiền".t(),
                    modifier = Modifier.size(size * 0.42f),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Chưa có mã QR".t(),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val decodedBitmap = remember(qrCodeUrl) {
        try {
            when {
                qrCodeUrl.startsWith("data:image/") || qrCodeUrl.startsWith("data:application/") -> {
                    val base64Part = qrCodeUrl.substringAfter("base64,")
                    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                    val opts = BitmapFactory.Options().apply {
                        inScaled = false
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                }
                qrCodeUrl.startsWith("file://") -> {
                    val path = Uri.parse(qrCodeUrl).path ?: qrCodeUrl.removePrefix("file://")
                    val file = File(path)
                    if (file.exists()) {
                        val opts = BitmapFactory.Options().apply {
                            inScaled = false
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        }
                        BitmapFactory.decodeFile(file.absolutePath, opts)
                    } else null
                }
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    if (decodedBitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = decodedBitmap.asImageBitmap(),
            contentDescription = "Mã QR nhận tiền".t(),
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color.White),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High
        )
    } else if (qrCodeUrl.startsWith("data:image/") || qrCodeUrl.startsWith("data:application/")) {
        Surface(
            modifier = modifier
                .size(size)
                .clip(shape),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = "Mã QR nhận tiền".t(),
                    modifier = Modifier.size(size * 0.5f),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    } else {
        AsyncImage(
            model = qrCodeUrl,
            contentDescription = "Mã QR nhận tiền".t(),
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color.White),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High
        )
    }
}

/**
 * Hiển thị hình mã QR của tài khoản tại chi tiết đơn hàng khách hàng (kích thước bằng 2 dòng chữ Đơn# và Khách hàng:)
 */
@Composable
fun CustomerOrderQrBadge(
    qrCodeUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    val shape = RoundedCornerShape(5.dp)
    if (qrCodeUrl.isNullOrBlank()) {
        Surface(
            modifier = modifier
                .size(size)
                .clip(shape)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), shape),
            color = Color.White
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = "mã QR chuyển tiền".t(),
                    modifier = Modifier.size(size * 0.78f),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        return
    }

    val decodedBitmap = remember(qrCodeUrl) {
        try {
            when {
                qrCodeUrl.startsWith("data:image/") || qrCodeUrl.startsWith("data:application/") -> {
                    val base64Part = qrCodeUrl.substringAfter("base64,")
                    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                    val opts = BitmapFactory.Options().apply {
                        inScaled = false
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                }
                qrCodeUrl.startsWith("file://") -> {
                    val path = Uri.parse(qrCodeUrl).path ?: qrCodeUrl.removePrefix("file://")
                    val file = File(path)
                    if (file.exists()) {
                        val opts = BitmapFactory.Options().apply {
                            inScaled = false
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        }
                        BitmapFactory.decodeFile(file.absolutePath, opts)
                    } else null
                }
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    if (decodedBitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = decodedBitmap.asImageBitmap(),
            contentDescription = "mã QR chuyển tiền".t(),
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), shape),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High
        )
    } else if (qrCodeUrl.startsWith("data:image/") || qrCodeUrl.startsWith("data:application/")) {
        Surface(
            modifier = modifier
                .size(size)
                .clip(shape)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), shape),
            color = Color.White
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = "mã QR chuyển tiền".t(),
                    modifier = Modifier.size(size * 0.78f),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    } else {
        AsyncImage(
            model = qrCodeUrl,
            contentDescription = "mã QR chuyển tiền".t(),
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), shape),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSettingsScreen(
    viewModel: MainViewModel,
    account: RegisteredAccount,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Form states
    var storeNameInput by remember(account) { mutableStateOf(account.storeName) }
    var pendingAvatarBase64 by remember { mutableStateOf<String?>(null) }
    var pendingAvatarBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingQrBase64 by remember { mutableStateOf<String?>(null) }
    var pendingQrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Password change states
    var oldPasswordInput by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var oldPasswordVisible by remember { mutableStateOf(false) }
    var newPasswordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var passwordErrorMessage by remember { mutableStateOf<String?>(null) }

    // Dialog & navigation states
    var showCropDialog by remember { mutableStateOf(false) }
    var pickedImageUri by remember { mutableStateOf<Uri?>(null) }
    var showQrCropDialog by remember { mutableStateOf(false) }
    var pickedQrImageUri by remember { mutableStateOf<Uri?>(null) }
    var showDeleteQrConfirmDialog by remember { mutableStateOf(false) }
    var showForgotPasswordFlow by remember { mutableStateOf(false) }
    var showDeleteVerifyDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var deleteVerifyPasswordInput by remember { mutableStateOf("") }
    var deleteVerifyPasswordVisible by remember { mutableStateOf(false) }
    var deleteVerifyErrorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    // Photo picker launcher for Avatar (standard zero-permission Android Photo Picker)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedImageUri = uri
            showCropDialog = true
        }
    }

    // Photo picker launcher for Payment QR Code
    val qrPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedQrImageUri = uri
            showQrCropDialog = true
        }
    }

    BackHandler {
        if (showForgotPasswordFlow) {
            showForgotPasswordFlow = false
        } else {
            onClose()
        }
    }

    if (showForgotPasswordFlow) {
        ForgotPasswordFlow(
            viewModel = viewModel,
            onBack = { showForgotPasswordFlow = false },
            onRecoverySuccess = { updatedAcc ->
                showForgotPasswordFlow = false
                Toast.makeText(context, "Đặt lại mật khẩu thành công!".t(), Toast.LENGTH_SHORT).show()
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Cài đặt tài khoản".t(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại".t()
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                val hasAvatarChange = pendingAvatarBase64 != null
                val hasQrChange = pendingQrBase64 != null
                val hasNameChange = storeNameInput.trim() != account.storeName.trim()
                val hasPasswordChange = newPasswordInput.isNotBlank() || oldPasswordInput.isNotBlank()
                val hasAnyChange = hasAvatarChange || hasQrChange || hasNameChange || hasPasswordChange

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = {
                            // Validate password change if entered
                            if (hasPasswordChange) {
                                if (oldPasswordInput.isBlank()) {
                                    passwordErrorMessage = "Vui lòng nhập mật khẩu cũ".t()
                                    return@Button
                                }
                                val oldHash = AccountAuthManager.hashPassword(oldPasswordInput, account.salt)
                                if (oldHash != account.passwordHash) {
                                    passwordErrorMessage = "Mật khẩu cũ không chính xác".t()
                                    return@Button
                                }
                                val validResult = AccountAuthManager.validatePassword(newPasswordInput)
                                if (!validResult.isValid) {
                                    passwordErrorMessage = "Mật khẩu mới cần tối thiểu 8 ký tự, gồm ít nhất 1 chữ in hoa và 1 số".t()
                                    return@Button
                                }
                                if (newPasswordInput != confirmPasswordInput) {
                                    passwordErrorMessage = "Mật khẩu mới không trùng khớp".t()
                                    return@Button
                                }
                                passwordErrorMessage = null
                            }

                            isSaving = true
                            viewModel.updateCurrentAccountProfile(
                                context = context,
                                newStoreName = if (hasNameChange) storeNameInput.trim() else null,
                                newAvatarUrl = pendingAvatarBase64,
                                newQrCodeUrl = pendingQrBase64,
                                newPassword = if (hasPasswordChange) newPasswordInput else null
                            ) { success, err ->
                                isSaving = false
                                if (success) {
                                    Toast.makeText(
                                        context,
                                        "Đã lưu và đồng bộ thay đổi thành công lên đám mây!".t(),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    // Reset password fields
                                    oldPasswordInput = ""
                                    newPasswordInput = ""
                                    confirmPasswordInput = ""
                                    pendingAvatarBase64 = null
                                    pendingAvatarBitmap = null
                                    pendingQrBase64 = null
                                    pendingQrBitmap = null
                                    onClose()
                                } else {
                                    Toast.makeText(
                                        context,
                                        err?.t() ?: "Không thể lưu thay đổi".t(),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        enabled = hasAnyChange && !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_account_changes_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Đang đồng bộ hóa...".t(), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Lưu thay đổi".t(), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. PHẦN AVATAR
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val activeAvatar = pendingAvatarBase64 ?: account.avatarUrl
                    Box(
                        contentAlignment = Alignment.BottomEnd,
                        modifier = Modifier.size(96.dp)
                    ) {
                        UserAvatarView(
                            avatarUrl = activeAvatar,
                            avatarBitmap = pendingAvatarBitmap,
                            size = 96.dp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        )

                        // Camera change icon badge
                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .shadow(4.dp, CircleShape)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Đổi ảnh đại diện".t(),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TextButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (pendingAvatarBitmap != null) "Chọn lại ảnh khác".t() else "Đổi ảnh đại diện".t(),
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (pendingAvatarBitmap != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Đã chỉnh sửa ảnh (Nhấn 'Lưu thay đổi' để cập nhật)".t(),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // 2. PHẦN TÊN TÀI KHOẢN / CỬA HÀNG
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Thông tin tài khoản".t(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = account.email,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Email tài khoản".t()) },
                        leadingIcon = {
                            Icon(Icons.Default.Email, contentDescription = null)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = storeNameInput,
                        onValueChange = { storeNameInput = it.capitalizeWords() },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        label = { Text("Tên cửa hàng / Tên hiển thị".t()) },
                        placeholder = { Text("Nhập tên hiển thị mới...".t()) },
                        leadingIcon = {
                            Icon(Icons.Default.Storefront, contentDescription = null)
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("store_name_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // 2.5. PHẦN THÊM MÃ QR NHẬN TIỀN (Nằm giữa Thông tin tài khoản và Đổi mật khẩu - thu gọn 40%)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_qr_section")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val activeQrCode = pendingQrBase64 ?: account.qrCodeUrl
                    val hasQrImage = activeQrCode.isNotBlank() || pendingQrBitmap != null

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Thêm mã QR nhận tiền".t(),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (hasQrImage) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFFEE2E2),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        showDeleteQrConfirmDialog = true
                                    }
                                    .testTag("delete_qr_code_button")
                            ) {
                                Text(
                                    text = "Xóa mã".t(),
                                    color = Color(0xFFDC2626),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Box(
                        contentAlignment = Alignment.BottomEnd,
                        modifier = Modifier.size(108.dp)
                    ) {
                        UserQrCodeView(
                            qrCodeUrl = activeQrCode,
                            qrBitmap = pendingQrBitmap,
                            size = 108.dp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                .clickable {
                                    qrPhotoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                        )

                        // Camera change icon badge
                        IconButton(
                            onClick = {
                                qrPhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .offset(x = 4.dp, y = 4.dp)
                                .size(28.dp)
                                .shadow(3.dp, CircleShape)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                .testTag("pick_qr_code_badge_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Thêm mã QR nhận tiền".t(),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    TextButton(
                        onClick = {
                            qrPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("pick_qr_code_text_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = when {
                                pendingQrBitmap != null -> "Chọn lại ảnh khác".t()
                                activeQrCode.isNotBlank() -> "Đổi mã QR nhận tiền".t()
                                else -> "Thêm mã QR nhận tiền".t()
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (pendingQrBitmap != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Đã chỉnh sửa ảnh (Nhấn 'Lưu thay đổi' để cập nhật)".t(),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // 3. PHẦN ĐỔI MẬT KHẨU
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Đổi mật khẩu".t(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Dòng 1: Mật khẩu cũ
                    OutlinedTextField(
                        value = oldPasswordInput,
                        onValueChange = {
                            oldPasswordInput = it
                            passwordErrorMessage = null
                        },
                        label = { Text("Nhập mật khẩu cũ".t()) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { oldPasswordVisible = !oldPasswordVisible }) {
                                Icon(
                                    imageVector = if (oldPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null
                                )
                            }
                        },
                        visualTransformation = if (oldPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("old_password_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Dòng 2: Mật khẩu mới
                    OutlinedTextField(
                        value = newPasswordInput,
                        onValueChange = {
                            newPasswordInput = it
                            passwordErrorMessage = null
                        },
                        label = { Text("Nhập mật khẩu mới".t()) },
                        leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                                Icon(
                                    imageVector = if (newPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null
                                )
                            }
                        },
                        visualTransformation = if (newPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_password_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Yêu cầu mật khẩu
                    val hasMinLength = newPasswordInput.length >= 8
                    val hasUpper = newPasswordInput.any { it.isUpperCase() }
                    val hasDigit = newPasswordInput.any { it.isDigit() }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PasswordRequirementChip(label = "8+ ký tự".t(), satisfied = hasMinLength)
                        PasswordRequirementChip(label = "1 chữ in hoa".t(), satisfied = hasUpper)
                        PasswordRequirementChip(label = "1 chữ số".t(), satisfied = hasDigit)
                    }

                    // Dòng 3: Nhập lại mật khẩu mới
                    OutlinedTextField(
                        value = confirmPasswordInput,
                        onValueChange = {
                            confirmPasswordInput = it
                            passwordErrorMessage = null
                        },
                        label = { Text("Nhập lại mật khẩu mới".t()) },
                        leadingIcon = { Icon(Icons.Default.CheckCircleOutline, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                Icon(
                                    imageVector = if (confirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null
                                )
                            }
                        },
                        visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_new_password_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (passwordErrorMessage != null) {
                        Text(
                            text = passwordErrorMessage ?: "",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Quên mật khẩu nằm ở dưới phần đổi mật khẩu
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showForgotPasswordFlow = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("forgot_password_button")
                        ) {
                            Text(
                                text = "Quên mật khẩu?".t(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 3.5. MỤC CHÍNH SÁCH QUYỀN RIÊNG TƯ
            val privacyPolicyUrl = stringResource(R.string.privacy_policy_url)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { openPrivacyPolicy(context, privacyPolicyUrl) }
                    .testTag("account_privacy_policy_section")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PrivacyTip,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chính sách quyền riêng tư".t(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Xem điều khoản bảo mật & quyền riêng tư trực tuyến".t(),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // 4. MỤC XÓA TÀI KHOẢN (NỀN HỒNG NHẠT, CHỮ ĐỎ)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFFEE2E2) // Nền màu hồng nhạt
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        deleteVerifyPasswordInput = ""
                        deleteVerifyErrorMessage = null
                        showDeleteVerifyDialog = true
                    }
                    .testTag("delete_account_section")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFDC2626).copy(alpha = 0.12f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = null,
                                tint = Color(0xFFDC2626), // Chữ & icon màu đỏ
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Xóa tài khoản".t(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626) // Chữ màu đỏ
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Xóa vĩnh viễn tài khoản và toàn bộ dữ liệu trên đám mây".t(),
                            fontSize = 12.sp,
                            color = Color(0xFFB91C1C) // Chữ màu đỏ trầm dễ đọc
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = Color(0xFFDC2626)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // DIALOG 1A: Cắt & Chỉnh sửa ảnh đại diện (1:1, Khung tròn mờ, Zoom to nhỏ tức thì)
    if (showCropDialog && pickedImageUri != null) {
        AvatarCropDialog(
            imageUri = pickedImageUri!!,
            isQrCode = false,
            onDismiss = {
                showCropDialog = false
                pickedImageUri = null
            },
            onCropConfirmed = { result ->
                pendingAvatarBitmap = result.bitmap
                pendingAvatarBase64 = result.base64DataUri
                showCropDialog = false
                pickedImageUri = null
                Toast.makeText(context, "Đã chọn và cắt ảnh đại diện thành công".t(), Toast.LENGTH_SHORT).show()
            }
        )
    }

    // DIALOG 1B: Cắt & Chỉnh sửa mã QR nhận tiền (Tỉ lệ khung 1:1 siêu sắc nét, giữ nguyên chất lượng gốc)
    if (showQrCropDialog && pickedQrImageUri != null) {
        AvatarCropDialog(
            imageUri = pickedQrImageUri!!,
            isQrCode = true,
            onDismiss = {
                showQrCropDialog = false
                pickedQrImageUri = null
            },
            onCropConfirmed = { result ->
                pendingQrBitmap = result.bitmap
                pendingQrBase64 = result.base64DataUri
                showQrCropDialog = false
                pickedQrImageUri = null
                Toast.makeText(context, "Đã chọn và căn chỉnh mã QR thành công".t(), Toast.LENGTH_SHORT).show()
            }
        )
    }

    // DIALOG 1C: Xác nhận xóa mã QR nhận tiền
    if (showDeleteQrConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteQrConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Xác nhận xóa mã QR".t(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "Bạn có chắc chắn muốn xóa mã QR nhận tiền khỏi tài khoản không?".t(),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteQrConfirmDialog = false
                        pendingQrBitmap = null
                        pendingQrBase64 = null
                        viewModel.updateCurrentAccountProfile(
                            context = context,
                            newQrCodeUrl = ""
                        ) { _, _ ->
                            Toast.makeText(context, "Đã xóa mã QR nhận tiền!".t(), Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("confirm_delete_qr_code_button")
                ) {
                    Text("Xác nhận".t(), fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteQrConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_delete_qr_code_button")
                ) {
                    Text("Hủy".t())
                }
            }
        )
    }

    // DIALOG 2: Bước 1 Xóa tài khoản - Điền mật khẩu đăng nhập đúng mới cho xác nhận
    if (showDeleteVerifyDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) {
                    showDeleteVerifyDialog = false
                    deleteVerifyPasswordInput = ""
                    deleteVerifyErrorMessage = null
                }
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Xác thực xóa tài khoản".t(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Vui lòng nhập mật khẩu đăng nhập của tài khoản để tiếp tục:".t(),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = deleteVerifyPasswordInput,
                        onValueChange = {
                            deleteVerifyPasswordInput = it
                            deleteVerifyErrorMessage = null
                        },
                        label = { Text("Mật khẩu của bạn".t()) },
                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { deleteVerifyPasswordVisible = !deleteVerifyPasswordVisible }) {
                                Icon(
                                    imageVector = if (deleteVerifyPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null
                                )
                            }
                        },
                        visualTransformation = if (deleteVerifyPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_verify_password_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (deleteVerifyErrorMessage != null) {
                        Text(
                            text = deleteVerifyErrorMessage ?: "",
                            color = Color(0xFFDC2626),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val computedHash = AccountAuthManager.hashPassword(deleteVerifyPasswordInput, account.salt)
                        if (computedHash != account.passwordHash) {
                            deleteVerifyErrorMessage = "Mật khẩu không chính xác. Vui lòng thử lại!".t()
                        } else {
                            deleteVerifyErrorMessage = null
                            showDeleteVerifyDialog = false
                            showDeleteConfirmDialog = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("confirm_verify_password_button")
                ) {
                    Text("Xác nhận".t(), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteVerifyDialog = false
                        deleteVerifyPasswordInput = ""
                        deleteVerifyErrorMessage = null
                    }
                ) {
                    Text("Hủy".t())
                }
            }
        )
    }

    // DIALOG 3: Bước 2 Xóa tài khoản - Xác nhận xóa vĩnh viễn trên đám mây
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) showDeleteConfirmDialog = false
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "XÁC NHẬN XÓA TÀI KHOẢN VĨNH VIỄN".t(),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = Color(0xFFDC2626),
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Bạn có chắc chắn muốn xóa tài khoản này không?".t(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Ngay lập tức tài khoản sẽ được xóa khỏi hệ thống trên đám mây và toàn bộ dữ liệu (sản phẩm, hóa đơn, đơn nhập, công nợ, cài đặt) sẽ bị XÓA VĨNH VIỄN trên đám mây và KHÔNG THỂ KHÔI PHỤC LẠI.".t(),
                        fontSize = 13.sp,
                        color = Color(0xFFB91C1C),
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isDeleting = true
                        viewModel.deleteCurrentAccount(context) { success ->
                            isDeleting = false
                            showDeleteConfirmDialog = false
                            if (success) {
                                Toast.makeText(
                                    context,
                                    "Đã xóa vĩnh viễn tài khoản và toàn bộ dữ liệu!".t(),
                                    Toast.LENGTH_LONG
                                ).show()
                                onClose()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Đã xóa tài khoản trên thiết bị, một số dữ liệu đám mây có thể cần mạng để dọn sạch.".t(),
                                    Toast.LENGTH_LONG
                                ).show()
                                onClose()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    enabled = !isDeleting,
                    modifier = Modifier.testTag("final_delete_account_button")
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đang xóa...".t())
                    } else {
                        Text("XÓA VĨNH VIỄN".t(), fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirmDialog = false },
                    enabled = !isDeleting
                ) {
                    Text("Hủy bỏ".t())
                }
            }
        )
    }
}

@Composable
private fun PasswordRequirementChip(label: String, satisfied: Boolean) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (satisfied) Color(0xFF10B981).copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (satisfied) Icons.Default.Check else Icons.Default.FiberManualRecord,
                contentDescription = null,
                tint = if (satisfied) Color(0xFF059669) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (satisfied) FontWeight.SemiBold else FontWeight.Normal,
                color = if (satisfied) Color(0xFF047857) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Dialog chỉnh sửa ảnh với tỉ lệ 1:1, khung tròn mờ (scrim overlay) và bộ điều khiển zoom to nhỏ trực tiếp
 */
@Composable
fun AvatarCropDialog(
    imageUri: Uri,
    isQrCode: Boolean = false,
    onDismiss: () -> Unit,
    onCropConfirmed: (CroppedAvatarResult) -> Unit
) {
    val context = LocalContext.current
    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1.0f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var rotationDegrees by remember { mutableFloatStateOf(0f) }
    var viewportPx by remember { mutableFloatStateOf(0f) }
    var isLoadingImage by remember { mutableStateOf(true) }

    val minZoom = if (isQrCode) 0.5f else 1.0f
    val maxZoom = if (isQrCode) 5.0f else 4.0f

    LaunchedEffect(imageUri) {
        isLoadingImage = true
        withContext(Dispatchers.IO) {
            try {
                // Đọc kích thước trước, giữ nguyên tối đa độ phân giải gốc (lên tới 6144px) để ảnh siêu rõ nét
                val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(imageUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOptions)
                }

                val maxDimension = 6144
                var sampleSize = 1
                while (boundsOptions.outWidth / sampleSize > maxDimension || boundsOptions.outHeight / sampleSize > maxDimension) {
                    sampleSize *= 2
                }

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inScaled = false
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }

                val raw = context.contentResolver.openInputStream(imageUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                }

                if (raw != null) {
                    // Kiểm tra hướng xoay EXIF của ảnh
                    val orientation = try {
                        context.contentResolver.openFileDescriptor(imageUri, "r")?.use { pfd ->
                            val exif = android.media.ExifInterface(pfd.fileDescriptor)
                            exif.getAttributeInt(
                                android.media.ExifInterface.TAG_ORIENTATION,
                                android.media.ExifInterface.ORIENTATION_NORMAL
                            )
                        } ?: android.media.ExifInterface.ORIENTATION_NORMAL
                    } catch (e: Throwable) {
                        android.media.ExifInterface.ORIENTATION_NORMAL
                    }

                    val matrix = Matrix()
                    when (orientation) {
                        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                    }

                    val corrected = if (orientation == 6 || orientation == 3 || orientation == 8) {
                        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                    } else {
                        raw
                    }
                    sourceBitmap = corrected
                }
            } catch (e: Exception) {
                sourceBitmap = null
            } finally {
                isLoadingImage = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .wrapContentHeight(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isQrCode) "Chỉnh sửa mã QR nhận tiền".t() else "Chỉnh sửa ảnh đại diện".t(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Kéo để di chuyển, dùng thanh trượt để thu phóng hoặc nút xoay ảnh".t(),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                // VIEWPORT TỈ LỆ 1:1
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isQrCode) Color(0xFF141414) else Color(0xFF1E1E1E))
                        .onGloballyPositioned { coords ->
                            viewportPx = coords.size.width.toFloat()
                        }
                        .pointerInput(isQrCode) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(minZoom, maxZoom)
                                offset += pan
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = sourceBitmap
                    if (bmp != null) {
                        // Render ảnh với graphicsLayer & FilterQuality.High để giữ độ sắc nét tối đa khi căn chỉnh
                        androidx.compose.foundation.Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = if (isQrCode) "Chỉnh sửa mã QR nhận tiền".t() else "Chỉnh sửa avatar".t(),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                    rotationZ = rotationDegrees
                                },
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.High
                        )

                        if (isQrCode) {
                            // Khung 1:1 vuông sắc nét cho Mã QR nhận tiền (giữ trọn vẹn 4 góc mã QR)
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val strokePx = 2.dp.toPx()
                                val cornerLen = 26.dp.toPx()
                                val cornerStroke = 3.5.dp.toPx()

                                // Lưới căn chỉnh 3x3 mảnh giúp căn giữa mã QR chuẩn xác
                                val thirdW = w / 3f
                                val thirdH = h / 3f
                                val gridColor = Color.White.copy(alpha = 0.28f)
                                drawLine(gridColor, Offset(thirdW, 0f), Offset(thirdW, h), strokeWidth = 1.dp.toPx())
                                drawLine(gridColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, h), strokeWidth = 1.dp.toPx())
                                drawLine(gridColor, Offset(0f, thirdH), Offset(w, thirdH), strokeWidth = 1.dp.toPx())
                                drawLine(gridColor, Offset(0f, thirdH * 2f), Offset(w, thirdH * 2f), strokeWidth = 1.dp.toPx())

                                // Viền khung 1:1
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.92f),
                                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                                    size = Size(w - strokePx, h - strokePx),
                                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                    style = Stroke(width = strokePx)
                                )

                                // 4 góc định vị khung 1:1
                                val inset = 6.dp.toPx()
                                val accentColor = Color(0xFF38BDF8)
                                // Góc trên-trái
                                drawLine(accentColor, Offset(inset, inset), Offset(inset + cornerLen, inset), cornerStroke)
                                drawLine(accentColor, Offset(inset, inset), Offset(inset, inset + cornerLen), cornerStroke)
                                // Góc trên-phải
                                drawLine(accentColor, Offset(w - inset, inset), Offset(w - inset - cornerLen, inset), cornerStroke)
                                drawLine(accentColor, Offset(w - inset, inset), Offset(w - inset, inset + cornerLen), cornerStroke)
                                // Góc dưới-trái
                                drawLine(accentColor, Offset(inset, h - inset), Offset(inset + cornerLen, h - inset), cornerStroke)
                                drawLine(accentColor, Offset(inset, h - inset), Offset(inset, h - inset - cornerLen), cornerStroke)
                                // Góc dưới-phải
                                drawLine(accentColor, Offset(w - inset, h - inset), Offset(w - inset - cornerLen, h - inset), cornerStroke)
                                drawLine(accentColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - cornerLen), cornerStroke)
                            }
                        } else {
                            // Khung tròn mờ cho ảnh đại diện: che mờ phần ngoài hình tròn (dim mask)
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val radius = (minOf(w, h) / 2f) - 6f
                                val center = Offset(w / 2f, h / 2f)

                                val maskPath = Path().apply {
                                    fillType = PathFillType.EvenOdd
                                    addRect(Rect(0f, 0f, w, h))
                                    addOval(Rect(center = center, radius = radius))
                                }
                                // Lớp phủ mờ 60% ở ngoài hình tròn
                                drawPath(maskPath, color = Color.Black.copy(alpha = 0.60f))

                                // Vòng tròn viền hướng dẫn
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.90f),
                                    radius = radius,
                                    center = center,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                        }
                    } else if (isLoadingImage) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            text = "Không thể tải ảnh. Vui lòng thử lại.".t(),
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // THANH ĐIỀU CHỈNH ZOOM VÀ NÚT XOAY ẢNH TRÊN CÙNG MỘT DÒNG (BÊN TAY PHẢI)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { scale = (scale - 0.25f).coerceAtLeast(minZoom) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomOut,
                            contentDescription = "Thu nhỏ".t(),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Slider(
                        value = scale.coerceIn(minZoom, maxZoom),
                        onValueChange = { newScale -> scale = newScale },
                        valueRange = minZoom..maxZoom,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 2.dp)
                            .testTag("avatar_zoom_slider")
                    )

                    IconButton(
                        onClick = { scale = (scale + 0.25f).coerceAtMost(maxZoom) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "Phóng to".t(),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    VerticalDivider(
                        modifier = Modifier.height(28.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    // Nút xoay ảnh bên tay phải (xoay 90° mỗi lần ấn)
                    FilledTonalIconButton(
                        onClick = {
                            rotationDegrees = (rotationDegrees + 90f) % 360f
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("avatar_rotate_button"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateRight,
                            contentDescription = "Xoay ảnh 90 độ".t(),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${"Thu phóng".t()}: ${(scale * 100).toInt()}%",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        text = "${"Góc xoay".t()}: ${rotationDegrees.toInt()}°",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // NÚT HỦY VÀ XÁC NHẬN
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Hủy".t())
                    }

                    Button(
                        onClick = {
                            val bmp = sourceBitmap ?: return@Button
                            val viewDim = if (viewportPx > 0f) viewportPx else 600f
                            val result = cropBitmapToSquare(
                                context = context,
                                source = bmp,
                                scale = scale,
                                offsetX = offset.x,
                                offsetY = offset.y,
                                rotationDegrees = rotationDegrees,
                                viewSizePx = viewDim,
                                isQrCode = isQrCode
                            )
                            onCropConfirmed(result)
                        },
                        enabled = sourceBitmap != null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_crop_avatar_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Xác nhận".t(), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Cắt bitmap theo thông số biến đổi với chất lượng 100% nguyên bản siêu rõ nét (Lossless PNG / ARGB_8888)
 */
private fun cropBitmapToSquare(
    context: Context,
    source: Bitmap,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    rotationDegrees: Float = 0f,
    viewSizePx: Float,
    isQrCode: Boolean = false
): CroppedAvatarResult {
    // Tính toán độ phân giải gốc của vùng cắt để giữ nguyên 100% chi tiết điểm ảnh (lên tới 2560x2560 cho mã QR)
    val rawVisiblePx = (maxOf(source.width, source.height) / scale.coerceAtLeast(0.5f)).toInt()
    val outputDim = if (isQrCode) {
        rawVisiblePx.coerceIn(1600, 2560)
    } else {
        rawVisiblePx.coerceIn(1024, 2048)
    }

    val output = Bitmap.createBitmap(outputDim, outputDim, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(output)
    if (isQrCode) {
        // Phủ nền trắng chuẩn để các file mã QR PNG trong suốt luôn có độ tương phản cao nhất, không bị đen nền
        canvas.drawColor(android.graphics.Color.WHITE)
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

    val viewDim = if (viewSizePx > 0f) viewSizePx else 600f
    val fitScale = minOf(viewDim / source.width, viewDim / source.height)
    val totalScale = fitScale * scale
    val outRatio = outputDim.toFloat() / viewDim

    val matrix = Matrix()
    matrix.postTranslate(-source.width / 2f, -source.height / 2f)
    matrix.postRotate(rotationDegrees)
    val finalScale = totalScale * outRatio
    matrix.postScale(finalScale, finalScale)
    matrix.postTranslate(outputDim / 2f + offsetX * outRatio, outputDim / 2f + offsetY * outRatio)

    canvas.drawBitmap(source, matrix, paint)

    // 1. Lưu file ảnh cục bộ bằng định dạng PNG Lossless (không nén suy hao, giữ nguyên 100% độ sắc nét)
    val folderName = if (isQrCode) "qrcodes" else "avatars"
    val filePrefix = if (isQrCode) "qr" else "avatar"
    val targetDir = File(context.filesDir, folderName).apply { if (!exists()) mkdirs() }
    val targetFile = File(targetDir, "${filePrefix}_${System.currentTimeMillis()}.png")
    val pngStream = ByteArrayOutputStream()
    output.compress(Bitmap.CompressFormat.PNG, 100, pngStream)
    val pngBytes = pngStream.toByteArray()

    try {
        FileOutputStream(targetFile).use { out ->
            out.write(pngBytes)
            out.flush()
        }
    } catch (_: Exception) {}
    val localUri = Uri.fromFile(targetFile).toString()

    // 2. Tạo chuỗi dữ liệu để lưu trữ & đồng bộ đám mây:
    // Nếu chuỗi PNG Lossless Base64 <= 650,000 ký tự thì lưu trực tiếp PNG Lossless;
    // nếu ảnh chụp có dung lượng lớn hơn, truyền localUri để FirestoreSyncManager tự động chia chunk 100% Lossless PNG!
    val pngBase64 = Base64.encodeToString(pngBytes, Base64.NO_WRAP)
    val cloudOrLocalValue = if (pngBase64.length <= 650_000) {
        "data:image/png;base64,$pngBase64"
    } else {
        localUri
    }

    return CroppedAvatarResult(
        bitmap = output,
        localUri = localUri,
        base64DataUri = cloudOrLocalValue
    )
}
