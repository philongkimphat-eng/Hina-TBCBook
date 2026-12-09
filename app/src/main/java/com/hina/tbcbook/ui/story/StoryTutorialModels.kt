package com.hina.tbcbook.ui.story

const val TUTORIAL_GUIDE_CAT_ID = 89

enum class TutorialStep {
    // Bước 1: Mở map & Bahamut 3s -> Unit 089 đi từ phải vào -> Chatbox hướng dẫn di chuyển 15s
    STEP_1_INTRO_DELAY,
    STEP_1_UNIT089_ENTER,
    STEP_1_MOVE_PRACTICE,

    // Bước 2: Hiện 1 Doge ngoài range 450 -> Camera lia sang 3s rồi về -> Unit 089 thoại -> Đánh Doge -> Delay 3s
    STEP_2_CAMERA_TO_DOGE,
    STEP_2_CAMERA_RETURN,
    STEP_2_DIALOGUE,
    STEP_2_FIGHT_DOGE,
    STEP_2_POST_KILL_DELAY,

    // Bước 3: Hiện 3 Doge -> Camera lia con giữa 2s rồi về -> Thoại + Sound + Mở 5 slot & 400 Cost -> Mũi tên chỉ Slot 3 (Axe Cat) -> Gọi Axe Cat đánh 3 Doge -> Axe Cat đột tử & khóa slot -> Thoại giải thích Cost -> Idle 5s
    STEP_3_CAMERA_TO_3_DOGES,
    STEP_3_CAMERA_RETURN,
    STEP_3_DIALOGUE,
    STEP_3_SUMMON_AXE_CAT,
    STEP_3_FIGHT_3_DOGES,
    STEP_3_AXE_SUDDEN_DEATH_BEAT,
    STEP_3_AXE_DEATH_DIALOGUE,
    STEP_3_IDLE_5S,

    // Bước 4: Rơi NP -> Thoại -> Nhặt NP -> Hiện Book Đỏ + Mũi tên -> Nâng cấp 1 đồng minh -> Thoát tự động 3s thấy cooldown -> Thoại + Sound giật mình -> Unit 089 rời đi -> Trận đấu thật vs Hippoe
    STEP_4_NP_DROP_DIALOGUE,
    STEP_4_COLLECT_NP,
    STEP_4_CLICK_RED_BOOK,
    STEP_4_UPGRADE_IN_RED_BOOK,
    STEP_4_RED_BOOK_COOLDOWN_3S,
    STEP_4_EXPLANATION_DIALOGUE,
    STEP_4_UNIT089_EXIT,

    // Giai đoạn chiến đấu chính thức chống lại Hippoe (đầy đủ HUD)
    TUTORIAL_REAL_BATTLE,

    // Bước 5: Sau khi WIN & nhấn XÁC NHẬN -> Màn hình đen + Textbox nhân vật "????" -> 5s im lặng -> Sound cuối -> Cửa kéo đóng lại
    STEP_5_OUTRO_VN_TEXTBOX,
    STEP_5_BLACK_WAIT_5S,
    STEP_5_END_SFX_AND_DOOR,
    COMPLETED
}

enum class TutorialChatAction {
    NONE,
    GRANT_SLOTS_AND_400_COST,
    TRIGGER_UNIT089_ALERT_SHIVER
}

data class TutorialChatBoxPage(
    val segments: List<String>,
    val actionOnEnter: TutorialChatAction = TutorialChatAction.NONE
)

