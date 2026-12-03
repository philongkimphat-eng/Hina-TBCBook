package com.hina.tbcbook

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hina.tbcbook.core.anim.AnimPackLoader
import com.hina.tbcbook.core.anim.AnimPackManager
import com.hina.tbcbook.core.parser.TbcTsvParser
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.AnimDownloadScreen
import com.hina.tbcbook.ui.lobby.LobbyMediaManager
import com.hina.tbcbook.ui.lobby.MainLobbyScreen
import com.hina.tbcbook.ui.lobby.SplashIntroScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private enum class AppStage {
    SPLASH,
    ANIM_DOWNLOAD,
    LOBBY
}

class MainActivity : ComponentActivity() {

    companion object {
        private const val CRASH_LOG_FILE = "last_crash.txt"

        @Volatile
        private var crashHandlerInstalled = false
    }

    private var lobbyMediaManager: LobbyMediaManager? = null
    private var isInLobby: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashLogger()

        val media = LobbyMediaManager(applicationContext)
        lobbyMediaManager = media

        val crashFile = File(filesDir, CRASH_LOG_FILE)
        val previousCrashLog = runCatching {
            if (crashFile.exists() && crashFile.length() > 0L) {
                crashFile.readText(Charsets.UTF_8)
            } else null
        }.getOrNull()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HinaTbcBookRoot(
                        lobbyMedia = media,
                        initialCrashLog = previousCrashLog,
                        onClearCrashLog = { runCatching { crashFile.delete() } },
                        onLobbyActiveChanged = { active -> isInLobby = active }
                    )
                }
            }
        }

        // Gọi chế độ toàn màn hình SAU setContent để tránh crash insetsController trên Android 11+
        window.decorView.post {
            runCatching { enableImmersiveFullscreen() }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            runCatching { enableImmersiveFullscreen() }
        }
    }

    override fun onPause() {
        super.onPause()
        runCatching { lobbyMediaManager?.pauseBgm() }
    }

    override fun onResume() {
        super.onResume()
        if (isInLobby) {
            runCatching { lobbyMediaManager?.resumeBgm() }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { lobbyMediaManager?.stopBgm() }
    }

    private fun installCrashLogger() {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                File(filesDir, CRASH_LOG_FILE).writeText(
                    "Thread: ${thread.name}\n\n${throwable.stackTraceToString()}",
                    Charsets.UTF_8
                )
            }
            prev?.uncaughtException(thread, throwable)
        }
    }

    @Suppress("DEPRECATION")
    private fun enableImmersiveFullscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
    }
}

@Composable
private fun HinaTbcBookRoot(
    lobbyMedia: LobbyMediaManager,
    initialCrashLog: String?,
    onClearCrashLog: () -> Unit,
    onLobbyActiveChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val animPackManager = remember { AnimPackManager(context) }

    var crashLog by remember { mutableStateOf(initialCrashLog) }
    var stage by remember { mutableStateOf(AppStage.SPLASH) }
    var catGroups by remember { mutableStateOf<List<CatGroup>>(emptyList()) }
    var animLoader by remember { mutableStateOf<AnimPackLoader?>(null) }
    var hasFullPacks by remember {
        mutableStateOf(runCatching { animPackManager.hasCompleteLocalPacks() }.getOrDefault(false))
    }
    var lobbyVisitTrigger by remember { mutableIntStateOf(0) }

    // Nạp dữ liệu an toàn trên IO rồi trả về Main thread để cập nhật state
    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) {
            val loadedCats = runCatching {
                fun readAsset(path: String): String =
                    context.assets.open(path).bufferedReader().use { it.readText() }

                TbcTsvParser.parseCatDatabase(
                    catTsv = readAsset("data/cat.tsv"),
                    catStatTsv = readAsset("data/catstat.tsv"),
                    tcatTsv = readAsset("data/tcat.tsv")
                )
            }.getOrDefault(emptyList())

            val loader = runCatching { AnimPackLoader(context) }.getOrNull()
            val complete = runCatching { animPackManager.hasCompleteLocalPacks() }.getOrDefault(false)
            Triple(loadedCats, loader, complete)
        }
        catGroups = result.first
        animLoader = result.second
        hasFullPacks = result.third
    }

    LaunchedEffect(stage, crashLog) {
        val active = crashLog == null && stage == AppStage.LOBBY
        onLobbyActiveChanged(active)
        if (!active) {
            runCatching { lobbyMedia.pauseBgm() }
        }
    }

    val activeLog = crashLog
    if (activeLog != null) {
        CrashLogScreen(
            logText = activeLog,
            onContinue = {
                onClearCrashLog()
                crashLog = null
            }
        )
        return
    }

    when (stage) {
        AppStage.SPLASH -> {
            SplashIntroScreen(
                onFinished = {
                    val complete = runCatching { animPackManager.hasCompleteLocalPacks() }.getOrDefault(false)
                    hasFullPacks = complete
                    if (complete) {
                        lobbyVisitTrigger++
                        stage = AppStage.LOBBY
                    } else {
                        stage = AppStage.ANIM_DOWNLOAD
                    }
                }
            )
        }

        AppStage.ANIM_DOWNLOAD -> {
            AnimDownloadScreen(
                packManager = animPackManager,
                onCompleted = {
                    runCatching { animLoader?.reload() }
                    hasFullPacks = runCatching { animPackManager.hasCompleteLocalPacks() }.getOrDefault(false)
                    lobbyVisitTrigger++
                    stage = AppStage.LOBBY
                },
                onSkip = {
                    lobbyVisitTrigger++
                    stage = AppStage.LOBBY
                }
            )
        }

        AppStage.LOBBY -> {
            MainLobbyScreen(
                catGroups = catGroups,
                animLoader = animLoader,
                lobbyMedia = lobbyMedia,
                hasFullAnimPacks = hasFullPacks,
                visitTrigger = lobbyVisitTrigger,
                onOpenDownloads = {
                    stage = AppStage.ANIM_DOWNLOAD
                }
            )
        }
    }
}

@Composable
private fun CrashLogScreen(
    logText: String,
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Phát hiện lỗi crash ở lần mở trước",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFF6E6E)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("HinaTBCBookCrash", logText))
                    copied = true
                }
            ) {
                Text(if (copied) "Đã copy lỗi!" else "Copy toàn bộ lỗi")
            }
            OutlinedButton(onClick = onContinue) {
                Text("Xóa log & Thử vào app")
            }
        }
        Surface(
            color = Color(0xFF141720),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Text(
                text = logText,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = Color(0xFFFFCDD2),
                modifier = Modifier
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState())
            )
        }
    }
}
