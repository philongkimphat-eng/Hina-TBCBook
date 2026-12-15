package com.hina.tbcbook.ui.story.stages

import androidx.compose.ui.graphics.Color

/**
 * Định nghĩa các bước diễn tiến của Chương 1.1 - [ Mở đầu ] (HĐ 1 -> HĐ 6).
 */
enum class Stage1_1Beat {
    // HĐ 1: Màn hình đen 2.5s -> tiếng bước chân -> ??? đỏ nói chuyện -> tắt textbox
    HD1_BLACK_INTRO,
    HD1_DIALOGUE,
    HD1_WAIT_SCREEN_TAP,

    // HĐ 2: Mở mắt thấy rừng sương mù đêm + BGM Forest -> lựa chọn "Đây là đâu?" -> Eva 02 trượt vào
    HD2_EYE_OPEN_CHOICE,
    HD2_UNKNOWN_CALLOUT,
    HD2_EVA_ENTER_NAME_CHOICE,
    HD2_EVA_CAUTIOUS_REACTION,

    // HĐ 3: Eva 02 nhảy 2 cái + SFX thích thú -> hỏi nơi đây là đâu -> "Tôi cũng không biết"
    HD3_EVA_EXCITED_INTRO,
    HD3_EVA_ASK_LOCATION,

    // HĐ 4: Eva 02 kể chuyện tỉnh dậy & mời đi cùng -> "Được thôi."
    HD4_EVA_BACKSTORY,
    HD4_EVA_INVITE_CHOICE,

    // HĐ 5: Chờ nhấn màn hình -> Eva sang phải, Rekon (365) bước vào -> tranh luận -> Rekon bỏ đi
    HD5_WAIT_TAP_REKON_ENTER,
    HD5_REKON_QUESTION,
    HD5_EVA_DEFEND_1,
    HD5_REKON_WARNING_SHAKE,
    HD5_EVA_PLEAD_WITH_KO_SFX,
    HD5_REKON_GIVE_IN,
    HD5_REKON_EXIT_AND_EVA_COMFORT,

    // HĐ 6: Eva rủ đi về phía Tây có làn khói -> "Được thôi." -> màn hình đen lại và tạm dừng
    HD6_EVA_DEPARTURE,
    HD6_BLACK_PAUSE_END
}

enum class CutsceneSpeakerType {
    UNKNOWN_RED,
    EVA_02,
    REKON_WHITE
}

data class CutsceneSegment(
    val text: String,
    val appendToPrevious: Boolean = false,
    val shakeBoxOnStart: Boolean = false,
    val sfxOnStart: String? = null
)

data class CutsceneChoiceOption(
    val id: String,
    val label: String
)

object Stage1_1OpeningScript {
    const val STAGE_TITLE = "Mở đầu"

    const val UNIT_EVA_02_ID = 414
    const val UNIT_REKON_ID = 365

    const val BG_FOREST_MIST = "story/bg/forest_mist_night"
    const val BGM_FOREST = "story/bgm/forest"

    const val SFX_FOOTSTEPS = "story/sfx/footsteps"
    const val SFX_DISAPPOINTED = "story/sfx/disappointed"
    const val SFX_EXCITED = "story/sfx/excited"
    const val SFX_PLAYER_KO = "battle/sfx/player_ko"

    fun speakerLabel(type: CutsceneSpeakerType): String = when (type) {
        CutsceneSpeakerType.UNKNOWN_RED -> "???"
        CutsceneSpeakerType.EVA_02 -> "Eva 02"
        CutsceneSpeakerType.REKON_WHITE -> "Rekon"
    }

    fun speakerColor(type: CutsceneSpeakerType): Color = when (type) {
        CutsceneSpeakerType.UNKNOWN_RED -> Color(0xFFFF3B30)
        CutsceneSpeakerType.EVA_02 -> Color(0xFFFF9E80)
        CutsceneSpeakerType.REKON_WHITE -> Color.White
    }

