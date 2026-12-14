package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.room.withTransaction
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

enum class SyncState {
    OFFLINE,    // Chưa đăng nhập (Chế độ lưu cục bộ)
    SYNCING,    // Đang đồng bộ...
    SYNCED      // Đã đồng bộ trực tuyến
}

class FirestoreSyncManager(
    context: Context,
    private val db: AppDatabase
) {
    private val context: Context = context.applicationContext

    companion object {
        @Volatile
        private var INSTANCE: FirestoreSyncManager? = null

        fun getInstance(context: Context, db: AppDatabase): FirestoreSyncManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: FirestoreSyncManager(context.applicationContext, db).also {
                    INSTANCE = it
                }
            }
        }

        fun getInstanceOrNull(): FirestoreSyncManager? = INSTANCE
    }

    private val TAG = "FirestoreSync"
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val syncScope: CoroutineScope get() = scope

    val firestore: FirebaseFirestore = try {
        FirebaseFirestore.getInstance(
            this.context.getString(R.string.firestore_database_id)
        ).apply {
            try {
                firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                }
            } catch (e: Exception) {
                // Ignore if settings already set
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Error initializing custom firestore instance", e)
        throw e
    }

    private val _syncState = MutableStateFlow(SyncState.OFFLINE)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _syncProgressMessage = MutableStateFlow<String?>(null)
    val syncProgressMessage: StateFlow<String?> = _syncProgressMessage.asStateFlow()

    var activeUserId: String? = null
        private set

    fun syncAllDataNow() {
        val uid = activeUserId ?: return
        scope.launch {
            syncAllDataToCloud(uid)
        }
    }

    private val listeners = mutableListOf<ListenerRegistration>()
    private var isApplyingCloudSnapshot = false
    private val activeSyncOperations = java.util.concurrent.atomic.AtomicInteger(0)
    private var syncDebounceJob: kotlinx.coroutines.Job? = null
    private var startSyncJob: kotlinx.coroutines.Job? = null
    @Volatile
    private var isSnapshotPendingWrites = false

    fun activeSyncOperationCount(): Int = activeSyncOperations.get()

    fun hasPendingCloudWrites(): Boolean = isSnapshotPendingWrites

    fun hasActiveSyncWork(): Boolean {
        return activeUserId != null && (
            activeSyncOperations.get() > 0 ||
                isSnapshotPendingWrites ||
                _syncState.value == SyncState.SYNCING
            )
    }

    fun isNetworkAvailable(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val activeNetwork = cm.activeNetwork ?: return false
            val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (e: Exception) {
            // Fallback to true if capability query throws on OEM firmware so sync still attempts flush
            true
        }
    }

    suspend fun awaitPendingCloudWritesIfOnline(timeoutMs: Long = 20_000L) {
        if (activeUserId == null || !isNetworkAvailable()) return
        try {
            withTimeoutOrNull(timeoutMs) {
                firestore.waitForPendingWrites().await()
            }
        } catch (e: Exception) {
            Log.w(TAG, "waitForPendingWrites interrupted or timed out", e)
        }
    }

    fun notifyBackgroundFlushComplete() {
        if (activeUserId != null && activeSyncOperations.get() == 0 && !isSnapshotPendingWrites) {
            _syncState.value = SyncState.SYNCED
            _syncProgressMessage.value = null
        }
    }

    fun launchProtectedOperation(
        statusMessage: String? = null,
        block: suspend CoroutineScope.() -> Unit
    ): Job {
        val trackCloud = activeUserId != null
        if (trackCloud) {
            markSyncOperationStart(statusMessage)
        }
        return scope.launch {
            try {
                block()
            } finally {
                if (trackCloud) {
                    markSyncOperationEnd()
                }
            }
        }
    }

    fun markSyncOperationStart(statusMessage: String? = null) {
        if (activeUserId == null) return
        activeSyncOperations.incrementAndGet()
        syncDebounceJob?.cancel()
        if (!statusMessage.isNullOrBlank()) {
            _syncProgressMessage.value = statusMessage
        }
        _syncState.value = SyncState.SYNCING
        CloudSyncForegroundService.ensureStarted(context)
    }

    fun markSyncOperationEnd() {
        val remaining = activeSyncOperations.decrementAndGet().coerceAtLeast(0)
        if (activeUserId == null) {
            _syncState.value = SyncState.OFFLINE
            _syncProgressMessage.value = null
            CloudSyncForegroundService.requestStop(context)
            return
        }
        if (remaining == 0 && !isSnapshotPendingWrites) {
            // Đợi Firestore ghi xong hoàn toàn lên máy chủ và ổn định trước khi chuyển sang trạng thái Đã đồng bộ
            syncDebounceJob?.cancel()
            syncDebounceJob = scope.launch {
                awaitPendingCloudWritesIfOnline(timeoutMs = 15_000L)
                kotlinx.coroutines.delay(800)
                if (activeUserId != null && activeSyncOperations.get() == 0 && !isSnapshotPendingWrites) {
                    _syncState.value = SyncState.SYNCED
                    _syncProgressMessage.value = null
                }
            }
        }
    }

    val appContext: Context get() = context

    var onSettingsUpdated: ((storeName: String?, isDarkMode: Boolean?, isGridView: Boolean?, currentLanguage: String?, manualCash: Double?, manualAccount: Double?) -> Unit)? = null
    var onAccountAuthUpdated: ((avatarUrl: String?, qrCodeUrl: String?, storeName: String?) -> Unit)? = null
    var onMoneySourcePrefsUpdated: (() -> Unit)? = null

    suspend fun awaitInitialSyncComplete(timeoutMs: Long = 5000L) {
        val job = startSyncJob
        if (job != null && job.isActive) {
            withTimeoutOrNull(timeoutMs) {
                job.join()
            }
        }
    }

    fun pauseListenersForLocalRestore() {
        startSyncJob?.cancel()
        startSyncJob = null
        for (reg in listeners) {
            try {
                reg.remove()
            } catch (e: Exception) {
                Log.w(TAG, "Error removing listener during local restore", e)
            }
        }
        listeners.clear()
    }

    suspend fun replaceCloudWithLocalData(userId: String): Boolean = scope.async {
        if (userId.isBlank()) return@async false
        markSyncOperationStart("Đang đồng bộ dữ liệu khôi phục lên đám mây...")
        try {
            val userDoc = firestore.collection("users").document(userId)

            val localCatIds = db.categoryDao().getAllCategoriesList().map { it.id.toString() }.toSet()
            val localProdIds = db.productDao().getAllProductsList().map { it.id.toString() }.toSet()
            val localInvIds = db.invoiceDao().getAllInvoicesList().map { it.id.toString() }.toSet()
            val localOrderIds = db.importOrderDao().getAllImportOrdersList().map { it.id.toString() }.toSet()

            // Remove stale cloud docs that do not exist in the restored backup
            try {
                userDoc.collection("categories").get().await().documents
                    .filter { it.id !in localCatIds }
                    .forEach { try { it.reference.delete().await() } catch (_: Exception) {} }
            } catch (e: Exception) {
                Log.w(TAG, "Error cleaning stale cloud categories", e)
            }
            try {
                userDoc.collection("products").get().await().documents
                    .filter { it.id !in localProdIds }
                    .forEach { try { it.reference.delete().await() } catch (_: Exception) {} }
            } catch (e: Exception) {
                Log.w(TAG, "Error cleaning stale cloud products", e)
            }
            try {
                userDoc.collection("invoices").get().await().documents
                    .filter { it.id !in localInvIds }
                    .forEach { try { it.reference.delete().await() } catch (_: Exception) {} }
            } catch (e: Exception) {
                Log.w(TAG, "Error cleaning stale cloud invoices", e)
            }
            try {
                userDoc.collection("importOrders").get().await().documents
                    .filter { it.id !in localOrderIds }
                    .forEach { try { it.reference.delete().await() } catch (_: Exception) {} }
            } catch (e: Exception) {
                Log.w(TAG, "Error cleaning stale cloud importOrders", e)
            }

            // Push all restored local data (including exact manualCashAdjustment & manualAccountAdjustment)
            val ok = backupAllDataToCloud(userId)

            // Re-attach realtime listeners if still logged into the same account
            withContext(Dispatchers.Main) {
                if (activeUserId == userId && listeners.isEmpty()) {
                    attachRealtimeListeners(userId)
                }
            }
            ok
        } catch (e: Exception) {
            Log.e(TAG, "Error in replaceCloudWithLocalData", e)
            withContext(Dispatchers.Main) {
                if (activeUserId == userId && listeners.isEmpty()) {
                    attachRealtimeListeners(userId)
                }
            }
            false
        } finally {
            markSyncOperationEnd()
        }
    }.await()

    private fun readRawImageBytes(context: Context, uriString: String?): Pair<ByteArray, String>? {
        if (uriString.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(uriString)
            val stream = when {
                uri.scheme == "file" -> {
                    val path = uri.path ?: uriString.removePrefix("file://")
                    val f = File(path)
                    if (f.exists()) FileInputStream(f) else {
                        val fInFiles = File(context.filesDir, f.name)
                        if (fInFiles.exists()) FileInputStream(fInFiles) else {
                            val fInSynced = File(File(context.filesDir, "synced_images"), f.name)
                            if (fInSynced.exists()) FileInputStream(fInSynced) else {
                                val fInQr = File(File(context.filesDir, "qrcodes"), f.name)
                                if (fInQr.exists()) FileInputStream(fInQr) else {
                                    val fInAvatars = File(File(context.filesDir, "avatars"), f.name)
                                    if (fInAvatars.exists()) FileInputStream(fInAvatars) else null
                                }
                            }
                        }
                    }
                }
                uri.scheme == "content" -> {
                    try {
                        context.contentResolver.openInputStream(uri)
                    } catch (e: Exception) {
                        val name = uri.lastPathSegment?.substringAfterLast("/") ?: ""
                        val fInFiles = File(context.filesDir, name)
                        if (fInFiles.exists()) FileInputStream(fInFiles) else null
                    }
                }
                else -> {
                    val direct = File(uriString)
                    if (direct.exists()) FileInputStream(direct) else {
                        val fileName = uriString.substringAfterLast("/")
                        val fInFiles = File(context.filesDir, fileName)
                        if (fInFiles.exists()) FileInputStream(fInFiles) else {
                            val syncedDir = File(context.filesDir, "synced_images")
                            val fInSynced = File(syncedDir, fileName)
                            if (fInSynced.exists()) FileInputStream(fInSynced) else {
                                val fInQr = File(File(context.filesDir, "qrcodes"), fileName)
                                if (fInQr.exists()) FileInputStream(fInQr) else {
                                    val fInAvatars = File(File(context.filesDir, "avatars"), fileName)
                                    if (fInAvatars.exists()) FileInputStream(fInAvatars) else null
                                }
                            }
                        }
                    }
                }
            } ?: return null

            // Đọc nguyên bản 100% byte gốc của file ảnh, tuyệt đối không giảm kích thước hay nén làm giảm chất lượng
            val rawBytes = stream.use { it.readBytes() }
            if (rawBytes.isEmpty()) return null

            val mimeType = when {
                rawBytes.size >= 4 &&
                    rawBytes[0] == 0x89.toByte() &&
                    rawBytes[1] == 0x50.toByte() &&
                    rawBytes[2] == 0x4E.toByte() &&
                    rawBytes[3] == 0x47.toByte() -> "image/png"
                rawBytes.size >= 12 &&
                    rawBytes[0] == 'R'.code.toByte() &&
                    rawBytes[1] == 'I'.code.toByte() &&
                    rawBytes[2] == 'F'.code.toByte() &&
                    rawBytes[3] == 'F'.code.toByte() &&
                    rawBytes[8] == 'W'.code.toByte() &&
                    rawBytes[9] == 'E'.code.toByte() &&
                    rawBytes[10] == 'B'.code.toByte() &&
                    rawBytes[11] == 'P'.code.toByte() -> "image/webp"
                else -> "image/jpeg"
            }
            Pair(rawBytes, mimeType)
        } catch (e: Throwable) {
            Log.e(TAG, "Error reading raw image bytes for uri: $uriString", e)
            null
        }
    }

    fun uriToBase64(context: Context, uriString: String?): String? {
        if (uriString.isNullOrBlank()) return null
        if (uriString.startsWith("data:image/") || uriString.startsWith("chunked_image:")) return uriString

        return try {
            val (rawBytes, mimeType) = readRawImageBytes(context, uriString) ?: return null
            val base64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
            "data:$mimeType;base64,$base64"
        } catch (e: Throwable) {
            Log.e(TAG, "Error encoding original image to base64 for uri: $uriString", e)
            null
        }
    }

    suspend fun uploadOriginalImageToCloud(
        context: Context,
        userId: String,
        uriString: String?,
        entityKey: String
    ): String {
        if (uriString.isNullOrBlank()) return ""
        if (uriString.startsWith("chunked_image:")) return uriString

        val dataUri = if (uriString.startsWith("data:image/")) {
            uriString
        } else {
            uriToBase64(context, uriString) ?: return uriString
        }

        val mimeType = dataUri.substringAfter("data:", "image/jpeg").substringBefore(";base64,", "image/jpeg")
        val base64Part = dataUri.substringAfter("base64,", "")
        if (base64Part.isEmpty()) return dataUri

        // Nếu kích thước chuỗi Base64 <= 650,000 ký tự (~487 KB gốc), lưu trực tiếp trong document
        val maxInlineChars = 650_000
        if (base64Part.length <= maxInlineChars) {
            return dataUri
        }

        // Nếu ảnh gốc có độ phân giải lớn (> 650 KB Base64), tự động chia thành các chunk lưu trên Firestore
        // để giữ nguyên 100% chất lượng và độ sắc nét gốc mà không vượt giới hạn 1MB/document của Firestore
        return try {
            val hash = base64Part.hashCode().toUInt().toString(16)
            val chunks = base64Part.chunked(maxInlineChars)
            val chunksCol = firestore.collection("users").document(userId).collection("image_chunks")
            for ((index, chunkData) in chunks.withIndex()) {
                val chunkDocId = "${entityKey}_${hash}_$index"
                chunksCol.document(chunkDocId).set(
                    mapOf(
                        "entityKey" to entityKey,
                        "hash" to hash,
                        "chunkIndex" to index,
                        "totalChunks" to chunks.size,
                        "data" to chunkData,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            "chunked_image:$entityKey:${chunks.size}:$mimeType:$hash"
        } catch (e: Exception) {
            Log.e(TAG, "Error uploading chunked original image for $entityKey", e)
            dataUri
        }
    }

    fun base64ToLocalUri(context: Context, dataString: String?, prefix: String, id: Int): String? {
        if (dataString.isNullOrBlank()) return null
        if (!dataString.startsWith("data:image/")) {
            val uri = Uri.parse(dataString)
            if (uri.scheme == "file") {
                val f = File(uri.path ?: "")
                if (f.exists()) return dataString
            }
            return dataString
        }

        return try {
            val mimeType = dataString.substringAfter("data:", "image/jpeg").substringBefore(";base64,", "image/jpeg")
            val ext = when {
                mimeType.contains("png", ignoreCase = true) -> "png"
                mimeType.contains("webp", ignoreCase = true) -> "webp"
                else -> "jpg"
            }
            val base64Part = dataString.substringAfter("base64,")
            val hash = base64Part.hashCode().toUInt().toString(16)
            val dir = File(context.filesDir, "synced_images").apply { if (!exists()) mkdirs() }
            val file = File(dir, "${prefix}_${id}_$hash.$ext")
            if (file.exists() && file.length() > 0L) {
                return Uri.fromFile(file).toString()
            }

            val imageBytes = Base64.decode(base64Part, Base64.DEFAULT)
            // Xóa các bản lưu cũ của cùng đối tượng nếu có
            dir.listFiles()?.forEach { existing ->
                if (existing.name.startsWith("${prefix}_${id}_") || existing.name == "${prefix}_$id.jpg") {
                    try { existing.delete() } catch (_: Exception) {}
                }
            }
            FileOutputStream(file).use { out ->
                out.write(imageBytes)
                out.flush()
            }
            Uri.fromFile(file).toString()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving base64 to local file for $prefix $id", e)
            null
        }
    }

    suspend fun resolveCloudImageToLocalUri(
        context: Context,
        userId: String,
        dataString: String?,
        prefix: String,
        id: Int
    ): String? {
        if (dataString.isNullOrBlank()) return null
        if (dataString.startsWith("chunked_image:")) {
            return try {
                // Format: chunked_image:<entityKey>:<totalChunks>:<mimeType>:<hash>
                val parts = dataString.removePrefix("chunked_image:").split(":")
                if (parts.size < 4) return null
                val entityKey = parts[0]
                val totalChunks = parts[1].toIntOrNull() ?: return null
                val mimeType = parts[2]
                val hash = parts[3]
                val ext = when {
                    mimeType.contains("png", ignoreCase = true) -> "png"
                    mimeType.contains("webp", ignoreCase = true) -> "webp"
                    else -> "jpg"
                }

                val dir = File(context.filesDir, "synced_images").apply { if (!exists()) mkdirs() }
                val targetFile = File(dir, "${prefix}_${id}_$hash.$ext")
                if (targetFile.exists() && targetFile.length() > 0L) {
                    return Uri.fromFile(targetFile).toString()
                }

                val chunksCol = firestore.collection("users").document(userId).collection("image_chunks")
                val sb = StringBuilder()
                for (index in 0 until totalChunks) {
                    val chunkDoc = chunksCol.document("${entityKey}_${hash}_$index").get().await()
                    val chunkData = chunkDoc.getString("data") ?: return null
                    sb.append(chunkData)
                }

                val imageBytes = Base64.decode(sb.toString(), Base64.DEFAULT)
                dir.listFiles()?.forEach { existing ->
                    if (existing.name.startsWith("${prefix}_${id}_") || existing.name == "${prefix}_$id.jpg") {
                        try { existing.delete() } catch (_: Exception) {}
                    }
                }
                FileOutputStream(targetFile).use { out ->
                    out.write(imageBytes)
                    out.flush()
                }
                Uri.fromFile(targetFile).toString()
            } catch (e: Exception) {
                Log.e(TAG, "Error reassembling chunked original image for $prefix $id", e)
                null
            }
        }
        return base64ToLocalUri(context, dataString, prefix, id)
    }

    suspend fun pullAllDataFromCloud(userId: String) = withContext(Dispatchers.IO) {
        try {
            val userDoc = firestore.collection("users").document(userId)
            val prefs = context.getSharedPreferences("proodos_prefs", Context.MODE_PRIVATE)

            // 1. Settings (storeName, financial adjustments, theme, language, etc.)
            try {
                val setDoc = userDoc.collection("settings").document("general").get().await()
                if (setDoc != null && setDoc.exists()) {
                    val storeName = setDoc.getString("storeName")
                    val isDarkMode = setDoc.getBoolean("isDarkMode")
                    val isGridView = setDoc.getBoolean("isGridView")
                    val currentLanguage = setDoc.getString("currentLanguage")
                    val isAutoBackup = setDoc.getBoolean("isAutoBackup")
                    val manualCash = setDoc.getDouble("manualCashAdjustment") ?: setDoc.getLong("manualCashAdjustment")?.toDouble() ?: 0.0
                    val manualAccount = setDoc.getDouble("manualAccountAdjustment") ?: setDoc.getLong("manualAccountAdjustment")?.toDouble() ?: 0.0

                    val editor = prefs.edit()
                    storeName?.let {
                        if (it.isNotBlank()) {
                            editor.putString("saved_store_name", it)
                        }
                    }
                    isDarkMode?.let { editor.putBoolean("is_dark_mode", it) }
                    isGridView?.let { editor.putBoolean("is_grid_view", it) }
                    currentLanguage?.let { editor.putString("current_language", it) }
                    isAutoBackup?.let { editor.putBoolean("auto_backup", it) }
                    MoneySourcePrefs.putExactDouble(editor, MoneySourcePrefs.KEY_MANUAL_CASH, manualCash)
                    MoneySourcePrefs.putExactDouble(editor, MoneySourcePrefs.KEY_MANUAL_ACCOUNT, manualAccount)
                    editor.commit()
                    onSettingsUpdated?.invoke(storeName, isDarkMode, isGridView, currentLanguage, manualCash, manualAccount)
                } else {
                    val zeroEditor = prefs.edit()
                    MoneySourcePrefs.putExactDouble(zeroEditor, MoneySourcePrefs.KEY_MANUAL_CASH, 0.0)
                    MoneySourcePrefs.putExactDouble(zeroEditor, MoneySourcePrefs.KEY_MANUAL_ACCOUNT, 0.0)
                    zeroEditor.commit()
                    onSettingsUpdated?.invoke(null, null, null, null, 0.0, 0.0)
                }

                val authDoc = userDoc.collection("settings").document("account_auth").get().await()
                if (authDoc != null && authDoc.exists()) {
                    val rawAvatar = authDoc.getString("avatarUrl")
                    val resolvedAvatar = if (!rawAvatar.isNullOrBlank() && rawAvatar.startsWith("chunked_image:")) {
                        resolveCloudImageToLocalUri(context, userId, rawAvatar, "avatar", 0) ?: rawAvatar
                    } else rawAvatar
                    val rawQr = authDoc.getString("qrCodeUrl")
                    val resolvedQr = if (!rawQr.isNullOrBlank() && rawQr.startsWith("chunked_image:")) {
                        resolveCloudImageToLocalUri(context, userId, rawQr, "qr", 0) ?: rawQr
                    } else rawQr
                    val authStoreName = authDoc.getString("storeName")
                    onAccountAuthUpdated?.invoke(resolvedAvatar, resolvedQr, authStoreName)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error fetching cloud settings", e)
            }

            // 2. Categories
            try {
                val catsSnap = userDoc.collection("categories").get().await()
                val cloudCats = catsSnap.documents.mapNotNull { doc ->
                    val id = doc.getLong("id")?.toInt() ?: doc.id.toIntOrNull() ?: return@mapNotNull null
                    val name = doc.getString("name") ?: ""
                    Category(id = id, name = name)
                }
                isApplyingCloudSnapshot = true
                try {
                    db.withTransaction {
                        db.categoryDao().deleteAllCategories()
                        if (cloudCats.isNotEmpty()) {
                            db.categoryDao().insertCategories(cloudCats)
                        }
                    }
                } finally {
                    isApplyingCloudSnapshot = false
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error fetching cloud categories", e)
            }

            // 3. Products
            try {
                val prodsSnap = userDoc.collection("products").get().await()
                val cloudProds = mutableListOf<Product>()
                for (doc in prodsSnap.documents) {
                    val id = doc.getLong("id")?.toInt() ?: doc.id.toIntOrNull() ?: continue
                    val name = doc.getString("name") ?: ""
                    val categoryId = doc.getLong("categoryId")?.toInt()
                    val importPrice = doc.getDouble("importPrice") ?: doc.getLong("importPrice")?.toDouble() ?: 0.0
                    val sellPrice = doc.getDouble("sellPrice") ?: doc.getLong("sellPrice")?.toDouble() ?: 0.0
                    val trackInventory = doc.getBoolean("trackInventory") ?: true
                    val stockQuantity = doc.getLong("stockQuantity")?.toInt() ?: 0
                    val rawImageUri = doc.getString("imageUri").takeIf { !it.isNullOrBlank() }
                    val imageUri = resolveCloudImageToLocalUri(context, userId, rawImageUri, "prod", id) ?: rawImageUri
                    val supplierName = doc.getString("supplierName") ?: ""
                    cloudProds.add(
                        Product(
                            id = id,
                            name = name,
                            categoryId = categoryId,
                            importPrice = importPrice,
                            sellPrice = sellPrice,
                            trackInventory = trackInventory,
                            stockQuantity = stockQuantity,
                            imageUri = imageUri,
                            supplierName = supplierName
                        )
                    )
                }
                isApplyingCloudSnapshot = true
                try {
                    db.withTransaction {
                        db.productDao().deleteAllProducts()
                        if (cloudProds.isNotEmpty()) {
                            db.productDao().insertProducts(cloudProds)
                        }
                    }
                } finally {
                    isApplyingCloudSnapshot = false
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error fetching cloud products", e)
            }

            // 4. Invoices
            try {
                val invSnap = userDoc.collection("invoices").get().await()
                val invoices = mutableListOf<Invoice>()
                val invoiceItems = mutableListOf<InvoiceItem>()
                val editor = prefs.edit()
                prefs.all.keys.filter { it.startsWith("invoice_") }.forEach { editor.remove(it) }
                for (doc in invSnap.documents) {
                    val id = doc.getLong("id")?.toInt() ?: doc.id.toIntOrNull() ?: continue
                    val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                    val storeName = doc.getString("storeName") ?: ""
                    val totalAmount = doc.getDouble("totalAmount") ?: doc.getLong("totalAmount")?.toDouble() ?: 0.0
                    val profit = doc.getDouble("profit") ?: doc.getLong("profit")?.toDouble() ?: 0.0
                    val customerName = doc.getString("customerName").takeIf { !it.isNullOrBlank() }
                    val customerPhone = doc.getString("customerPhone").takeIf { !it.isNullOrBlank() }

                    doc.getString("paymentMethod")?.let { editor.putString("invoice_payment_method_$id", it) }
                    doc.getBoolean("isDebt")?.let { editor.putBoolean("invoice_debt_$id", it) }
                    doc.getLong("debtTime")?.let { editor.putLong("invoice_debt_time_$id", it) }
                    val debtPaid = doc.getDouble("debtPaid") ?: doc.getLong("debtPaid")?.toDouble()
                    debtPaid?.let { MoneySourcePrefs.putExactDouble(editor, "invoice_debt_paid_$id", it) }
                    val debtPaidTm = doc.getDouble("debtPaidTm") ?: doc.getLong("debtPaidTm")?.toDouble()
                    debtPaidTm?.let { MoneySourcePrefs.putExactDouble(editor, "invoice_debt_paid_tm_$id", it) }
                    val debtPaidCk = doc.getDouble("debtPaidCk") ?: doc.getLong("debtPaidCk")?.toDouble()
                    debtPaidCk?.let { MoneySourcePrefs.putExactDouble(editor, "invoice_debt_paid_ck_$id", it) }
                    doc.getBoolean("costActive")?.let { editor.putBoolean("invoice_cost_active_$id", it) }
                    doc.getString("costAmount")?.let { editor.putString("invoice_cost_amount_$id", it) }
                    doc.getLong("calendarEventId")?.let { editor.putLong("invoice_calendar_event_$id", it) }

                    invoices.add(Invoice(id, timestamp, storeName, totalAmount, profit, customerName, customerPhone))
                    val rawItems = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
                    for (raw in rawItems) {
                        val itemId = (raw["id"] as? Number)?.toInt() ?: 0
                        val prodId = (raw["productId"] as? Number)?.toInt() ?: 0
                        val prodName = raw["productName"] as? String ?: ""
                        val qty = (raw["quantity"] as? Number)?.toInt() ?: 1
                        val sellPrice = (raw["sellPrice"] as? Number)?.toDouble() ?: 0.0
                        val importPrice = (raw["importPrice"] as? Number)?.toDouble() ?: 0.0
                        invoiceItems.add(InvoiceItem(itemId, id, prodId, prodName, qty, sellPrice, importPrice))
                    }
                }
                editor.commit()
                onMoneySourcePrefsUpdated?.invoke()
                isApplyingCloudSnapshot = true
                try {
                    db.withTransaction {
                        db.invoiceDao().deleteAllInvoices()
                        db.invoiceDao().deleteAllInvoiceItems()
                        if (invoices.isNotEmpty()) {
                            db.invoiceDao().insertInvoices(invoices)
                            db.invoiceDao().insertInvoiceItems(invoiceItems)
                        }
                    }
                } finally {
                    isApplyingCloudSnapshot = false
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error fetching cloud invoices", e)
            }

            // 5. Import Orders
            try {
                val ordSnap = userDoc.collection("importOrders").get().await()
                val orders = mutableListOf<ImportOrder>()
                val orderItems = mutableListOf<ImportOrderItem>()
                val ordEditor = prefs.edit()
                prefs.all.keys.filter { it.startsWith("import_order_") }.forEach { ordEditor.remove(it) }
                for (doc in ordSnap.documents) {
                    val id = doc.getLong("id")?.toInt() ?: doc.id.toIntOrNull() ?: continue
                    val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                    val supplierName = doc.getString("supplierName") ?: ""
                    val totalAmount = doc.getDouble("totalAmount") ?: doc.getLong("totalAmount")?.toDouble() ?: 0.0
                    val isDraft = doc.getBoolean("isDraft") ?: false
                    val rawInvoiceImageUri = doc.getString("invoiceImageUri").takeIf { !it.isNullOrBlank() }
                    val invoiceImageUri = resolveCloudImageToLocalUri(context, userId, rawInvoiceImageUri, "invoice", id) ?: rawInvoiceImageUri

                    val cashPaid = doc.getDouble("cashPaid") ?: doc.getLong("cashPaid")?.toDouble()
                    cashPaid?.let { MoneySourcePrefs.putExactDouble(ordEditor, "import_order_cash_paid_$id", it) }
                    val transferPaid = doc.getDouble("transferPaid") ?: doc.getLong("transferPaid")?.toDouble()
                    transferPaid?.let { MoneySourcePrefs.putExactDouble(ordEditor, "import_order_transfer_paid_$id", it) }

                    orders.add(ImportOrder(id, timestamp, supplierName, totalAmount, isDraft, invoiceImageUri))
                    val rawItems = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
                    for (raw in rawItems) {
                        val itemId = (raw["id"] as? Number)?.toInt() ?: 0
                        val prodId = (raw["productId"] as? Number)?.toInt() ?: 0
                        val prodName = raw["productName"] as? String ?: ""
                        val qty = (raw["quantity"] as? Number)?.toInt() ?: 1
                        val importPrice = (raw["importPrice"] as? Number)?.toDouble() ?: 0.0
                        orderItems.add(ImportOrderItem(itemId, id, prodId, prodName, qty, importPrice))
                    }
                }
                ordEditor.commit()
                isApplyingCloudSnapshot = true
                try {
                    db.withTransaction {
                        db.importOrderDao().deleteAllImportOrders()
                        db.importOrderDao().deleteAllImportOrderItems()
                        if (orders.isNotEmpty()) {
                            db.importOrderDao().insertImportOrders(orders)
                            db.importOrderDao().insertImportOrderItems(orderItems)
                        }
                    }
                } finally {
                    isApplyingCloudSnapshot = false
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error fetching cloud import orders", e)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in pullAllDataFromCloud", e)
        }
    }

    suspend fun wipeResidualCloudUserData(userId: String) = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext
        try {
            withTimeoutOrNull(6000L) {
                val userDoc = firestore.collection("users").document(userId)
                val collectionsToClear = listOf(
                    "settings",
                    "importOrders",
                    "import_orders",
                    "products",
                    "categories",
                    "invoices",
                    "debts",
                    "backups",
                    "image_chunks"
                )
                coroutineScope {
                    val jobs = mutableListOf<Deferred<Any?>>()
                    jobs.add(async {
                        try { userDoc.collection("settings").document("general").delete().await() } catch (_: Exception) {}
                    })
                    jobs.add(async {
                        try { userDoc.collection("backups").document("latest").delete().await() } catch (_: Exception) {}
                    })
                    for (col in collectionsToClear) {
                        jobs.add(async {
                            try {
                                val snap = withTimeoutOrNull(2500L) { userDoc.collection(col).get().await() }
                                snap?.documents?.map { doc ->
                                    async {
                                        try { doc.reference.delete().await() } catch (_: Exception) {}
                                    }
                                }?.awaitAll()
                            } catch (_: Exception) {}
                        })
                    }
                    jobs.awaitAll()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error wiping residual cloud data for $userId", e)
        }
    }

    fun startSync(userId: String, shouldMigrateLocalData: Boolean = false) {
        if (activeUserId == userId && (listeners.isNotEmpty() || startSyncJob?.isActive == true)) {
            return
        }
        stopSync()
        activeUserId = userId
        markSyncOperationStart()

        startSyncJob = scope.launch {
            try {
                if (shouldMigrateLocalData) {
                    // 1. Data Migration: Push any existing local data that's not on cloud (chỉ khi tạo tài khoản mới từ khách)
                    migrateLocalDataToCloud(userId)
                }

                // 2. Tải toàn bộ dữ liệu từ đám mây về máy để mọi thiết bị đăng nhập đều thấy chung dữ liệu ngay lập tức
                pullAllDataFromCloud(userId)

                // 3. Kết nối bộ lắng nghe thời gian thực (Real-time snapshot listeners) để đồng bộ hai chiều liên tục giữa các thiết bị
                withContext(Dispatchers.Main) {
                    if (activeUserId == userId) {
                        attachRealtimeListeners(userId)
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error during startSync", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }

    fun stopSync() {
        activeUserId = null
        startSyncJob?.cancel()
        startSyncJob = null
        syncDebounceJob?.cancel()
        activeSyncOperations.set(0)
        isSnapshotPendingWrites = false
        for (reg in listeners) {
            try {
                reg.remove()
            } catch (e: Exception) {
                Log.w(TAG, "Error removing listener", e)
            }
        }
        listeners.clear()
        _syncProgressMessage.value = null
        _syncState.value = SyncState.OFFLINE
        CloudSyncForegroundService.requestStop(context)
    }

    private suspend fun migrateLocalDataToCloud(userId: String) = withContext(Dispatchers.IO) {
        try {
            val userDoc = firestore.collection("users").document(userId)
            val prefs = context.getSharedPreferences("proodos_prefs", Context.MODE_PRIVATE)

            // 1. Categories migration
            val localCats = db.categoryDao().getAllCategoriesList()
            for (cat in localCats) {
                userDoc.collection("categories").document(cat.id.toString()).set(
                    mapOf(
                        "id" to cat.id,
                        "name" to cat.name,
                        "userId" to userId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }

            // 2. Products migration (sync all products and convert local images to original lossless Base64/chunks)
            val localProds = db.productDao().getAllProductsList()
            for (prod in localProds) {
                val imageBase64 = uploadOriginalImageToCloud(context, userId, prod.imageUri, "prod_${prod.id}")
                userDoc.collection("products").document(prod.id.toString()).set(
                    mapOf(
                        "id" to prod.id,
                        "name" to prod.name,
                        "categoryId" to prod.categoryId,
                        "importPrice" to prod.importPrice,
                        "sellPrice" to prod.sellPrice,
                        "trackInventory" to prod.trackInventory,
                        "stockQuantity" to prod.stockQuantity,
                        "imageUri" to imageBase64,
                        "supplierName" to prod.supplierName,
                        "userId" to userId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }

            // 3. Invoices migration (including payment methods, debts, debt payments, costs)
            val localInvoices = db.invoiceDao().getAllInvoicesList()
            val localItems = db.invoiceDao().getAllInvoiceItemsList()
            val itemsByInvoice = localItems.groupBy { it.invoiceId }

            for (inv in localInvoices) {
                val invItems = itemsByInvoice[inv.id] ?: emptyList()
                val paymentMethod = prefs.getString("invoice_payment_method_${inv.id}", "TM") ?: "TM"
                val isDebt = MoneySourcePrefs.getSafeBoolean(prefs, "invoice_debt_${inv.id}", false)
                val debtTime = MoneySourcePrefs.getSafeLong(prefs, "invoice_debt_time_${inv.id}", 0L)
                val debtPaid = MoneySourcePrefs.getExactDouble(prefs, "invoice_debt_paid_${inv.id}", 0.0)
                val debtPaidTm = MoneySourcePrefs.getExactDouble(prefs, "invoice_debt_paid_tm_${inv.id}", 0.0)
                val debtPaidCk = MoneySourcePrefs.getExactDouble(prefs, "invoice_debt_paid_ck_${inv.id}", 0.0)
                val costActive = MoneySourcePrefs.getSafeBoolean(prefs, "invoice_cost_active_${inv.id}", false)
                val costAmount = prefs.getString("invoice_cost_amount_${inv.id}", "") ?: ""
                val calendarEventId = MoneySourcePrefs.getSafeLong(prefs, "invoice_calendar_event_${inv.id}", -1L)

                userDoc.collection("invoices").document(inv.id.toString()).set(
                    mapOf(
                        "id" to inv.id,
                        "timestamp" to inv.timestamp,
                        "storeName" to inv.storeName,
                        "totalAmount" to inv.totalAmount,
                        "profit" to inv.profit,
                        "customerName" to (inv.customerName ?: ""),
                        "customerPhone" to (inv.customerPhone ?: ""),
                        "userId" to userId,
                        "paymentMethod" to paymentMethod,
                        "isDebt" to isDebt,
                        "debtTime" to debtTime,
                        "debtPaid" to debtPaid,
                        "debtPaidTm" to debtPaidTm,
                        "debtPaidCk" to debtPaidCk,
                        "costActive" to costActive,
                        "costAmount" to costAmount,
                        "calendarEventId" to calendarEventId,
                        "items" to invItems.map { item ->
                            mapOf(
                                "id" to item.id,
                                "productId" to item.productId,
                                "productName" to item.productName,
                                "quantity" to item.quantity,
                                "sellPrice" to item.sellPrice,
                                "importPrice" to item.importPrice
                            )
                        },
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }

            // 4. Import Orders migration (including original invoice image & draft state & payment)
            val localOrders = db.importOrderDao().getAllImportOrdersList()
            val localOrderItems = db.importOrderDao().getAllImportOrderItemsList()
            val itemsByOrder = localOrderItems.groupBy { it.importOrderId }

            for (order in localOrders) {
                val ordItems = itemsByOrder[order.id] ?: emptyList()
                val invoiceImageBase64 = uploadOriginalImageToCloud(context, userId, order.invoiceImageUri, "invoice_${order.id}")
                val cashPaid = MoneySourcePrefs.getExactDouble(prefs, "import_order_cash_paid_${order.id}", 0.0)
                val transferPaid = MoneySourcePrefs.getExactDouble(prefs, "import_order_transfer_paid_${order.id}", 0.0)

                userDoc.collection("importOrders").document(order.id.toString()).set(
                    mapOf(
                        "id" to order.id,
                        "timestamp" to order.timestamp,
                        "supplierName" to order.supplierName,
                        "totalAmount" to order.totalAmount,
                        "isDraft" to order.isDraft,
                        "invoiceImageUri" to invoiceImageBase64,
                        "cashPaid" to cashPaid,
                        "transferPaid" to transferPaid,
                        "userId" to userId,
                        "items" to ordItems.map { item ->
                            mapOf(
                                "id" to item.id,
                                "productId" to item.productId,
                                "productName" to item.productName,
                                "quantity" to item.quantity,
                                "importPrice" to item.importPrice
                            )
                        },
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }

            // 5. Settings & configurations migration
            val storeName = prefs.getString("saved_store_name", "") ?: ""
            val isAutoBackup = prefs.getBoolean("auto_backup", true)
            val hasAnyOrdersOrProducts = localProds.isNotEmpty() || localInvoices.isNotEmpty() || localOrders.isNotEmpty()
            val manualCash = if (hasAnyOrdersOrProducts) MoneySourcePrefs.getExactDouble(prefs, MoneySourcePrefs.KEY_MANUAL_CASH, 0.0) else 0.0
            val manualAccount = if (hasAnyOrdersOrProducts) MoneySourcePrefs.getExactDouble(prefs, MoneySourcePrefs.KEY_MANUAL_ACCOUNT, 0.0) else 0.0
            if (!hasAnyOrdersOrProducts) {
                val resetEditor = prefs.edit()
                MoneySourcePrefs.putExactDouble(resetEditor, MoneySourcePrefs.KEY_MANUAL_CASH, 0.0)
                MoneySourcePrefs.putExactDouble(resetEditor, MoneySourcePrefs.KEY_MANUAL_ACCOUNT, 0.0)
                resetEditor.apply()
                onSettingsUpdated?.invoke(null, null, null, null, 0.0, 0.0)
            }
            val isDarkMode = prefs.getBoolean("is_dark_mode", false)
            val isGridView = prefs.getBoolean("is_grid_view", false)
            val currentLanguage = prefs.getString("current_language", "Tiếng Việt") ?: "Tiếng Việt"

            userDoc.collection("settings").document("general").set(
                mapOf(
                    "storeName" to storeName,
                    "isAutoBackup" to isAutoBackup,
                    "manualCashAdjustment" to manualCash,
                    "manualAccountAdjustment" to manualAccount,
                    "isDarkMode" to isDarkMode,
                    "isGridView" to isGridView,
                    "currentLanguage" to currentLanguage,
                    "userId" to userId,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()

            try {
                val localAcc = com.example.ui.AccountAuthManager.getLocalAccountByUserId(context, userId)
                if (localAcc != null) {
                    val avatarCloud = uploadOriginalImageToCloud(context, userId, localAcc.avatarUrl, "avatar_$userId")
                    val qrCloud = uploadOriginalImageToCloud(context, userId, localAcc.qrCodeUrl, "qr_$userId")
                    userDoc.collection("settings").document("account_auth").set(
                        mapOf(
                            "email" to localAcc.email,
                            "storeName" to localAcc.storeName,
                            "passwordHash" to localAcc.passwordHash,
                            "salt" to localAcc.salt,
                            "avatarUrl" to avatarCloud,
                            "qrCodeUrl" to qrCloud,
                            "userId" to userId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        com.google.firebase.firestore.SetOptions.merge()
                    ).await()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not sync account_auth in migrateLocalDataToCloud", e)
            }

            Log.i(TAG, "All data and images successfully synced to cloud for user $userId")
        } catch (e: Exception) {
            Log.e(TAG, "Error in migrateLocalDataToCloud", e)
        }
    }

    suspend fun backupAllDataToCloud(
        userId: String,
        onProgress: ((Float, String) -> Unit)? = null
    ): Boolean = scope.async {
        val notifyProgress: (Float, String) -> Unit = { pct, msg ->
            _syncProgressMessage.value = msg
            try {
                onProgress?.invoke(pct, msg)
            } catch (_: Exception) {}
        }
        markSyncOperationStart("Đang đồng bộ toàn bộ dữ liệu lên đám mây...")
        try {
            val userDoc = firestore.collection("users").document(userId)
            val prefs = context.getSharedPreferences("proodos_prefs", Context.MODE_PRIVATE)

            notifyProgress(0.05f, "Đang kết nối tài khoản đám mây...")

            // 1. Categories
            val localCats = db.categoryDao().getAllCategoriesList()
            notifyProgress(0.12f, "Đang đồng bộ danh mục (${localCats.size})...")
            for (cat in localCats) {
                userDoc.collection("categories").document(cat.id.toString()).set(
                    mapOf(
                        "id" to cat.id,
                        "name" to cat.name,
                        "userId" to userId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }

            // 2. Products & All Product Images (100% original resolution & sharpness)
            val localProds = db.productDao().getAllProductsList()
            val totalProds = localProds.size.coerceAtLeast(1)
            for ((idx, prod) in localProds.withIndex()) {
                val pct = 0.15f + (idx.toFloat() / totalProds) * 0.30f
                val hasImg = !prod.imageUri.isNullOrBlank()
                val label = if (hasImg) "Đang tải ảnh gốc & sản phẩm: ${prod.name}..." else "Đang đồng bộ sản phẩm: ${prod.name}..."
                notifyProgress(pct, label)
                val imageBase64 = uploadOriginalImageToCloud(context, userId, prod.imageUri, "prod_${prod.id}")
                userDoc.collection("products").document(prod.id.toString()).set(
                    mapOf(
                        "id" to prod.id,
                        "name" to prod.name,
                        "categoryId" to prod.categoryId,
                        "importPrice" to prod.importPrice,
                        "sellPrice" to prod.sellPrice,
                        "trackInventory" to prod.trackInventory,
                        "stockQuantity" to prod.stockQuantity,
                        "imageUri" to imageBase64,
                        "supplierName" to prod.supplierName,
                        "userId" to userId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }

            // 3. Invoices & Items
            val localInvoices = db.invoiceDao().getAllInvoicesList()
            val localItems = db.invoiceDao().getAllInvoiceItemsList()
            val itemsByInvoice = localItems.groupBy { it.invoiceId }
            val totalInvs = localInvoices.size.coerceAtLeast(1)
            for ((idx, inv) in localInvoices.withIndex()) {
                val pct = 0.45f + (idx.toFloat() / totalInvs) * 0.20f
                notifyProgress(pct, "Đang đồng bộ hóa đơn #${inv.id}...")
                val invItems = itemsByInvoice[inv.id] ?: emptyList()
                val paymentMethod = prefs.getString("invoice_payment_method_${inv.id}", "TM") ?: "TM"
                val isDebt = MoneySourcePrefs.getSafeBoolean(prefs, "invoice_debt_${inv.id}", false)
                val debtTime = MoneySourcePrefs.getSafeLong(prefs, "invoice_debt_time_${inv.id}", 0L)
                val debtPaid = MoneySourcePrefs.getExactDouble(prefs, "invoice_debt_paid_${inv.id}", 0.0)
                val debtPaidTm = MoneySourcePrefs.getExactDouble(prefs, "invoice_debt_paid_tm_${inv.id}", 0.0)
                val debtPaidCk = MoneySourcePrefs.getExactDouble(prefs, "invoice_debt_paid_ck_${inv.id}", 0.0)
                val costActive = MoneySourcePrefs.getSafeBoolean(prefs, "invoice_cost_active_${inv.id}", false)
                val costAmount = prefs.getString("invoice_cost_amount_${inv.id}", "") ?: ""
                val calendarEventId = MoneySourcePrefs.getSafeLong(prefs, "invoice_calendar_event_${inv.id}", -1L)

                userDoc.collection("invoices").document(inv.id.toString()).set(
                    mapOf(
                        "id" to inv.id,
                        "timestamp" to inv.timestamp,
                        "storeName" to inv.storeName,
                        "totalAmount" to inv.totalAmount,
                        "profit" to inv.profit,
                        "customerName" to (inv.customerName ?: ""),
                        "customerPhone" to (inv.customerPhone ?: ""),
                        "userId" to userId,
                        "paymentMethod" to paymentMethod,
                        "isDebt" to isDebt,
                        "debtTime" to debtTime,
                        "debtPaid" to debtPaid,
                        "debtPaidTm" to debtPaidTm,
                        "debtPaidCk" to debtPaidCk,
                        "costActive" to costActive,
                        "costAmount" to costAmount,
                        "calendarEventId" to calendarEventId,
                        "items" to invItems.map { item ->
                            mapOf(
                                "id" to item.id,
                                "productId" to item.productId,
                                "productName" to item.productName,
                                "quantity" to item.quantity,
                                "sellPrice" to item.sellPrice,
                                "importPrice" to item.importPrice
                            )
                        },
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }

            // 4. Import Orders & Invoice Images (100% original resolution & sharpness)
            val localOrders = db.importOrderDao().getAllImportOrdersList()
            val localOrderItems = db.importOrderDao().getAllImportOrderItemsList()
            val itemsByOrder = localOrderItems.groupBy { it.importOrderId }
            val totalOrders = localOrders.size.coerceAtLeast(1)
            for ((idx, order) in localOrders.withIndex()) {
                val pct = 0.65f + (idx.toFloat() / totalOrders) * 0.20f
                val hasImg = !order.invoiceImageUri.isNullOrBlank()
                val label = if (hasImg) "Đang tải ảnh hóa đơn gốc & đơn nhập #${order.id}..." else "Đang đồng bộ đơn nhập #${order.id}..."
                notifyProgress(pct, label)
                val ordItems = itemsByOrder[order.id] ?: emptyList()
                val invoiceImageBase64 = uploadOriginalImageToCloud(context, userId, order.invoiceImageUri, "invoice_${order.id}")
                val cashPaid = MoneySourcePrefs.getExactDouble(prefs, "import_order_cash_paid_${order.id}", 0.0)
                val transferPaid = MoneySourcePrefs.getExactDouble(prefs, "import_order_transfer_paid_${order.id}", 0.0)

                userDoc.collection("importOrders").document(order.id.toString()).set(
                    mapOf(
                        "id" to order.id,
                        "timestamp" to order.timestamp,
                        "supplierName" to order.supplierName,
                        "totalAmount" to order.totalAmount,
                        "isDraft" to order.isDraft,
                        "invoiceImageUri" to invoiceImageBase64,
                        "cashPaid" to cashPaid,
                        "transferPaid" to transferPaid,
                        "userId" to userId,
                        "items" to ordItems.map { item ->
                            mapOf(
                                "id" to item.id,
                                "productId" to item.productId,
                                "productName" to item.productName,
                                "quantity" to item.quantity,
                                "importPrice" to item.importPrice
                            )
                        },
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }

            // 5. Settings & Configurations
            notifyProgress(0.88f, "Đang đồng bộ cấu hình & cài đặt hệ thống...")
            val storeName = prefs.getString("saved_store_name", "") ?: ""
            val isAutoBackup = prefs.getBoolean("auto_backup", true)
            val manualCash = MoneySourcePrefs.getExactDouble(prefs, MoneySourcePrefs.KEY_MANUAL_CASH, 0.0)
            val manualAccount = MoneySourcePrefs.getExactDouble(prefs, MoneySourcePrefs.KEY_MANUAL_ACCOUNT, 0.0)
            val isDarkMode = prefs.getBoolean("is_dark_mode", false)
            val isGridView = prefs.getBoolean("is_grid_view", false)
            val currentLanguage = prefs.getString("current_language", "Tiếng Việt") ?: "Tiếng Việt"

            userDoc.collection("settings").document("general").set(
                mapOf(
                    "storeName" to storeName,
                    "isAutoBackup" to isAutoBackup,
                    "manualCashAdjustment" to manualCash,
                    "manualAccountAdjustment" to manualAccount,
                    "isDarkMode" to isDarkMode,
                    "isGridView" to isGridView,
                    "currentLanguage" to currentLanguage,
                    "userId" to userId,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()

            try {
                val localAcc = com.example.ui.AccountAuthManager.getLocalAccountByUserId(context, userId)
                if (localAcc != null) {
                    val avatarCloud = uploadOriginalImageToCloud(context, userId, localAcc.avatarUrl, "avatar_$userId")
                    val qrCloud = uploadOriginalImageToCloud(context, userId, localAcc.qrCodeUrl, "qr_$userId")
                    userDoc.collection("settings").document("account_auth").set(
                        mapOf(
                            "email" to localAcc.email,
                            "storeName" to localAcc.storeName,
                            "passwordHash" to localAcc.passwordHash,
                            "salt" to localAcc.salt,
                            "avatarUrl" to avatarCloud,
                            "qrCodeUrl" to qrCloud,
                            "userId" to userId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        com.google.firebase.firestore.SetOptions.merge()
                    ).await()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not sync account_auth in backupAllDataToCloud", e)
            }

            // 6. Manifest sync
            notifyProgress(0.96f, "Đang hoàn tất đồng bộ an toàn...")
            userDoc.collection("backups").document("latest").set(
                mapOf(
                    "backupTimestamp" to FieldValue.serverTimestamp(),
                    "totalCategories" to localCats.size,
                    "totalProducts" to localProds.size,
                    "totalInvoices" to localInvoices.size,
                    "totalImportOrders" to localOrders.size,
                    "status" to "SUCCESS"
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()

            notifyProgress(1.0f, "Đã đồng bộ hóa thành công toàn bộ dữ liệu & hình ảnh!")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error in backupAllDataToCloud", e)
            notifyProgress(0f, "Lỗi đồng bộ: ${e.localizedMessage}")
            false
        } finally {
            markSyncOperationEnd()
        }
    }.await()

    suspend fun syncAllDataToCloud(
        userId: String,
        onProgress: ((Float, String) -> Unit)? = null
    ): Boolean = backupAllDataToCloud(userId, onProgress)

    private fun attachRealtimeListeners(userId: String) {
        val userDoc = firestore.collection("users").document(userId)

        // 1. Categories listener
        val catReg = userDoc.collection("categories").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error in categories listener", error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                updateSyncStatusFromSnapshot(snapshot.metadata.hasPendingWrites())
                scope.launch(Dispatchers.IO) {
                    val cloudCats = snapshot.documents.mapNotNull { doc ->
                        val id = doc.getLong("id")?.toInt() ?: doc.id.toIntOrNull() ?: return@mapNotNull null
                        val name = doc.getString("name") ?: ""
                        Category(id = id, name = name)
                    }
                    if (cloudCats.isNotEmpty() || snapshot.documents.isEmpty()) {
                        isApplyingCloudSnapshot = true
                        try {
                            db.withTransaction {
                                db.categoryDao().deleteAllCategories()
                                db.categoryDao().insertCategories(cloudCats)
                            }
                        } finally {
                            isApplyingCloudSnapshot = false
                        }
                    }
                }
            }
        }
        listeners.add(catReg)

        // 2. Products listener
        val prodReg = userDoc.collection("products").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error in products listener", error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                updateSyncStatusFromSnapshot(snapshot.metadata.hasPendingWrites())
                scope.launch(Dispatchers.IO) {
                    val cloudProds = mutableListOf<Product>()
                    for (doc in snapshot.documents) {
                        val id = doc.getLong("id")?.toInt() ?: doc.id.toIntOrNull() ?: continue
                        val name = doc.getString("name") ?: ""
                        val categoryId = doc.getLong("categoryId")?.toInt()
                        val importPrice = doc.getDouble("importPrice") ?: doc.getLong("importPrice")?.toDouble() ?: 0.0
                        val sellPrice = doc.getDouble("sellPrice") ?: doc.getLong("sellPrice")?.toDouble() ?: 0.0
                        val trackInventory = doc.getBoolean("trackInventory") ?: true
                        val stockQuantity = doc.getLong("stockQuantity")?.toInt() ?: 0
                        val rawImageUri = doc.getString("imageUri").takeIf { !it.isNullOrBlank() }
                        val imageUri = resolveCloudImageToLocalUri(context, userId, rawImageUri, "prod", id) ?: rawImageUri
                        val supplierName = doc.getString("supplierName") ?: ""
                        cloudProds.add(
                            Product(
                                id = id,
                                name = name,
                                categoryId = categoryId,
                                importPrice = importPrice,
                                sellPrice = sellPrice,
                                trackInventory = trackInventory,
                                stockQuantity = stockQuantity,
                                imageUri = imageUri,
                                supplierName = supplierName
                            )
                        )
                    }
                    if (cloudProds.isNotEmpty() || snapshot.documents.isEmpty()) {
                        isApplyingCloudSnapshot = true
                        try {
                            db.withTransaction {
                                db.productDao().deleteAllProducts()
                                db.productDao().insertProducts(cloudProds)
                            }
                        } finally {
                            isApplyingCloudSnapshot = false
                        }
                    }
                }
            }
        }
        listeners.add(prodReg)

        // 3. Invoices listener
        val invReg = userDoc.collection("invoices").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error in invoices listener", error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                updateSyncStatusFromSnapshot(snapshot.metadata.hasPendingWrites())
                scope.launch(Dispatchers.IO) {
                    val invoices = mutableListOf<Invoice>()
                    val invoiceItems = mutableListOf<InvoiceItem>()

                    val prefs = context.getSharedPreferences("proodos_prefs", Context.MODE_PRIVATE)
                    val editor = prefs.edit()
                    prefs.all.keys.filter { it.startsWith("invoice_") }.forEach { editor.remove(it) }

                    for (doc in snapshot.documents) {
                        val id = doc.getLong("id")?.toInt() ?: doc.id.toIntOrNull() ?: continue
                        val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                        val storeName = doc.getString("storeName") ?: ""
                        val totalAmount = doc.getDouble("totalAmount") ?: doc.getLong("totalAmount")?.toDouble() ?: 0.0
                        val profit = doc.getDouble("profit") ?: doc.getLong("profit")?.toDouble() ?: 0.0
                        val customerName = doc.getString("customerName").takeIf { !it.isNullOrBlank() }
                        val customerPhone = doc.getString("customerPhone").takeIf { !it.isNullOrBlank() }

                        // Sync invoice metadata into local SharedPreferences
                        doc.getString("paymentMethod")?.let { editor.putString("invoice_payment_method_$id", it) }
                        doc.getBoolean("isDebt")?.let { editor.putBoolean("invoice_debt_$id", it) }
                        doc.getLong("debtTime")?.let { editor.putLong("invoice_debt_time_$id", it) }
                        val debtPaid = doc.getDouble("debtPaid") ?: doc.getLong("debtPaid")?.toDouble()
                        debtPaid?.let { MoneySourcePrefs.putExactDouble(editor, "invoice_debt_paid_$id", it) }
                        val debtPaidTm = doc.getDouble("debtPaidTm") ?: doc.getLong("debtPaidTm")?.toDouble()
                        debtPaidTm?.let { MoneySourcePrefs.putExactDouble(editor, "invoice_debt_paid_tm_$id", it) }
                        val debtPaidCk = doc.getDouble("debtPaidCk") ?: doc.getLong("debtPaidCk")?.toDouble()
                        debtPaidCk?.let { MoneySourcePrefs.putExactDouble(editor, "invoice_debt_paid_ck_$id", it) }
                        doc.getBoolean("costActive")?.let { editor.putBoolean("invoice_cost_active_$id", it) }
                        doc.getString("costAmount")?.let { editor.putString("invoice_cost_amount_$id", it) }
                        doc.getLong("calendarEventId")?.let { editor.putLong("invoice_calendar_event_$id", it) }

                        invoices.add(
                            Invoice(
                                id = id,
                                timestamp = timestamp,
                                storeName = storeName,
                                totalAmount = totalAmount,
                                profit = profit,
                                customerName = customerName,
                                customerPhone = customerPhone
                            )
                        )

                        val rawItems = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
                        for (raw in rawItems) {
                            val itemId = (raw["id"] as? Number)?.toInt() ?: 0
                            val prodId = (raw["productId"] as? Number)?.toInt() ?: 0
                            val prodName = raw["productName"] as? String ?: ""
                            val qty = (raw["quantity"] as? Number)?.toInt() ?: 1
                            val sellPrice = (raw["sellPrice"] as? Number)?.toDouble() ?: 0.0
                            val importPrice = (raw["importPrice"] as? Number)?.toDouble() ?: 0.0
                            invoiceItems.add(
                                InvoiceItem(
                                    id = itemId,
                                    invoiceId = id,
                                    productId = prodId,
                                    productName = prodName,
                                    quantity = qty,
                                    sellPrice = sellPrice,
                                    importPrice = importPrice
                                )
                            )
                        }
                    }
                    editor.commit()
                    onMoneySourcePrefsUpdated?.invoke()

                    isApplyingCloudSnapshot = true
                    try {
                        db.withTransaction {
                            db.invoiceDao().deleteAllInvoices()
                            db.invoiceDao().deleteAllInvoiceItems()
                            db.invoiceDao().insertInvoices(invoices)
                            db.invoiceDao().insertInvoiceItems(invoiceItems)
                        }
                    } finally {
                        isApplyingCloudSnapshot = false
                    }
                }
            }
        }
        listeners.add(invReg)

        // 4. Import Orders listener
        val ordReg = userDoc.collection("importOrders").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error in importOrders listener", error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                updateSyncStatusFromSnapshot(snapshot.metadata.hasPendingWrites())
                scope.launch(Dispatchers.IO) {
                    val orders = mutableListOf<ImportOrder>()
                    val orderItems = mutableListOf<ImportOrderItem>()
                    val prefs = context.getSharedPreferences("proodos_prefs", Context.MODE_PRIVATE)
                    val ordEditor = prefs.edit()
                    prefs.all.keys.filter { it.startsWith("import_order_") }.forEach { ordEditor.remove(it) }

                    for (doc in snapshot.documents) {
                        val id = doc.getLong("id")?.toInt() ?: doc.id.toIntOrNull() ?: continue
                        val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                        val supplierName = doc.getString("supplierName") ?: ""
                        val totalAmount = doc.getDouble("totalAmount") ?: doc.getLong("totalAmount")?.toDouble() ?: 0.0
                        val isDraft = doc.getBoolean("isDraft") ?: false
                        val rawInvoiceImageUri = doc.getString("invoiceImageUri").takeIf { !it.isNullOrBlank() }
                        val invoiceImageUri = resolveCloudImageToLocalUri(context, userId, rawInvoiceImageUri, "invoice", id) ?: rawInvoiceImageUri

                        val cashPaid = doc.getDouble("cashPaid") ?: doc.getLong("cashPaid")?.toDouble()
                        cashPaid?.let { MoneySourcePrefs.putExactDouble(ordEditor, "import_order_cash_paid_$id", it) }
                        val transferPaid = doc.getDouble("transferPaid") ?: doc.getLong("transferPaid")?.toDouble()
                        transferPaid?.let { MoneySourcePrefs.putExactDouble(ordEditor, "import_order_transfer_paid_$id", it) }

                        orders.add(
                            ImportOrder(
                                id = id,
                                timestamp = timestamp,
                                supplierName = supplierName,
                                totalAmount = totalAmount,
                                isDraft = isDraft,
                                invoiceImageUri = invoiceImageUri
                            )
                        )

                        val rawItems = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
                        for (raw in rawItems) {
                            val itemId = (raw["id"] as? Number)?.toInt() ?: 0
                            val prodId = (raw["productId"] as? Number)?.toInt() ?: 0
                            val prodName = raw["productName"] as? String ?: ""
                            val qty = (raw["quantity"] as? Number)?.toInt() ?: 1
                            val importPrice = (raw["importPrice"] as? Number)?.toDouble() ?: 0.0
                            orderItems.add(
                                ImportOrderItem(
                                    id = itemId,
                                    importOrderId = id,
                                    productId = prodId,
                                    productName = prodName,
                                    quantity = qty,
                                    importPrice = importPrice
                                )
                            )
                        }
                    }
                    ordEditor.commit()

                    isApplyingCloudSnapshot = true
                    try {
                        db.withTransaction {
                            db.importOrderDao().deleteAllImportOrders()
                            db.importOrderDao().deleteAllImportOrderItems()
                            db.importOrderDao().insertImportOrders(orders)
                            db.importOrderDao().insertImportOrderItems(orderItems)
                        }
                    } finally {
                        isApplyingCloudSnapshot = false
                    }
                }
            }
        }
        listeners.add(ordReg)

        // 5. Settings listener
        val setReg = userDoc.collection("settings").document("general").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error in settings listener", error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                updateSyncStatusFromSnapshot(snapshot.metadata.hasPendingWrites())
                val cloudStoreName = snapshot.getString("storeName")
                val isAutoBackup = snapshot.getBoolean("isAutoBackup")
                val manualCash = snapshot.getDouble("manualCashAdjustment") ?: snapshot.getLong("manualCashAdjustment")?.toDouble() ?: 0.0
                val manualAccount = snapshot.getDouble("manualAccountAdjustment") ?: snapshot.getLong("manualAccountAdjustment")?.toDouble() ?: 0.0
                val isDarkMode = snapshot.getBoolean("isDarkMode")
                val isGridView = snapshot.getBoolean("isGridView")
                val currentLanguage = snapshot.getString("currentLanguage")

                val prefs = context.getSharedPreferences("proodos_prefs", Context.MODE_PRIVATE)
                val editor = prefs.edit()
                if (!cloudStoreName.isNullOrBlank()) {
                    editor.putString("saved_store_name", cloudStoreName)
                }
                if (isAutoBackup != null) {
                    editor.putBoolean("auto_backup", isAutoBackup)
                }
                MoneySourcePrefs.putExactDouble(editor, MoneySourcePrefs.KEY_MANUAL_CASH, manualCash)
                MoneySourcePrefs.putExactDouble(editor, MoneySourcePrefs.KEY_MANUAL_ACCOUNT, manualAccount)
                if (isDarkMode != null) {
                    editor.putBoolean("is_dark_mode", isDarkMode)
                }
                if (isGridView != null) {
                    editor.putBoolean("is_grid_view", isGridView)
                }
                if (!currentLanguage.isNullOrBlank()) {
                    editor.putString("current_language", currentLanguage)
                }
                editor.commit()

                onSettingsUpdated?.invoke(cloudStoreName, isDarkMode, isGridView, currentLanguage, manualCash, manualAccount)
            } else if (snapshot != null && !snapshot.exists()) {
                val prefs = context.getSharedPreferences("proodos_prefs", Context.MODE_PRIVATE)
                val zeroEditor = prefs.edit()
                MoneySourcePrefs.putExactDouble(zeroEditor, MoneySourcePrefs.KEY_MANUAL_CASH, 0.0)
                MoneySourcePrefs.putExactDouble(zeroEditor, MoneySourcePrefs.KEY_MANUAL_ACCOUNT, 0.0)
                zeroEditor.commit()
                onSettingsUpdated?.invoke(null, null, null, null, 0.0, 0.0)
            }
        }
        listeners.add(setReg)

        // 6. Account Auth (avatarUrl, qrCodeUrl, storeName) listener
        val authReg = userDoc.collection("settings").document("account_auth").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error in account_auth listener", error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                updateSyncStatusFromSnapshot(snapshot.metadata.hasPendingWrites())
                val rawAvatar = snapshot.getString("avatarUrl")
                val rawQr = snapshot.getString("qrCodeUrl")
                val authStoreName = snapshot.getString("storeName")
                scope.launch(Dispatchers.IO) {
                    val resolvedAvatar = if (!rawAvatar.isNullOrBlank() && rawAvatar.startsWith("chunked_image:")) {
                        resolveCloudImageToLocalUri(context, userId, rawAvatar, "avatar", 0) ?: rawAvatar
                    } else rawAvatar
                    val resolvedQr = if (!rawQr.isNullOrBlank() && rawQr.startsWith("chunked_image:")) {
                        resolveCloudImageToLocalUri(context, userId, rawQr, "qr", 0) ?: rawQr
                    } else rawQr
                    onAccountAuthUpdated?.invoke(resolvedAvatar, resolvedQr, authStoreName)
                }
            }
        }
        listeners.add(authReg)
    }

    private fun updateSyncStatusFromSnapshot(hasPendingWrites: Boolean) {
        if (activeUserId == null) {
            _syncState.value = SyncState.OFFLINE
            _syncProgressMessage.value = null
            return
        }
        isSnapshotPendingWrites = hasPendingWrites
        if (hasPendingWrites || activeSyncOperations.get() > 0) {
            syncDebounceJob?.cancel()
            _syncState.value = SyncState.SYNCING
            if (hasPendingWrites && isNetworkAvailable()) {
                CloudSyncForegroundService.ensureStarted(context)
            }
        } else {
            // Khi không còn pending writes và không còn tác vụ nào đang ghi:
            // Chờ 800ms ổn định chắc chắn thành công mới chuyển sang màu xanh, tránh chuyển đổi nhấp nháy
            if (_syncState.value != SyncState.SYNCED) {
                syncDebounceJob?.cancel()
                syncDebounceJob = scope.launch {
                    awaitPendingCloudWritesIfOnline(timeoutMs = 15_000L)
                    kotlinx.coroutines.delay(800)
                    if (activeUserId != null && activeSyncOperations.get() == 0 && !isSnapshotPendingWrites) {
                        _syncState.value = SyncState.SYNCED
                        _syncProgressMessage.value = null
                    }
                }
            }
        }
    }

    // --- Write Synchronization Methods ---

    fun syncSaveProduct(product: Product) {
        val uid = activeUserId ?: return
        if (isApplyingCloudSnapshot) return
        markSyncOperationStart("Đang đồng bộ sản phẩm: ${product.name}...")
        scope.launch {
            try {
                val cloudImage = uploadOriginalImageToCloud(context, uid, product.imageUri, "prod_${product.id}")
                firestore.collection("users").document(uid)
                    .collection("products").document(product.id.toString())
                    .set(
                        mapOf(
                            "id" to product.id,
                            "name" to product.name,
                            "categoryId" to product.categoryId,
                            "importPrice" to product.importPrice,
                            "sellPrice" to product.sellPrice,
                            "trackInventory" to product.trackInventory,
                            "stockQuantity" to product.stockQuantity,
                            "imageUri" to cloudImage,
                            "supplierName" to product.supplierName,
                            "userId" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to syncSaveProduct", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }

    fun syncDeleteProduct(productId: Int) {
        val uid = activeUserId ?: return
        if (isApplyingCloudSnapshot) return
        markSyncOperationStart()
        scope.launch {
            try {
                firestore.collection("users").document(uid)
                    .collection("products").document(productId.toString())
                    .delete().await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to syncDeleteProduct", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }

    fun syncSaveCategory(category: Category) {
        val uid = activeUserId ?: return
        if (isApplyingCloudSnapshot) return
        markSyncOperationStart()
        scope.launch {
            try {
                firestore.collection("users").document(uid)
                    .collection("categories").document(category.id.toString())
                    .set(
                        mapOf(
                            "id" to category.id,
                            "name" to category.name,
                            "userId" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to syncSaveCategory", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }

    fun syncDeleteCategory(categoryId: Int) {
        val uid = activeUserId ?: return
        if (isApplyingCloudSnapshot) return
        markSyncOperationStart()
        scope.launch {
            try {
                firestore.collection("users").document(uid)
                    .collection("categories").document(categoryId.toString())
                    .delete().await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to syncDeleteCategory", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }

    fun syncSaveInvoice(invoice: Invoice, items: List<InvoiceItem>) {
        val uid = activeUserId ?: return
        if (isApplyingCloudSnapshot) return
        markSyncOperationStart()
        scope.launch {
            try {
                val prefs = context.getSharedPreferences("proodos_prefs", Context.MODE_PRIVATE)
                val paymentMethod = prefs.getString("invoice_payment_method_${invoice.id}", "TM") ?: "TM"
                val isDebt = MoneySourcePrefs.getSafeBoolean(prefs, "invoice_debt_${invoice.id}", false)
                val debtTime = MoneySourcePrefs.getSafeLong(prefs, "invoice_debt_time_${invoice.id}", 0L)
                val debtPaid = MoneySourcePrefs.getExactDouble(prefs, "invoice_debt_paid_${invoice.id}", 0.0)
                val debtPaidTm = MoneySourcePrefs.getExactDouble(prefs, "invoice_debt_paid_tm_${invoice.id}", 0.0)
                val debtPaidCk = MoneySourcePrefs.getExactDouble(prefs, "invoice_debt_paid_ck_${invoice.id}", 0.0)
                val costActive = MoneySourcePrefs.getSafeBoolean(prefs, "invoice_cost_active_${invoice.id}", false)
                val costAmount = prefs.getString("invoice_cost_amount_${invoice.id}", "") ?: ""

                firestore.collection("users").document(uid)
                    .collection("invoices").document(invoice.id.toString())
                    .set(
                        mapOf(
                            "id" to invoice.id,
                            "timestamp" to invoice.timestamp,
                            "storeName" to invoice.storeName,
                            "totalAmount" to invoice.totalAmount,
                            "profit" to invoice.profit,
                            "customerName" to (invoice.customerName ?: ""),
                            "customerPhone" to (invoice.customerPhone ?: ""),
                            "userId" to uid,
                            "paymentMethod" to paymentMethod,
                            "isDebt" to isDebt,
                            "debtTime" to debtTime,
                            "debtPaid" to debtPaid,
                            "debtPaidTm" to debtPaidTm,
                            "debtPaidCk" to debtPaidCk,
                            "costActive" to costActive,
                            "costAmount" to costAmount,
                            "items" to items.map { item ->
                                mapOf(
                                    "id" to item.id,
                                    "productId" to item.productId,
                                    "productName" to item.productName,
                                    "quantity" to item.quantity,
                                    "sellPrice" to item.sellPrice,
                                    "importPrice" to item.importPrice
                                )
                            },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to syncSaveInvoice", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }

    fun syncUpdateInvoiceMetadata(invoiceId: Int, updates: Map<String, Any>) {
        val uid = activeUserId ?: return
        if (isApplyingCloudSnapshot) return
        markSyncOperationStart()
        scope.launch {
            try {
                val map = updates.toMutableMap()
                map["updatedAt"] = FieldValue.serverTimestamp()
                firestore.collection("users").document(uid)
                    .collection("invoices").document(invoiceId.toString())
                    .set(map, com.google.firebase.firestore.SetOptions.merge()).await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to syncUpdateInvoiceMetadata", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }

    fun syncDeleteInvoice(invoiceId: Int) {
        val uid = activeUserId ?: return
        if (isApplyingCloudSnapshot) return
        markSyncOperationStart()
        scope.launch {
            try {
                firestore.collection("users").document(uid)
                    .collection("invoices").document(invoiceId.toString())
                    .delete().await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to syncDeleteInvoice", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }

    fun syncSaveImportOrder(order: ImportOrder, items: List<ImportOrderItem>) {
        val uid = activeUserId ?: return
        if (isApplyingCloudSnapshot) return
        markSyncOperationStart("Đang đồng bộ đơn nhập hàng...")
        scope.launch {
            try {
                val prefs = context.getSharedPreferences("proodos_prefs", Context.MODE_PRIVATE)
                val cashPaid = MoneySourcePrefs.getExactDouble(prefs, "import_order_cash_paid_${order.id}", 0.0)
                val transferPaid = MoneySourcePrefs.getExactDouble(prefs, "import_order_transfer_paid_${order.id}", 0.0)
                val cloudInvoiceImage = uploadOriginalImageToCloud(context, uid, order.invoiceImageUri, "invoice_${order.id}")
                firestore.collection("users").document(uid)
                    .collection("importOrders").document(order.id.toString())
                    .set(
                        mapOf(
                            "id" to order.id,
                            "timestamp" to order.timestamp,
                            "supplierName" to order.supplierName,
                            "totalAmount" to order.totalAmount,
                            "isDraft" to order.isDraft,
                            "invoiceImageUri" to cloudInvoiceImage,
                            "cashPaid" to cashPaid,
                            "transferPaid" to transferPaid,
                            "userId" to uid,
                            "items" to items.map { item ->
                                mapOf(
                                    "id" to item.id,
                                    "productId" to item.productId,
                                    "productName" to item.productName,
                                    "quantity" to item.quantity,
                                    "importPrice" to item.importPrice
                                )
                            },
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        com.google.firebase.firestore.SetOptions.merge()
                    ).await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to syncSaveImportOrder", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }

    fun syncDeleteImportOrder(orderId: Int) {
        val uid = activeUserId ?: return
        if (isApplyingCloudSnapshot) return
        markSyncOperationStart()
        scope.launch {
            try {
                firestore.collection("users").document(uid)
                    .collection("importOrders").document(orderId.toString())
                    .delete().await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to syncDeleteImportOrder", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }

    fun syncSaveSettings(
        storeName: String? = null,
        isAutoBackup: Boolean? = null,
        manualCashAdjustment: Double? = null,
        manualAccountAdjustment: Double? = null,
        isDarkMode: Boolean? = null,
        isGridView: Boolean? = null,
        currentLanguage: String? = null
    ) {
        val uid = activeUserId ?: return
        if (isApplyingCloudSnapshot) return
        markSyncOperationStart()
        scope.launch {
            try {
                val map = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                storeName?.let { map["storeName"] = it }
                isAutoBackup?.let { map["isAutoBackup"] = it }
                manualCashAdjustment?.let { map["manualCashAdjustment"] = it }
                manualAccountAdjustment?.let { map["manualAccountAdjustment"] = it }
                isDarkMode?.let { map["isDarkMode"] = it }
                isGridView?.let { map["isGridView"] = it }
                currentLanguage?.let { map["currentLanguage"] = it }
                firestore.collection("users").document(uid)
                    .collection("settings").document("general")
                    .set(map, com.google.firebase.firestore.SetOptions.merge()).await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to syncSaveSettings", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }

    fun clearCloudData(userId: String? = activeUserId) {
        val uid = userId ?: activeUserId ?: return
        scope.launch(Dispatchers.IO) {
            try {
                markSyncOperationStart()
                val userDoc = firestore.collection("users").document(uid)
                val cats = userDoc.collection("categories").get().await()
                cats.documents.forEach { try { it.reference.delete().await() } catch (_: Exception) {} }
                val prods = userDoc.collection("products").get().await()
                prods.documents.forEach { try { it.reference.delete().await() } catch (_: Exception) {} }
                val invs = userDoc.collection("invoices").get().await()
                invs.documents.forEach { try { it.reference.delete().await() } catch (_: Exception) {} }
                val ords = userDoc.collection("importOrders").get().await()
                ords.documents.forEach { try { it.reference.delete().await() } catch (_: Exception) {} }
                val chunks = userDoc.collection("image_chunks").get().await()
                chunks.documents.forEach { try { it.reference.delete().await() } catch (_: Exception) {} }
                userDoc.collection("settings").document("general").set(
                    mapOf(
                        "manualCashAdjustment" to 0.0,
                        "manualAccountAdjustment" to 0.0,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to clear cloud data", e)
            } finally {
                markSyncOperationEnd()
            }
        }
    }
}
