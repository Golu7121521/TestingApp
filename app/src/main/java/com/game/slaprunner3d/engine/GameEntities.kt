package com.game.slaprunner3d.engine

data class Pedestrian(
    var lane: Int,              // 0 = Left, 1 = Center, 2 = Right
    var x: Float,
    var y: Float = 0f,
    var z: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val pantsR: Float,
    val pantsG: Float,
    val pantsB: Float,
    var isSlapped: Boolean = false,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var rotX: Float = 0f,
    var rotY: Float = 0f,
    var rotZ: Float = 0f,
    var vRotX: Float = 0f,
    var vRotY: Float = 0f,
    var vRotZ: Float = 0f,
    var bobPhase: Float = 0f
)

data class Particle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var r: Float,
    var g: Float,
    var b: Float,
    var size: Float,
    var life: Float,
    var maxLife: Float
)

data class SceneryProp(
    var x: Float,
    var z: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val isTree: Boolean = false
)
