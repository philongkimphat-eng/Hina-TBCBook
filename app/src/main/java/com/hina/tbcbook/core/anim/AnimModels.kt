package com.hina.tbcbook.core.anim

import android.graphics.Bitmap

enum class AnimType(val code: String, val label: String, val loopByDefault: Boolean) {
    WALK("00", "Walk", true),
    IDLE("01", "Idle", true),
    ATTACK("02", "Attack", false),
    KNOCKBACK("03", "Knockback", true),
    BURROW_DOWN("04", "Burrow", false),
    BURROW_UP("05", "Resurface", false)
}

data class ImgCutRect(
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val name: String = ""
)

data class ImgCut(
    val imageName: String,
    val cuts: List<ImgCutRect>
)

data class MaModelPart(
    val index: Int,
    val parentId: Int,
    val unitId: Int,
    val imgcutId: Int,
    val zDepth: Int,
    val x: Int,
    val y: Int,
    val pivotX: Int,
    val pivotY: Int,
    val scaleX: Int,
    val scaleY: Int,
    val rotation: Int,
    val opacity: Int,
    val glow: Int,
    val name: String = ""
)

data class MaModel(
    val parts: List<MaModelPart>,
    val scaleUnit: Int = 1000,
    val angleUnit: Int = 3600,
    val opacityUnit: Int = 1000
)

data class MaAnimKeyframe(
    val frame: Int,
    val value: Int,
    val easeMode: Int,
    val easePower: Int
)

data class MaAnimTrack(
    val partId: Int,
    val modId: Int,
    val loop: Int,
    val keyframes: List<MaAnimKeyframe>
)

data class MaAnim(
    val tracks: List<MaAnimTrack>,
    val totalFrames: Int
)

data class UnitAnimBundle(
    val key: String,
    val spriteSheet: Bitmap,
    val imgCut: ImgCut,
    val model: MaModel,
    val animations: Map<AnimType, MaAnim>
)
