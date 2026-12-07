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
    val motionOnStart: VnActorMotion = VnActorMotion.NONE
)

data class VnDialogueStep(
    val id: String,
    val speakerCatId: Int? = null,
    val speakerFormIndex: Int = 1, // 0 = Form 1, 1 = Form 2 (Evolved), 2 = Form 3 (True)
    val speakerNameOverride: String? = null,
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

    /**
     * Kịch bản chuẩn của Tutorial (Arc 1 - Tutorial):
     * - Nền màn hình đen mặc định
     * - Unit mã 089 Form 2 (formIndex = 1) bên trái màn hình, chạy Idle animation
     */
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
                    // Hộp 1: [ Ồ? *click để hiện tiếp* Bạn đã tỉnh dậy rồi sao? ]
                    VnDialogueStep(
                        id = "tut_1",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment("Ồ?"),
                            VnTextSegment(" Bạn đã tỉnh dậy rồi sao?")
                        )
                    ),
                    // Hộp 2: [ Hay thật đấy, đột ngột như thế này... *click* liệu mình có thể biết tên của bạn không? ]
                    // Sau khi chạy xong sẽ mở khung nhập tên (mặc định Bahamut, tối đa 10 ký tự)
                    VnDialogueStep(
                        id = "tut_2",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment("Hay thật đấy, đột ngột như thế này..."),
                            VnTextSegment(" liệu mình có thể biết tên của bạn không?")
                        ),
                        requestNameInputAfter = true
                    ),
                    // Hộp 3: [ Cái gì...? *click -> rung 1 lần* Bạn... *click -> rung 1 lần* Bạn là <username> sao? ]
                    VnDialogueStep(
                        id = "tut_3",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment("Cái gì...?"),
                            VnTextSegment(
                                text = " Bạn...",
                                motionOnStart = VnActorMotion.SHAKE_ONCE
                            ),
                            VnTextSegment(
                                text = " Bạn là <username> sao?",
                                motionOnStart = VnActorMotion.SHAKE_ONCE
                            )
                        )
                    ),
                    // Hộp 4: [ *nhân vật nhảy lên hai cái* Tôi có phần chưa đỡ được, nhưng thôi cũng mừng bạn đã trở lại, <username> ]
                    VnDialogueStep(
                        id = "tut_4",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment(
                                text = "Tôi có phần chưa đỡ được, nhưng thôi cũng mừng bạn đã trở lại, <username>",
                                motionOnStart = VnActorMotion.DOUBLE_HOP
                            )
                        )
                    ),
                    // Hộp 5: [ Bạn còn nhớ gì không? ] -> Hiện nút lựa chọn [ không nhớ gì cả. ]
                    VnDialogueStep(
                        id = "tut_5",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment("Bạn còn nhớ gì không?")
                        ),
                        choices = listOf(
                            VnChoiceOption(id = "forgot_all", label = "không nhớ gì cả.")
                        )
                    ),
                    // Hộp 6: [ Quả nhiên là vậy, *click* thế thì tôi sẽ dành thời gian để bạn làm quen lại nhé? ]
                    // Sau khi chạy xong màn hình sẽ tối dần lại.
                    VnDialogueStep(
                        id = "tut_6",
                        speakerCatId = 89,
                        speakerFormIndex = 1,
                        actorSide = VnActorSide.LEFT,
                        segments = listOf(
                            VnTextSegment("Quả nhiên là vậy,"),
                            VnTextSegment(" thế thì tôi sẽ dành thời gian để bạn làm quen lại nhé?")
                        )
                    )
                )
            )
        }

        // Mẫu kịch bản mặc định cho các ải 1-1 -> 1-20 để dùng chung hệ thống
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