    fun segmentsForBeat(
        beat: Stage1_1Beat,
        username: String,
        dragonNickname: String
    ): List<CutsceneSegment> = when (beat) {
        Stage1_1Beat.HD1_DIALOGUE -> listOf(
            CutsceneSegment(
                text = "Có cá thể khác này Rekon! hình như là rồng thì phải."
            ),
            CutsceneSegment(
                text = "Này!",
                appendToPrevious = false,
                shakeBoxOnStart = true
            ),
            CutsceneSegment(
                text = " tỉnh dậy đi.",
                appendToPrevious = true,
                shakeBoxOnStart = true
            ),
            CutsceneSegment(
                text = " không biết con rồng này biết nói chuyện không nhỉ?",
                appendToPrevious = true
            )
        )

        Stage1_1Beat.HD2_UNKNOWN_CALLOUT -> listOf(
            CutsceneSegment(
                text = "Con rồng biết nói chuyện kìa! Tôi bên này này!"
            )
        )

        Stage1_1Beat.HD2_EVA_ENTER_NAME_CHOICE -> listOf(
            CutsceneSegment(
                text = "Xin chào xin chào! Tôi là Eva 02, không biết bạn đây tên gì vậy nhỉ?"
            )
        )

        Stage1_1Beat.HD2_EVA_CAUTIOUS_REACTION -> listOf(
            CutsceneSegment(
                text = "Cũng hơi kỹ quá rồi đó..."
            ),
            CutsceneSegment(
                text = " Vậy tôi sẽ gọi bạn là Rồng Lộn nhé?",
                appendToPrevious = true
            )
        )

        Stage1_1Beat.HD3_EVA_EXCITED_INTRO -> listOf(
            CutsceneSegment(
                text = "Hay thật đấy, vậy từ giờ tôi sẽ gọi bạn là $dragonNickname!"
            )
        )

        Stage1_1Beat.HD3_EVA_ASK_LOCATION -> listOf(
            CutsceneSegment(
                text = "Mà $dragonNickname này, bạn có biết đây là đâu không?"
            ),
            CutsceneSegment(
                text = " Hay bạn cũng giống bọn tôi, cũng mới tỉnh dậy không lâu chẳng biết quái gì cả!?",
                appendToPrevious = true
            )
        )

        Stage1_1Beat.HD4_EVA_BACKSTORY -> listOf(
            CutsceneSegment(
                text = "Quả nhiên là vậy, đúng thật là kì lạ mà..."
            ),
            CutsceneSegment(
                text = " Tôi vừa tỉnh cũng mới vài tiếng trước thôi, lang thang một chút thì gặp người cùng hoàn cảnh, và giờ là tới bạn.",
                appendToPrevious = true
            )
        )

        Stage1_1Beat.HD4_EVA_INVITE_CHOICE -> listOf(
            CutsceneSegment(
                text = "Này $dragonNickname, cậu có muốn tham gia di chuyển cùng bọn tôi không?"
            )
        )

        Stage1_1Beat.HD5_REKON_QUESTION -> listOf(
            CutsceneSegment(
                text = "Eva 02! Nhóc mời một con rồng thật đấy sao?"
            )
        )

        Stage1_1Beat.HD5_EVA_DEFEND_1 -> listOf(
            CutsceneSegment(
                text = "Nhưng mà bạn ấy cũng cùng chung hoàn cảnh giống chúng ta mà?"
            )
        )

        Stage1_1Beat.HD5_REKON_WARNING_SHAKE -> listOf(
            CutsceneSegment(
                text = "Dù tao không nhớ vì sao lại ở đây nhưng tao đủ thông minh để biết loài rồng đáng sợ như thế nào đấy!"
            )
        )

        Stage1_1Beat.HD5_EVA_PLEAD_WITH_KO_SFX -> listOf(
            CutsceneSegment(
                text = "Nhưng mà..."
            ),
            CutsceneSegment(
                text = " Bạn ấy đang có cùng hoàn cảnh mà...",
                appendToPrevious = true,
                sfxOnStart = SFX_PLAYER_KO
            ),
            CutsceneSegment(
                text = " với lại cậu ấy trông như rào ngống thì sao mà nguy hiểm được?",
                appendToPrevious = true
            )
        )

        Stage1_1Beat.HD5_REKON_GIVE_IN -> listOf(
            CutsceneSegment(
                text = "..."
            ),
            CutsceneSegment(
                text = " ...",
                appendToPrevious = true
            ),
            CutsceneSegment(
                text = " chịu nhóc rồi.",
                appendToPrevious = true
            )
        )

        Stage1_1Beat.HD5_REKON_EXIT_AND_EVA_COMFORT -> listOf(
            CutsceneSegment(
                text = "Kệ Rekon đi, cậu ta hồi nãy cũng dữ dằng vậy đó, sẽ không sao đâu."
            )
        )

        Stage1_1Beat.HD6_EVA_DEPARTURE -> listOf(
            CutsceneSegment(
                text = "Vậy chúng ta xuất phát tiếp thôi!"
            ),
            CutsceneSegment(
                text = " Lúc nãy bọn tớ di chuyển thì thấy có làn khói ở phía Tây, thử tiến lại biết đâu sẽ gặp được một ngôi làng thì sao?",
                appendToPrevious = true
            )
        )

        else -> emptyList()
    }

    fun choicesForBeat(
        beat: Stage1_1Beat,
        username: String
    ): List<CutsceneChoiceOption> = when (beat) {
        Stage1_1Beat.HD2_EYE_OPEN_CHOICE -> listOf(
            CutsceneChoiceOption(id = "where_am_i", label = "Đây là đâu?")
        )

        Stage1_1Beat.HD2_EVA_ENTER_NAME_CHOICE -> listOf(
            CutsceneChoiceOption(id = "say_username", label = "Tôi tên là $username"),
            CutsceneChoiceOption(id = "too_dangerous", label = "Quá nguy hiểm để có thể tiết lộ lúc này.")
        )

        Stage1_1Beat.HD2_EVA_CAUTIOUS_REACTION -> listOf(
            CutsceneChoiceOption(id = "give_username_after_all", label = "À thôi, tôi tên là $username"),
            CutsceneChoiceOption(id = "accept_rong_lon", label = "Được thôi.")
        )

        Stage1_1Beat.HD3_EVA_ASK_LOCATION -> listOf(
            CutsceneChoiceOption(id = "dont_know_either", label = "Tôi cũng không biết")
        )

        Stage1_1Beat.HD4_EVA_INVITE_CHOICE -> listOf(
            CutsceneChoiceOption(id = "accept_join", label = "Được thôi.")
        )

        Stage1_1Beat.HD6_EVA_DEPARTURE -> listOf(
            CutsceneChoiceOption(id = "accept_depart", label = "Được thôi.")
        )

        else -> emptyList()
    }
}
