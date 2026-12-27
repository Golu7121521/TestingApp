package com.game.slaprunner3d.engine

/**
 * Pooled mutable entities to ensure zero garbage collection spikes during endless gameplay.
 */
class PooledPedestrian {
    var active: Boolean = false
    var lane: Int = 1
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var shirtR: Float = 0.2f
    var shirtG: Float = 0.7f
    var shirtB: Float = 0.3f
    var pantsR: Float = 0.18f
    var pantsG: Float = 0.22f
    var pantsB: Float = 0.34f
    var hasHat: Boolean = false
    var hatR: Float = 0.9f
    var hatG: Float = 0.2f
    var hatB: Float = 0.2f
    var isSlapped: Boolean = false
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var rotX: Float = 0f
    var rotY: Float = 0f
    var rotZ: Float = 0f
    var vRotX: Float = 0f
    var vRotY: Float = 0f
    var vRotZ: Float = 0f
    var bobPhase: Float = 0f
}

class PooledObstacle {
    var active: Boolean = false
    var lane: Int = 1
    var x: Float = 0f
    var z: Float = 0f
    var hit: Boolean = false
}

class PooledParticle {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var r: Float = 1f
    var g: Float = 0.8f
    var b: Float = 0.1f
    var size: Float = 0.2f
    var life: Float = 0f
    var maxLife: Float = 0.5f
}

class PooledSceneryProp(
    var x: Float,
    var z: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val type: Int // 0 = building, 1 = tree, 2 = street lamp
)
