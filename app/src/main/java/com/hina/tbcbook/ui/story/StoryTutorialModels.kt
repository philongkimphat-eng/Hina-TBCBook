package com.hina.tbcbook.ui.story

import androidx.compose.runtime.Immutable

const val TUTORIAL_STAGE_NUMBER = 0
const val TUTORIAL_GUIDE_CAT_ID = 89
const val TUTORIAL_GUIDE_FORM_INDEX = 1 // Form 2 (0-indexed: 0 = Form 1, 1 = Form 2)
const val TUTORIAL_GUIDE_DISPLAY_NAME = "???"

enum class TutorialStep {
    STEP_1_INTRO_DELAY,            // 3s đầu trận chỉ hiện map + nhân vật, ẩn toàn bộ nút
    STEP_1_UNIT089_ENTER,          // Màn tối đi, ??? (Unit 089 Form 2) từ phải đi ra
    STEP_1_MOVE_PRACTICE,          // Chat hướng dẫn di chuyển; chạm trái/phải tắt chat & dim; tồn tại 15s
    STEP_2_CAMERA_TO_DOGE,         // 1 Doge xuất hiện ngoài range 450, đứng yên, camera lia tới 3s
    STEP_2_CAMERA_RETURN,          // Camera quay về người chơi
    STEP_2_DIALOGUE,               // Màn tối mờ + ??? xuất hiện thoại 3 khung
    STEP_2_FIGHT_DOGE,             // Quay lại gameplay, người chơi tiến tới hạ 1 Doge
    STEP_2_POST_KILL_DELAY,        // Delay 3s sau khi giết Doge
    STEP_3_CAMERA_TO_3_DOGES,      // 3 Doge đứng yên xuất hiện, camera lia vào con giữa 2s
    STEP_3_CAMERA_RETURN,          // Camera quay về người chơi
    STEP_3_DIALOGUE,               // Màn tối mờ + ??? trao quyền năng (mở 5 slot tối màu + nút Base + Cost 400/1500)
    STEP_3_PLACE_BASE,             // Mũi tên chỉ nút Base cạnh phải giữa màn hình -> nhấn giữ vùng sáng để đặt Base
    STEP_3_BASE_PLACED_DIALOGUE,   // ??? giải thích cọc triệu hồi Base sau khi đặt xong
    STEP_3_SUMMON_AXE_CAT,         // Mũi tên chỉ Slot 3 (Axe Cat), slot khác là nút chết
    STEP_3_FIGHT_3_DOGES,          // Gọi Axe Cat từ Base -> 3 Doge tiến lên; hạ xong Axe Cat đột tử & khóa 5 slot
    STEP_3_AXE_SUDDEN_DEATH_BEAT,  // Nhịp dừng ngắn sau khi Axe Cat đột tử
    STEP_3_AXE_DEATH_DIALOGUE,     // Màn tối mờ + ??? giải thích cơ chế rót Cost + độ bền Base & Shop
    STEP_3_IDLE_5S,                // Quay lại gameplay, idle 5s
    STEP_4_NP_DROP_DIALOGUE,       // NP rơi phía trước + màn tối mờ + ??? thoại 2 khung
    STEP_4_COLLECT_NP,             // Quay lại gameplay, người chơi di chuyển tới nhặt NP
    STEP_4_CLICK_RED_BOOK,         // Sách Đỏ hiện ra kèm mũi tên chỉ vào
    STEP_4_UPGRADE_IN_RED_BOOK,    // Mở giao diện nâng cấp; nâng bất kỳ đồng minh nào sẽ tự thoát
    STEP_4_RED_BOOK_COOLDOWN_3S,   // Thoát ra ngoài 3s để quan sát Sách Đỏ hồi cooldown
    STEP_4_EXPLANATION_DIALOGUE,   // Màn tối mờ + ??? giải thích NP & 15s cooldown + SFX giật mình có việc bận
    STEP_4_UNIT089_EXIT,           // ??? quay phải rời đi khuất hẳn khỏi màn hình
    TUTORIAL_REAL_BATTLE,          // Hiện toàn bộ giao diện & trận đấu đánh Hippoe bắt đầu
    STEP_5_OUTRO_VN_TEXTBOX,       // Sau khi WIN & nhận Eva 02: màn đen + textbox VN của nhân vật "????"
    STEP_5_BLACK_WAIT_5S,          // Textbox biến mất, màn hình đen tĩnh 5s
    STEP_5_END_SFX_AND_DOOR,       // Phát SFX cuối -> phát xong thì cửa kéo đóng lại & kết thúc tutorial
    COMPLETED
}

enum class TutorialChatAction {
    NONE,
    GRANT_SLOTS_AND_400_COST,
    TRIGGER_UNIT089_ALERT_SHIVER
}

