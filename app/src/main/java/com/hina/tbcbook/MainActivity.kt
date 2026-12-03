package com.hina.tbcbook

import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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

private enum class AppStage {
    SPLASH,
    ANIM_DOWNLOAD,
    LOBBY
}

class MainActivity : ComponentActivity() {

    private lateinit var lobbyMediaManager: LobbyMediaManager
    private var isInLobby: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lobbyMediaManager = LobbyMediaManager(applicationContext)
        enableImmersiveFullscreen()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HinaTbcBookRoot(
                        lobbyMedia = lobbyMediaManager,
                        onLobbyActiveChanged = { active -> isInLobby = active }
                    )
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enableImmersiveFullscreen()
    }

    override fun onPause() {
        super.onPause()
        lobbyMediaManager.pauseBgm()
    }

    override fun onResume() {
        super.onResume()
        if (isInLobby) {
            lobbyMediaManager.resumeBgm()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        lobbyMediaManager.stopBgm()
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
    onLobbyActiveChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val animPackManager = remember { AnimPackManager(context) }

    var stage by remember { mutableStateOf(AppStage.SPLASH) }
    var catGroups by remember { mutableStateOf<List<CatGroup>>(emptyList()) }
    var animLoader by remember { mutableStateOf<AnimPackLoader?>(null) }
    var hasFullPacks by remember { mutableStateOf(animPackManager.hasCompleteLocalPacks()) }
    var lobbyVisitTrigger by remember { mutableIntStateOf(0) }

    // Nạp sẵn danh sách Cat & bộ đọc Animation ngay trong lúc đang chiếu Splash 4 giây
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val loadedCats = runCatching {
                fun readAsset(path: String): String =
                    context.assets.open(path).bufferedReader().use { it.readText() }

                TbcTsvParser.parseCatDatabase(
                    catTsv = readAsset("data/cat.tsv"),
                    catStatTsv = readAsset("data/catstat.tsv"),
                    tcatTsv = readAsset("data/tcat.tsv")
                )
            }.getOrDefault(emptyList())

            val loader = AnimPackLoader(context)
            catGroups = loadedCats
            animLoader = loader
            hasFullPacks = animPackManager.hasCompleteLocalPacks()
        }
    }

    LaunchedEffect(stage) {
        val active = stage == AppStage.LOBBY
        onLobbyActiveChanged(active)
        if (!active) {
            lobbyMedia.pauseBgm()
        }
    }

    when (stage) {
        AppStage.SPLASH -> {
            SplashIntroScreen(
                onFinished = {
                    val complete = animPackManager.hasCompleteLocalPacks()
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
                    animLoader?.reload()
                    hasFullPacks = animPackManager.hasCompleteLocalPacks()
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
