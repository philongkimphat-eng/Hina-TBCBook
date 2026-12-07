package com.hina.tbcbook.ui.story

enum class VnActorSide {
    LEFT,
    RIGHT
}

enum class VnActorMotion {
    NONE,
    SHAKE_ONCE,
    DOUBLE_HOP
}

data class VnChoiceOption(
    val id: String,
    val label: String
)

data class VnTextSegment(
    val text: String,
    val motionOnStart: VnActorMotion = VnActorMotion.NONE,
    val voiceKey: String? = null
)

data class VnDialogueStep(
    val id: String,
    val speakerCatId: Int? = null,
    val speakerFormIndex: Int = 1,
    val speakerNameOverride: String? = null,
    val speakerSubtitle: String? = null,
    val actorSide: VnActorSide = VnActorSide.LEFT,
    val hideActor: Boolean = false,
    val segments: List<VnTextSegment>,
    val choices: List<VnChoiceOption> = emptyList(),
    val requestNameInputAfter: Boolean = false
)

data class StoryVnScript(
    val chapterCode: String,
    val chapterTitle: String,
    val stageCode: String,
    val stageTitle: String,
    val useBlackBackground: Boolean = true,
    val isTutorialOnly: Boolean = false,
    val steps: List<VnDialogueStep>
)

object StoryScriptRegistry {

    fun cleanUnitDisplayName(rawName: String): String {
        return rawName
            .replace(Regex("\\s*\\([^)]*\\)"), "")
            .trim()
            .ifEmpty { rawName.trim() }
    }

    fun getScriptForStage(
        chapterCode: String,
        chapterTitle: String,
        stageCode: String,
        stageTitle: String,
        isTutorial: Boolean
    ): StoryVnScript {
        if (isTutorial || stageCode.equals("Tutorial", ignoreCase = true)) {
            return StoryVnScript(
                chapterCode = chapterCode,
                chapterTitle = chapterTitle,
                stageCode = "TUTORIAL",
                stageTitle = stageTitle,
                useBlackBackground = true,
                isTutorialOnly = true,
                steps = listOf(
                    // Hộp 1: [ Ồ? *click* Bạn đã tỉnh dậy rồi sao? ]
                    VnDialogueStep(
                        id = "tut_1",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        speakerNameOverride = "???",
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment("Ồ?", voiceKey = "tut_01"),
                            VnTextSegment(" Bạn đã tỉnh dậy rồi sao?", voiceKey = "tut_02")
                        )
                    ),
                    // Hộp 2: [ Hay thật đấy, đột ngột như thế này... *click* liệu mình có thể biết tên của bạn không? ]
                    VnDialogueStep(
                        id = "tut_2",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        speakerNameOverride = "???",
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment("Hay thật đấy, đột ngột như thế này...", voiceKey = "tut_03"),
                            VnTextSegment(" liệu mình có thể biết tên của bạn không?", voiceKey = "tut_04")
                        ),
                        requestNameInputAfter = true
                    ),
                    // Hộp 3: [ Cái gì...? *click -> rung 1 lần* Bạn... *click -> rung 1 lần* Bạn là <username> sao? ]
                    VnDialogueStep(
                        id = "tut_3",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        speakerNameOverride = "???",
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment("Cái gì...?", voiceKey = "tut_05"),
                            VnTextSegment(
                                text = " Bạn...",
                                motionOnStart = VnActorMotion.SHAKE_ONCE,
                                voiceKey = "tut_06"
                            ),
                            VnTextSegment(
                                text = " Bạn là <username> sao?",
                                motionOnStart = VnActorMotion.SHAKE_ONCE,
                                voiceKey = "tut_07"
                            )
                        )
                    ),
                    // Hộp 4: [ *nhảy 2 cái* Tôi có phần chưa đỡ được, nhưng thôi cũng mừng bạn đã trở lại, <username> ]
                    VnDialogueStep(
                        id = "tut_4",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        speakerNameOverride = "???",
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment(
                                text = "Tôi có phần chưa đỡ được, nhưng thôi cũng mừng bạn đã trở lại, <username>",
                                motionOnStart = VnActorMotion.DOUBLE_HOP,
                                voiceKey = "tut_08"
                            )
                        )
                    ),
                    // Hộp 5: [ Bạn còn nhớ gì không? ] -> Hiện nút [ không nhớ gì cả. ]
                    VnDialogueStep(
                        id = "tut_5",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        speakerNameOverride = "???",
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment("Bạn còn nhớ gì không?", voiceKey = "tut_09")
                        ),
                        choices = listOf(
                            VnChoiceOption(id = "forgot_all", label = "không nhớ gì cả.")
                        )
                    ),
                    // Hộp 6: [ Quả nhiên là vậy, *click* thế thì tôi sẽ dành thời gian để bạn làm quen lại nhé? ]
                    VnDialogueStep(
                        id = "tut_6",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        speakerNameOverride = "???",
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment("Quả nhiên là vậy,", voiceKey = "tut_10"),
                            VnTextSegment(" thế thì tôi sẽ dành thời gian để bạn làm quen lại nhé?", voiceKey = "tut_11")
                        )
                    )
                )
            )
        }

        return StoryVnScript(
            chapterCode = chapterCode,
            chapterTitle = chapterTitle,
            stageCode = stageCode,
            stageTitle = stageTitle,
            useBlackBackground = true,
            isTutorialOnly = false,
            steps = listOf(
                VnDialogueStep(
                    id = "${stageCode}_1",
                    speakerCatId = 89,
                    speakerFormIndex = 1,
                    actorSide = VnActorSide.LEFT,
                    segments = listOf(
                        VnTextSegment("Khu vực $stageCode — $stageTitle đã ở ngay phía trước rồi, <username>."),
                        VnTextSegment(" Hãy chuẩn bị đội hình và tiến lên thôi!")
                    )
                )
            )
        )
    }
}
