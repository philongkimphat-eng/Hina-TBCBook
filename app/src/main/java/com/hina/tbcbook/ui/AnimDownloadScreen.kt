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
import com.hina.tbcbook.core.anim.formatBytesMb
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
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf<AnimDownloadProgress?>(null) }
    val packDoneMap = remember { mutableStateMapOf<String, Boolean>() }

    fun loadManifest() {
        scope.launch {
            isChecking = true
            errorMsg = null
            runCatching {
                packManager.fetchRemoteManifest()
            }.onSuccess { remote ->
                manifest = remote
                val local = packManager.loadLocalManifest()
                packDoneMap.clear()
                remote.packs.forEach { p ->
                    packDoneMap[p.id] = packManager.isPackUpToDate(p, local)
                }
                isChecking = false
            }.onFailure { err ->
                errorMsg = err.message ?: "Không thể kết nối máy chủ tải gói Animation."
                isChecking = false
            }
        }
    }

    fun startDownload() {
        val remote = manifest ?: return
        scope.launch {
            isDownloading = true
            errorMsg = null
            runCatching {
                packManager.downloadMissingPacks(
                    remoteManifest = remote,
                    onPackStatusChanged = { id, done -> packDoneMap[id] = done },
                    onProgress = { p -> progress = p }
                )
            }.onSuccess {
                isDownloading = false
                onCompleted()
            }.onFailure { err ->
                isDownloading = false
                errorMsg = err.message ?: "Tải bị gián đoạn. Bấm thử lại để tải tiếp phần còn thiếu."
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
                text = "Hina TBCBook — Tải tài nguyên Animation",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tải trọn bộ hoạt ảnh 30 FPS của toàn bộ Cat & Enemy từ GitHub Releases. Các gói đã tải sẽ được lưu đệm để dùng offline hoàn toàn.",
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
                            Text("Đang kiểm tra danh sách gói Animation mới nhất...")
                        }
                    }
                }

                manifest != null -> {
                    val m = manifest!!
                    val missingPacks = m.packs.filter { packDoneMap[it.id] != true }
                    val missingBytes = missingPacks.sumOf { it.sizeBytes }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Phiên bản gói: ${m.version}",
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (missingPacks.isEmpty()) {
                                    "Tất cả ${m.packs.size} gói đã đầy đủ (${formatBytesMb(m.totalBytes)})."
                                } else {
                                    "Cần tải ${missingPacks.size}/${m.packs.size} gói • Dung lượng tải: ${formatBytesMb(missingBytes)}"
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
                val allDone = m != null && m.packs.all { packDoneMap[it.id] == true }

                when {
                    allDone -> {
                        Button(
                            onClick = onCompleted,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Vào giao diện chính")
                        }
                    }

                    m != null -> {
                        Button(
                            onClick = { startDownload() },
                            enabled = !isDownloading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isDownloading) "Đang tải gói Animation..." else "Tải Full Animation ngay")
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
                    Text("Bỏ qua lúc này (Vào app trước, tải sau trong Cài đặt)")
                }
            }
        }
    }
}
