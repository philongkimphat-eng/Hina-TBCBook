package com.hina.tbcbook.core.anim

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.coroutineContext

data class AnimPackItem(
    val id: String,
    val label: String,
    val filename: String,
    val sizeBytes: Long,
    val sha256: String,
    val fileCount: Int
)

data class AnimManifest(
    val version: String,
    val updatedAt: String,
    val totalBytes: Long,
    val packs: List<AnimPackItem>
)

data class AnimDownloadProgress(
    val currentPackIndex: Int,
    val totalPacks: Int,
    val currentPackId: String,
    val currentPackLabel: String,
    val packBytesDone: Long,
    val packBytesTotal: Long,
    val overallBytesDone: Long,
    val overallBytesTotal: Long,
    val speedBytesPerSec: Long
)

class AnimPackManager(private val context: Context) {

    companion object {
        const val RELEASE_BASE_URL =
            "https://github.com/philongkimphat-eng/Hina-TBCBook/releases/download/anim-pack-latest"
        private const val MANIFEST_FILENAME = "anim_manifest.json"
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 30_000
    }

    val packsDir: File
        get() = File(context.filesDir, "anim_packs").apply { mkdirs() }

    private val localManifestFile: File
        get() = File(packsDir, MANIFEST_FILENAME)

    fun loadLocalManifest(): AnimManifest? {
        if (!localManifestFile.exists()) return null
        return runCatching {
            parseManifest(localManifestFile.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    /** Trả về true nếu máy đã có sẵn đủ tất cả gói trong manifest nội bộ. */
    fun hasCompleteLocalPacks(): Boolean {
        val local = loadLocalManifest() ?: return false
        if (local.packs.isEmpty()) return false
        return local.packs.all { pack ->
            val f = File(packsDir, pack.filename)
            f.exists() && f.length() == pack.sizeBytes
        }
    }

    fun getDownloadedSizeBytes(): Long =
        packsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".zip", ignoreCase = true) }
            ?.sumOf { it.length() }
            ?: 0L

    fun isPackUpToDate(remotePack: AnimPackItem, localManifest: AnimManifest?): Boolean {
        val file = File(packsDir, remotePack.filename)
        if (!file.exists() || file.length() != remotePack.sizeBytes) return false
        val localMatch = localManifest?.packs?.find { it.id == remotePack.id }
        return localMatch != null && localMatch.sha256.equals(remotePack.sha256, ignoreCase = true)
    }

    suspend fun fetchRemoteManifest(): AnimManifest = withContext(Dispatchers.IO) {
        val conn = openWithRedirects("$RELEASE_BASE_URL/$MANIFEST_FILENAME")
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Không tìm thấy gói Animation trên server (HTTP $code). Hãy chạy workflow 'Publish Full Animation Packs' trước.")
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseManifest(text)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadMissingPacks(
        remoteManifest: AnimManifest,
        onPackStatusChanged: (packId: String, done: Boolean) -> Unit = { _, _ -> },
        onProgress: (AnimDownloadProgress) -> Unit
    ) = withContext(Dispatchers.IO) {
        val localManifest = loadLocalManifest()
        val updatedLocalPacks = LinkedHashMap<String, AnimPackItem>()
        localManifest?.packs?.forEach { updatedLocalPacks[it.id] = it }

        val pending = mutableListOf<AnimPackItem>()
        var completedBytes = 0L

        for (pack in remoteManifest.packs) {
            if (isPackUpToDate(pack, localManifest)) {
                completedBytes += pack.sizeBytes
                onPackStatusChanged(pack.id, true)
            } else {
                pending.add(pack)
                onPackStatusChanged(pack.id, false)
            }
        }

        val totalOverallBytes = remoteManifest.packs.sumOf { it.sizeBytes }.coerceAtLeast(1L)

        for ((idx, pack) in pending.withIndex()) {
            coroutineContext.ensureActive()

            val targetFile = File(packsDir, pack.filename)
            val partFile = File(packsDir, "${pack.filename}.part")
            val url = "$RELEASE_BASE_URL/${pack.filename}"

            val conn = openWithRedirects(url)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("Tải ${pack.filename} thất bại (HTTP $code)")
                }

                val expectedSize = if (pack.sizeBytes > 0L) pack.sizeBytes else conn.contentLengthLong.coerceAtLeast(1L)
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(64 * 1024)
                var packDone = 0L
                var lastReportTime = System.nanoTime()
                var bytesSinceLastReport = 0L
                var currentSpeed = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            packDone += read
                            bytesSinceLastReport += read

                            val now = System.nanoTime()
                            val elapsedNs = now - lastReportTime
                            if (elapsedNs >= 200_000_000L || packDone >= expectedSize) {
                                currentSpeed = if (elapsedNs > 0L) {
                                    (bytesSinceLastReport * 1_000_000_000L) / elapsedNs
                                } else currentSpeed
                                lastReportTime = now
                                bytesSinceLastReport = 0L

                                onProgress(
                                    AnimDownloadProgress(
                                        currentPackIndex = idx + 1,
                                        totalPacks = pending.size,
                                        currentPackId = pack.id,
                                        currentPackLabel = pack.label,
                                        packBytesDone = packDone,
                                        packBytesTotal = expectedSize,
                                        overallBytesDone = completedBytes + packDone,
                                        overallBytesTotal = totalOverallBytes,
                                        speedBytesPerSec = currentSpeed
                                    )
                                )
                            }
                        }
                    }
                }