@Immutable
data class TutorialChatBoxPage(
    val segments: List<String>,
    val actionOnEnter: TutorialChatAction = TutorialChatAction.NONE
)

@Immutable
data class TutorialRuntimeState(
    val step: TutorialStep = TutorialStep.STEP_1_INTRO_DELAY,
    val stepTimerSec: Float = 0f,
    val isSkipped: Boolean = false,
    val dimScreenActive: Boolean = false,
    val guideVisible: Boolean = false,
    val guideWorldX: Float = 0f,
    val guideFacingRight: Boolean = false,
    val guideWalking: Boolean = false,
    val guideAnimFrame: Float = 0f,
    val guideShiverNonce: Int = 0,
    val isChatboxVisible: Boolean = false,
    val chatPages: List<TutorialChatBoxPage> = emptyList(),
    val chatPageIndex: Int = 0,
    val chatSegmentIndex: Int = 0,
    val revealedCharsInSegment: Int = 0,
    val dismissChatOnMove: Boolean = false,
    val isOutroTextboxVisible: Boolean = false,
    val outroPageIndex: Int = 0,
    val outroSegmentIndex: Int = 0,
    val outroRevealedChars: Int = 0,
    val isClosingDoorActive: Boolean = false
) {
    val currentChatPage: TutorialChatBoxPage?
        get() = chatPages.getOrNull(chatPageIndex)

    val currentChatSegmentText: String
        get() = currentChatPage?.segments?.getOrNull(chatSegmentIndex).orEmpty()

    val isCurrentChatSegmentTyping: Boolean
        get() = revealedCharsInSegment < currentChatSegmentText.length

    val canPlayerMove: Boolean
        get() = when (step) {
            TutorialStep.STEP_1_INTRO_DELAY,
            TutorialStep.STEP_1_UNIT089_ENTER,
            TutorialStep.STEP_2_CAMERA_TO_DOGE,
            TutorialStep.STEP_2_CAMERA_RETURN,
            TutorialStep.STEP_2_DIALOGUE,
            TutorialStep.STEP_3_CAMERA_TO_3_DOGES,
            TutorialStep.STEP_3_CAMERA_RETURN,
            TutorialStep.STEP_3_DIALOGUE,
            TutorialStep.STEP_3_PLACE_BASE,
            TutorialStep.STEP_3_BASE_PLACED_DIALOGUE,
            TutorialStep.STEP_3_SUMMON_AXE_CAT,
            TutorialStep.STEP_3_AXE_SUDDEN_DEATH_BEAT,
            TutorialStep.STEP_3_AXE_DEATH_DIALOGUE,
            TutorialStep.STEP_4_NP_DROP_DIALOGUE,
            TutorialStep.STEP_4_CLICK_RED_BOOK,
            TutorialStep.STEP_4_UPGRADE_IN_RED_BOOK,
            TutorialStep.STEP_4_RED_BOOK_COOLDOWN_3S,
            TutorialStep.STEP_4_EXPLANATION_DIALOGUE,
            TutorialStep.STEP_4_UNIT089_EXIT,
            TutorialStep.STEP_5_OUTRO_VN_TEXTBOX,
            TutorialStep.STEP_5_BLACK_WAIT_5S,
            TutorialStep.STEP_5_END_SFX_AND_DOOR,
            TutorialStep.COMPLETED -> false

            TutorialStep.STEP_1_MOVE_PRACTICE,
            TutorialStep.STEP_2_FIGHT_DOGE,
            TutorialStep.STEP_2_POST_KILL_DELAY,
            TutorialStep.STEP_3_FIGHT_3_DOGES,
            TutorialStep.STEP_3_IDLE_5S,
            TutorialStep.STEP_4_COLLECT_NP,
            TutorialStep.TUTORIAL_REAL_BATTLE -> true
        }

    val showTopHudBars: Boolean
        get() = step == TutorialStep.TUTORIAL_REAL_BATTLE

    val showCostCounter: Boolean
        get() = when (step) {
            TutorialStep.STEP_3_DIALOGUE -> chatPageIndex >= 1
            TutorialStep.STEP_3_PLACE_BASE,
            TutorialStep.STEP_3_BASE_PLACED_DIALOGUE,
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

    val showBottomCatSlots: Boolean
        get() = showCostCounter

    val showBaseButton: Boolean
        get() = showCostCounter

    val showBaseButtonArrow: Boolean
        get() = step == TutorialStep.STEP_3_PLACE_BASE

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

    val showBlueBook: Boolean
        get() = step == TutorialStep.TUTORIAL_REAL_BATTLE

    val isCostRegenActive: Boolean
        get() = step == TutorialStep.TUTORIAL_REAL_BATTLE

    val isOnlySlot3Summonable: Boolean
        get() = step == TutorialStep.STEP_3_SUMMON_AXE_CAT

    val areAllSlotsDeadLocked: Boolean
        get() = showBottomCatSlots &&
            step != TutorialStep.STEP_3_SUMMON_AXE_CAT &&
            step != TutorialStep.TUTORIAL_REAL_BATTLE

    val showSlot3Arrow: Boolean
        get() = step == TutorialStep.STEP_3_SUMMON_AXE_CAT

    val showRedBookArrow: Boolean
        get() = step == TutorialStep.STEP_4_CLICK_RED_BOOK

    val isSkipButtonVisible: Boolean
        get() = !isSkipped &&
            !isClosingDoorActive &&
            step != TutorialStep.TUTORIAL_REAL_BATTLE &&
            step != TutorialStep.STEP_5_OUTRO_VN_TEXTBOX &&
            step != TutorialStep.STEP_5_BLACK_WAIT_5S &&
            step != TutorialStep.STEP_5_END_SFX_AND_DOOR &&
            step != TutorialStep.COMPLETED
}

object StoryTutorialScript {

    fun step1MovementPages(username: String): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                "Này $username, hãy chạm vào màn hình điện thoại bên phải hoặc bên trái để di chuyển nhé!"
            )
        )
    )

    fun step2DogeIntroPages(username: String): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                "Tôi vừa gọi ra kẻ thù, đây chính xác là kẻ thù trở về sau của bạn đó, $username!"
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Tôi muốn kiểm tra xem...",
                " bạn còn bản lĩnh như năm xưa không?"
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Hãy tiến lại gần nó, đừng gần quá kẻo bị đánh đấy...",
                " hihi."
            )
        )
    )

    fun step3PowerGrantPages(): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                "Woah! Bạn vẫn còn một chút bản lĩnh đó!",
                " Tôi sẽ trao cho bạn quyền năng mà bạn đáng lẽ ra nên có nhé?"
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Đã xong! Trước khi gọi đồng minh, hãy chạm vào biểu tượng Base ở cạnh phải giữa màn hình rồi nhấn giữ lên vùng đất phát sáng để đặt cọc nhé!"
            ),
            actionOnEnter = TutorialChatAction.GRANT_SLOTS_AND_400_COST
        )
    )

    fun step3BasePlacedPages(): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                "Đồng minh của cậu sẽ xuất hiện từ cái cọc ấy, đừng để nó bị phá hủy nhé! Nếu không cả trận đó bạn sẽ không thể gọi đồng minh được đâu."
            )
        )
    )

    fun step3CostRulePages(username: String): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                "Nhưng cái gì cũng có giá của nó nhé, $username... tất nhiên tôi sẽ cho bạn cost vĩnh viễn rồi, nhưng tôi chỉ có thể rót cost cho bạn liên tục chứ không cho một cục được hihi."
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Cái base này sẽ không bao giờ được xây mới mỗi lần cậu sử dụng nó ở các trận chiến sắp tới.",
                " Nếu muốn sửa nó thì hãy đến Shop của tôi để sửa nó nhé."
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Vì là người quen tôi lấy giá hời thôi... đừng trách tôi nhé...",
                " Tôi vẫn chỉ muốn kiếm sống thôi."
            )
        )
    )

    fun step4NpIntroPages(): List<TutorialChatBoxPage> = listOf(
        TutorialChatBoxPage(
            segments = listOf(
                "Bạn thấy gì chứ...?",
                " Và chỉ có một mình bạn thấy nó mà thôi."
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
                "Nhưng hãy yên tâm nhé, $username.",
                " Nó sẽ luôn có đủ thời gian để bạn hoàn thành bất kì trận đấu nào!"
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Quyền năng ấy khi sử dụng sẽ tiêu hao rất lớn!",
                " Thế nên bạn không nên lạm dụng nó quá mức,",
                " hãy chờ ít nhất 15 giây hẳn sử dụng lại nhé!"
            )
        ),
        TutorialChatBoxPage(
            segments = listOf(
                "Ôi chết!",
                " Tự nhiên có việc bận ngang.",
                " Tôi đi giải quyết một chút nhé!",
                " Tôi sẽ thả vài kẻ thù để kiểm tra bạn một chút!"
            ),
            actionOnEnter = TutorialChatAction.TRIGGER_UNIT089_ALERT_SHIVER
        )
    )

    fun step5OutroPages(username: String): List<List<String>> = listOf(
        listOf(
            "Bạn đã làm rất tốt rồi, $username.",
            " Nhưng vì bạn đã tỉnh giấc quá sớm, tôi cần đưa nó quay về quỹ đạo chính..."
        ),
        listOf(
            "Phiền bạn ngủ thêm một chút nữa nhé...",
            " Chúng ta sẽ gặp lại nhau thôi..."
        )
    )
}