data class TutorialRuntimeState(
    val step: TutorialStep = TutorialStep.STEP_1_INTRO_DELAY,
    val stepTimerSec: Float = 0f,

    // Nhân vật hướng dẫn Unit 089 trên sân đấu
    val guideVisible: Boolean = false,
    val guideWorldX: Float = 0f,
    val guideFacingRight: Boolean = false,
    val guideWalking: Boolean = false,
    val guideAnimFrame: Float = 0f,
    val guideShiverNonce: Int = 0,

    // Hiệu ứng tối mờ nền khi Unit 089 nói chuyện
    val dimScreenActive: Boolean = false,

    // Trạng thái Chatbox của Unit 089
    val isChatboxVisible: Boolean = false,
    val chatPages: List<TutorialChatBoxPage> = emptyList(),
    val chatPageIndex: Int = 0,
    val chatSegmentIndex: Int = 0,
    val revealedCharsInSegment: Int = 0,
    val dismissChatOnMove: Boolean = false,

    // Trạng thái Textbox Visual Novel của nhân vật "????" ở Bước 5
    val isOutroTextboxVisible: Boolean = false,
    val outroPageIndex: Int = 0,
    val outroSegmentIndex: Int = 0,
    val outroRevealedChars: Int = 0,

    // Trạng thái cửa kéo đóng lại ở cuối Bước 5 hoặc khi bấm SKIP
    val isClosingDoorActive: Boolean = false,
    val isSkipped: Boolean = false
) {
    val currentChatPage: TutorialChatBoxPage?
        get() = chatPages.getOrNull(chatPageIndex)

    val currentChatSegmentText: String
        get() = currentChatPage?.segments?.getOrNull(chatSegmentIndex).orEmpty()

    val isCurrentChatSegmentTyping: Boolean
        get() = revealedCharsInSegment < currentChatSegmentText.length

    val canPlayerMove: Boolean
        get() = when (step) {
            TutorialStep.STEP_1_MOVE_PRACTICE,
            TutorialStep.STEP_2_FIGHT_DOGE,
            TutorialStep.STEP_3_SUMMON_AXE_CAT,
            TutorialStep.STEP_3_FIGHT_3_DOGES,
            TutorialStep.STEP_3_IDLE_5S,
            TutorialStep.STEP_4_COLLECT_NP,
            TutorialStep.STEP_4_RED_BOOK_COOLDOWN_3S,
            TutorialStep.TUTORIAL_REAL_BATTLE -> !isChatboxVisible && !dimScreenActive
            else -> false
        }

    val showTopHudBars: Boolean
        get() = step == TutorialStep.TUTORIAL_REAL_BATTLE

    val showBottomCatSlots: Boolean
        get() = when (step) {
            TutorialStep.STEP_3_DIALOGUE -> chatPageIndex >= 1
            TutorialStep.STEP_3_SUMMON_AXE_CAT,
            TutorialStep.STEP_3_FIGHT_3_DOGES,
            TutorialStep.STEP_3_AXE_SUDDEN_DEATH_BEAT,
            TutorialStep.STEP_3_AXE_DEATH_DIALOGUE,
            TutorialStep.STEP_3_IDLE_5S,
            TutorialStep.STEP_4_NP_DROP_DIALOGUE,
            TutorialStep.STEP_4_COLLECT_NP,
            TutorialStep.STEP_4_CLICK_RED_BOOK,
            TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK,
            TutorialStep.STEP_4_RED_BOOK_COOLDOWN_3S,
            TutorialStep.STEP_4_EXPLANATION_DIALOGUE,
            TutorialStep.STEP_4_UNIT089_EXIT,
            TutorialStep.TUTORIAL_REAL_BATTLE -> true
            else -> false
        }

    val showBlueBook: Boolean
        get() = step == TutorialStep.TUTORIAL_REAL_BATTLE

    val showRedBook: Boolean
        get() = when (step) {
            TutorialStep.STEP_4_CLICK_RED_BOOK,
            TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK,
            TutorialStep.STEP_4_RED_BOOK_COOLDOWN_3S,
            TutorialStep.STEP_4_EXPLANATION_DIALOGUE,
            TutorialStep.STEP_4_UNIT089_EXIT,
            TutorialStep.TUTORIAL_REAL_BATTLE -> true
            else -> false
        }

    val isCostRegenActive: Boolean
        get() = when (step) {
            TutorialStep.STEP_3_IDLE_5S,
            TutorialStep.STEP_4_NP_DROP_DIALOGUE,
            TutorialStep.STEP_4_COLLECT_NP,
            TutorialStep.STEP_4_CLICK_RED_BOOK,
            TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK,
            TutorialStep.STEP_4_RED_BOOK_COOLDOWN_3S,
            TutorialStep.STEP_4_EXPLANATION_DIALOGUE,
            TutorialStep.STEP_4_UNIT089_EXIT,
            TutorialStep.TUTORIAL_REAL_BATTLE -> true
            else -> false
        }

    val showSlot3Arrow: Boolean
        get() = step == TutorialStep.STEP_3_SUMMON_AXE_CAT && !isChatboxVisible

    val showRedBookArrow: Boolean
        get() = step == TutorialStep.STEP_4_CLICK_RED_BOOK && !isChatboxVisible

    val isOnlySlot3Summonable: Boolean
        get() = step == TutorialStep.STEP_3_SUMMON_AXE_CAT

    val areAllSlotsDeadLocked: Boolean
        get() = when (step) {
            TutorialStep.STEP_3_FIGHT_3_DOGES,
            TutorialStep.STEP_3_AXE_SUDDEN_DEATH_BEAT,
            TutorialStep.STEP_3_AXE_DEATH_DIALOGUE,
            TutorialStep.STEP_3_IDLE_5S,
            TutorialStep.STEP_4_NP_DROP_DIALOGUE,
            TutorialStep.STEP_4_COLLECT_NP,
            TutorialStep.STEP_4_CLICK_RED_BOOK,
            TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK,
            TutorialStep.STEP_4_RED_BOOK_COOLDOWN_3S,
            TutorialStep.STEP_4_EXPLANATION_DIALOGUE,
            TutorialStep.STEP_4_UNIT089_EXIT -> true
            else -> false
        }

    val showSkipButton: Boolean
        get() = step != TutorialStep.COMPLETED &&
            !isClosingDoorActive &&
            step != TutorialStep.STEP_5_BLACK_WAIT_5S &&
            step != TutorialStep.STEP_5_END_SFX_AND_DOOR
}

