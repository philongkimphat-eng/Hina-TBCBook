package com.hina.tbcbook.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hina.tbcbook.core.anim.AnimDownloadProgress
import com.hina.tbcbook.core.anim.AnimManifest
import com.hina.tbcbook.core.anim.AnimPackManager
import com.hina.tbcbook.core.anim.BattleBackgroundManifest
import com.hina.tbcbook.core.anim.formatBytesMb
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@Composable
fun AnimDownloadScreen(
    packManager: AnimPackManager,
    onCompleted: () -> Unit,
    onSkip: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var isChecking by remember { mutableStateOf(true) }
    var isDownloading by remember { mutableStateOf(false) }
    var manifest by remember { mutableStateOf<AnimManifest?>(null) }
    var bgManifest by remember { mutableStateOf<BattleBackgroundManifest?>(null) }
    var bgDone by remember { mutableStateOf(packManager.hasBattleBackgroundPack()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf<AnimDownloadProgress?>(null) }
    val packDoneMap = remember { mutableStateMapOf<String, Boolean>() }

    fun loadManifest() {
        scope.launch {
            isChecking = true
            errorMsg = null

            val animDeferred = async { runCatching { packManager.fetchRemoteManifest() } }
            val bgDeferred = async { runCatching { packManager.fetchRemoteBgManifest() } }

            val animRes = animDeferred.await()
            val bgRes = bgDeferred.await()

            animRes.onSuccess { remote ->
                manifest = remote
                val local = packManager.loadLocalManifest()
                packDoneMap.clear()
                remote.packs.forEach { p ->
                    packDoneMap[p.id] = packManager.isPackUpToDate(p, local)
                }
            }

            bgRes.onSuccess { remoteBg ->
                bgManifest = remoteBg
                bgDone = packManager.isBgPackUpToDate(remoteBg)
            }.onFailure {
                bgDone = packManager.hasBattleBackgroundPack()
            }

            if (animRes.isFailure && bgRes.isFailure) {
                errorMsg = animRes.exceptionOrNull()?.message
                    ?: "Không thể kết nối máy chủ tải gói tài nguyên."
            }

            isChecking = false
        }
    }

    fun startDownloadAll() {
        val remoteAnim = manifest
        val remoteBg = bgManifest
        if (remoteAnim == null && remoteBg == null) return

        scope.launch {
            isDownloading = true
            errorMsg = null
            runCatching {
                if (remoteAnim != null) {
                    packManager.downloadMissingPacks(
                        remoteManifest = remoteAnim,
                        onPackStatusChanged = { id, done -> packDoneMap[id] = done },
                        onProgress = { p -> progress = p }
                    )
                }
                if (remoteBg != null && !bgDone) {
                    packManager.downloadBattleBackgroundPack(
                        remoteManifest = remoteBg,
                        onStatusChanged = { done -> bgDone = done },
                        onProgress = { p -> progress = p }
                    )
                }
            }.onSuccess {
                isDownloading = false
                progress = null
                onCompleted()
            }.onFailure { err ->
                isDownloading = false
                errorMsg = err.message ?: "Tải bị gián đoạn. Bấm thử lại để tải tiếp phần còn thiếu."
            }
        }
    }

    fun startDownloadBgOnly() {
        val remoteBg = bgManifest ?: return
        scope.launch {
            isDownloading = true
            errorMsg = null
            runCatching {
                packManager.downloadBattleBackgroundPack(
                    remoteManifest = remoteBg,
                    onStatusChanged = { done -> bgDone = done },
                    onProgress = { p -> progress = p }
                )
            }.onSuccess {
                isDownloading = false
                progress = null
            }.onFailure { err ->
                isDownloading = false
                errorMsg = err.message ?: "Tải gói Nền sân đấu thất bại."
            }
        }
    }

    LaunchedEffect(Unit) {
        loadManifest()
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Hina TBCBook — Quản lý Tài nguyên",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tải hoạt ảnh 30 FPS của Cat & Enemy cùng gói Nền sân đấu từ GitHub Releases để sử dụng offline hoàn toàn.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when {
                isChecking -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Text("Đang kiểm tra danh sách gói tài nguyên mới nhất...")
                        }
                    }
                }

                manifest != null || bgManifest != null -> {
                    val m = manifest
                    val missingAnimPacks = m?.packs?.filter { packDoneMap[it.id] != true }.orEmpty()
                    val missingAnimBytes = missingAnimPacks.sumOf { it.sizeBytes }
                    val missingBgBytes = if (bgManifest != null && !bgDone) bgManifest!!.zipSizeBytes else 0L
                    val totalMissingBytes = missingAnimBytes + missingBgBytes

                    val totalPackCount = (m?.packs?.size ?: 0) + (if (bgManifest != null) 1 else 0)
                    val missingPackCount = missingAnimPacks.size + (if (bgManifest != null && !bgDone) 1 else 0)

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Phiên bản dữ liệu: ${m?.version ?: bgManifest?.version ?: "Mới nhất"}",
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (missingPackCount == 0) {
                                    "Tất cả $totalPackCount gói tài nguyên đã đầy đủ."
                                } else {
                                    "Cần tải $missingPackCount/$totalPackCount gói • Dung lượng tải: ${formatBytesMb(totalMissingBytes)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            val p = progress
                            if (isDownloading && p != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                val overallPct = (p.overallBytesDone.toFloat() / p.overallBytesTotal.toFloat()).coerceIn(0f, 1f)
                                val packPct = (p.packBytesDone.toFloat() / p.packBytesTotal.toFloat()).coerceIn(0f, 1f)

                                Text(
                                    text = "Tổng tiến độ: ${(overallPct * 100).toInt()}% (${formatBytesMb(p.overallBytesDone)} / ${formatBytesMb(p.overallBytesTotal)})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                LinearProgressIndicator(
                                    progress = { overallPct },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Đang tải [${p.currentPackIndex}/${p.totalPacks}] ${p.currentPackLabel}: ${(packPct * 100).toInt()}% • ${formatBytesMb(p.speedBytesPerSec)}/s",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LinearProgressIndicator(
                                    progress = { packPct },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (bgManifest != null) {
                            item(key = AnimPackManager.BG_PACK_ID) {
                                val bg = bgManifest!!
                                val isActive = isDownloading && progress?.currentPackId == AnimPackManager.BG_PACK_ID
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Nền sân đấu (Battle Backgrounds)",
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Text(
                                                text = "${bg.totalBackgrounds} map (${bg.totalFiles} tệp) • ${formatBytesMb(bg.zipSizeBytes)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                            )
                                        }

                                        if (!bgDone && !isDownloading) {
                                            FilledTonalButton(
                                                onClick = { startDownloadBgOnly() },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                            ) {
                                                Text("Tải riêng")
                                            }
                                        } else {
                                            Text(
                                                text = when {
                                                    bgDone -> "Đã có"
                                                    isActive -> "Đang tải..."
                                                    else -> "Chờ tải"
                                                },
                                                fontWeight = FontWeight.Bold,
                                                color = when {
                                                    bgDone -> MaterialTheme.colorScheme.primary
                                                    isActive -> MaterialTheme.colorScheme.tertiary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (m != null) {
                            items(m.packs, key = { it.id }) { pack ->
                                val isDone = packDoneMap[pack.id] == true
                                val isActive = isDownloading && progress?.currentPackId == pack.id
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pack.label, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "${pack.fileCount} tệp • ${formatBytesMb(pack.sizeBytes)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = when {
                                                isDone -> "Đã có"
                                                isActive -> "Đang tải..."
                                                else -> "Chờ tải"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                isDone -> MaterialTheme.colorScheme.primary
                                                isActive -> MaterialTheme.colorScheme.tertiary
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg!!,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val m = manifest
                val animAllDone = m == null || m.packs.all { packDoneMap[it.id] == true }
                val everythingDone = animAllDone && (bgManifest == null || bgDone)

                when {
                    everythingDone && (m != null || bgManifest != null) -> {
                        Button(
                            onClick = onCompleted,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Vào giao diện chính")
                        }
                    }

                    m != null || bgManifest != null -> {
                        Button(
                            onClick = { startDownloadAll() },
                            enabled = !isDownloading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isDownloading) "Đang tải tài nguyên..." else "Tải tất cả gói còn thiếu")
                        }
                    }

                    !isChecking -> {
                        Button(
                            onClick = { loadManifest() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Kiểm tra lại kết nối")
                        }
                    }
                }

                OutlinedButton(
                    onClick = onSkip,
                    enabled = !isDownloading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Bỏ qua lúc này (Vào app trước, tải sau)")
                }
            }
        }
    }
}
