package com.hina.tbcbook.ui.formation

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.hina.tbcbook.MainActivity
import com.hina.tbcbook.core.stats.CatGroup
import com.hina.tbcbook.ui.story.StoryUnitStatsResolver

/**
 * Receiver chạy nền đúng mốc reset 4 tiếng của ??? Shop:
 * Tự xoay vòng 10 unit mới và bắn thông báo điện thoại nếu xuất hiện Uber Rare hoặc Legend Rare.
 */
class ShopResetAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val repository = FormationRepository(appContext)
        val nowMillis = System.currentTimeMillis()
        val snapshot = repository.loadSnapshot(nowMillis = nowMillis)

        val highOffers = snapshot.shopOffers.filter {
            it.rarity.isHighRarityAlert && !it.purchased
        }
        if (highOffers.isNotEmpty() &&
            repository.shouldFireHighRarityNotificationForReset(snapshot.shopNextResetEpochMs)
        ) {
            MysteryShopNotificationHelper.showHighRarityNotification(
                context = appContext,
                highlightOffers = highOffers,
                catGroups = emptyList()
            )
            repository.markHighRarityNotificationSent(snapshot.shopNextResetEpochMs)
        }

        MysteryShopNotificationHelper.scheduleNextShopResetAlarm(
            context = appContext,
            triggerAtMillis = snapshot.shopNextResetEpochMs
        )
    }
}

object MysteryShopNotificationHelper {
    private const val CHANNEL_ID = "hina_tbc_mystery_shop_rare_channel"
    private const val CHANNEL_NAME = "??? Shop • Hàng Cực Hiếm"
    private const val NOTIFICATION_ID = 8902
    private const val ALARM_REQUEST_CODE = 8904

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Thông báo khi ??? Shop của Nina xuất hiện Uber Rare hoặc Legend Rare"
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleNextShopResetAlarm(context: Context, triggerAtMillis: Long) {
        if (triggerAtMillis <= 0L) return
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return

        val intent = Intent(appContext, ShopResetAlarmReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            intent,
            flags
        )

        val safeTrigger = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 5_000L)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    safeTrigger,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    safeTrigger,
                    pendingIntent
                )
            }
        }
    }

    fun showHighRarityNotification(
        context: Context,
        highlightOffers: List<ShopOfferItem>,
        catGroups: List<CatGroup>
    ) {
        if (highlightOffers.isEmpty()) return
        val appContext = context.applicationContext
        if (!hasNotificationPermission(appContext)) return

        ensureNotificationChannel(appContext)
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val hasLegend = highlightOffers.any { it.rarity == ShopUnitRarity.LEGEND_RARE }
        val title = if (hasLegend) {
            "✨ LEGEND RARE xuất hiện tại ??? Shop!"
        } else {
            "🔥 UBER RARE xuất hiện tại ??? Shop!"
        }

        val unitNames = highlightOffers.joinToString(", ") { offer ->
            val name = StoryUnitStatsResolver
                .resolveCatLevel1Stats(catGroups, offer.catId, 0)
                .displayName
            "$name (${offer.rarity.displayLabel})"
        }
        val body = "Quầy Nina vừa lên kệ hàng cực hiếm: $unitNames. Vào chiêu mộ ngay!"

        val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            openAppIntent,
            contentFlags
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    fun syncAndNotifyIfNeeded(
        context: Context,
        repository: FormationRepository,
        snapshot: PlayerFormationSnapshot,
        catGroups: List<CatGroup>
    ) {
        val appContext = context.applicationContext
        scheduleNextShopResetAlarm(appContext, snapshot.shopNextResetEpochMs)

        val highOffers = snapshot.shopOffers.filter {
            it.rarity.isHighRarityAlert && !it.purchased
        }
        if (highOffers.isNotEmpty() &&
            repository.shouldFireHighRarityNotificationForReset(snapshot.shopNextResetEpochMs)
        ) {
            showHighRarityNotification(appContext, highOffers, catGroups)
            repository.markHighRarityNotificationSent(snapshot.shopNextResetEpochMs)
        }
    }
}

/**
 * Gắn trong FormationScreen (hoặc MainActivity) để tự động:
 * 1. Xin quyền thông báo trên Android 13+.
 * 2. Đặt lịch hẹn giờ 4 tiếng nền & bắn thông báo ngay nếu lô hiện tại có Uber/Legend Rare.
 */
@Composable
fun BindMysteryShopNotifications(
    repository: FormationRepository,
    snapshot: PlayerFormationSnapshot,
    catGroups: List<CatGroup>
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            MysteryShopNotificationHelper.syncAndNotifyIfNeeded(
                context = context,
                repository = repository,
                snapshot = snapshot,
                catGroups = catGroups
            )
        }
    }

    LaunchedEffect(snapshot.shopNextResetEpochMs, snapshot.shopOffers) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !MysteryShopNotificationHelper.hasNotificationPermission(context)
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            MysteryShopNotificationHelper.syncAndNotifyIfNeeded(
                context = context,
                repository = repository,
                snapshot = snapshot,
                catGroups = catGroups
            )
        }
    }
}