object StoryTutorialScript {

    fun formatUsername(raw: String, username: String): String {
        return raw
            .replace("{ username }", username, ignoreCase = true)
            .replace("{username}", username, ignoreCase = true)
            .replace("<username>", username, ignoreCase = true)
    }

    fun step1MovementPages(username: String): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                formatUsername(
                    "Này { username }, hãy chạm vào màn hình điện thoại bên phải hoặc bên trái để di chuyển nhé!",
                    username
                )
            )
        )
    )

    fun step2DogeIntroPages(username: String): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                formatUsername(
                    "Tôi vừa gọi ra kẻ thù, đây chính xác là kẻ thù trở về sau của bạn đó, { username }!",
                    username
                )
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Tôi muốn kiểm tra xem... ",
                "bạn còn bản lĩnh như năm xưa không?"
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Hãy tiến lại gần nó, đừng gần quá kẻo bị đánh đấy... ",
                "hihi."
            )
        )
    )

    fun step3PowerGrantPages(): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                "Woah! Bạn vẫn còn một chút bản lĩnh đó! ",
                "Tôi sẽ trao cho bạn quyền năng mà bạn đáng lẽ ra nên có nhé?"
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Đã xong! Hãy gọi thử một đồng minh để hỗ trợ bạn nhé!"
            ),
            actionOnEnter = TutorialChatAction.GRANT_SLOTS_AND_400_COST
        )
    )

    fun step3CostRulePages(username: String): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                formatUsername(
                    "Nhưng cái gì cũng có giá của nó nhé, { username }... tất nhiên tôi sẽ cho bạn cost vĩnh viễn rồi, nhưng tôi chỉ có thể rót cost cho bạn liên tục chứ không cho một cục được hihi.",
                    username
                )
            )
        )
    )

    fun step4NpIntroPages(): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                "Bạn thấy gì chứ...? ",
                "Và chỉ có một mình bạn thấy nó mà thôi."
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Hãy nhặt nó đi, rất có ích cho đồng minh của bạn đấy!"
            )
        )
    )

    fun step4RedBookAndExitPages(username: String): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                "NP chỉ là ý chí vô hình mà chỉ bạn có thể thấy, nó chỉ có tác dụng trong một thời gian nhất định."
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                formatUsername("Nhưng hãy yên tâm nhé, { username }. ", username),
                "Nó sẽ luôn có đủ thời gian để bạn hoàn thành bất kì trận đấu nào!"
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Quyền năng ấy khi sử dụng sẽ tiêu hao rất lớn! ",
                "Thế nên bạn không nên lạm dụng nó quá mức, ",
                "hãy chờ ít nhất 15 giây hẳn sử dụng lại nhé!"
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Ôi chết! ",
                "Tự nhiên có việc bận ngang. ",
                "Tôi đi giải quyết một chút nhé! ",
                "Tôi sẽ thả vài kẻ thù để kiểm tra bạn một chút!"
            ),
            actionOnEnter = TutorialChatAction.TRIGGER_UNIT089_ALERT_SHIVER
        )
    )

    fun step5OutroPages(username: String): List<List<String>> = listOf(
        listOf(
            formatUsername("Bạn đã làm rất tốt rồi, { username }. ", username),
            "Nhưng vì bạn đã tỉnh giấc quá sớm, tôi cần đưa nó quay về quỹ đạo chính..."
        ),
        listOf(
            "Phiền bạn ngủ thêm một chút nữa nhé... ",
            "Chúng ta sẽ gặp lại nhau thôi..."
        )
    )
}