                // Kiểm tra toàn vẹn SHA-256 trước khi chốt file
                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (pack.sha256.isNotEmpty() && !actualSha.equals(pack.sha256, ignoreCase = true)) {
                    partFile.delete()
                    throw IllegalStateException("File ${pack.filename} bị lỗi kiểm tra SHA-256, vui lòng thử lại.")
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }

                completedBytes += pack.sizeBytes
                updatedLocalPacks[pack.id] = pack
                saveLocalManifest(
                    remoteManifest.copy(packs = updatedLocalPacks.values.toList())
                )
                onPackStatusChanged(pack.id, true)
            } finally {
                conn.disconnect()
            }
        }

        saveLocalManifest(remoteManifest)
    }

    fun clearAllPacks() {
        packsDir.listFiles()?.forEach { it.delete() }
    }

    private fun openWithRedirects(startUrl: String, maxRedirects: Int = 5): HttpURLConnection {
        var currentUrl = startUrl
        repeat(maxRedirects) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "Hina-TBCBook-Android")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect rỗng từ $currentUrl")
                currentUrl = URL(URL(currentUrl), loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Quá nhiều lần chuyển hướng khi tải $startUrl")
    }

    private fun parseManifest(raw: String): AnimManifest {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("packs") ?: JSONArray()
        val packs = buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                add(
                    AnimPackItem(
                        id = p.optString("id"),
                        label = p.optString("label", p.optString("id")),
                        filename = p.optString("filename"),
                        sizeBytes = p.optLong("size_bytes", 0L),
                        sha256 = p.optString("sha256", ""),
                        fileCount = p.optInt("file_count", 0)
                    )
                )
            }
        }
        return AnimManifest(
            version = root.optString("version", "unknown"),
            updatedAt = root.optString("updated_at", ""),
            totalBytes = root.optLong("total_bytes", packs.sumOf { it.sizeBytes }),
            packs = packs
        )
    }

    private fun saveLocalManifest(manifest: AnimManifest) {
        val arr = JSONArray()
        manifest.packs.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("label", p.label)
                    put("filename", p.filename)
                    put("size_bytes", p.sizeBytes)
                    put("sha256", p.sha256)
                    put("file_count", p.fileCount)
                }
            )
        }
        val obj = JSONObject().apply {
            put("version", manifest.version)
            put("updated_at", manifest.updatedAt)
            put("total_bytes", manifest.totalBytes)
            put("packs", arr)
        }
        localManifestFile.writeText(obj.toString(2), Charsets.UTF_8)
    }
}

fun formatBytesMb(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 100.0) String.format(Locale.US, "%.0f MB", mb)
    else String.format(Locale.US, "%.1f MB", mb)
}
