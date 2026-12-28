class_name ChaserController
extends Node3D

@onready var rig: StickmanRig = $StickmanRig

var target_player: PlayerController
var trail_distance: float = 4.6
var is_chasing: bool = false
var _catchup_mode: bool = false


func _ready() -> void:
	rig.role = "chaser"


func start_opening_chase(player: PlayerController) -> void:
	target_player = player
	is_chasing = true
	_catchup_mode = false
	trail_distance = 3.2
	global_position = Vector3(player.global_position.x, 0.0, player.global_position.z + 6.5)
	rig.play_animation("chase")
	AudioManager.play_chaser_voice()


func on_player_caught() -> void:
	_catchup_mode = true
	rig.play_animation("wave")


func _process(delta: float) -> void:
	if not is_chasing or target_player == null:
		return

	if _catchup_mode:
		var dest := Vector3(target_player.global_position.x + 1.1, 0.0, target_player.global_position.z + 1.4)
		global_position = global_position.lerp(dest, clampf(4.5 * delta, 0.0, 1.0))
		return

	# Gradually settle to a fun visible trailing distance behind the runner
	trail_distance = lerpf(trail_distance, 4.9, clampf(0.45 * delta, 0.0, 1.0))
	var desired_x := lerpf(global_position.x, target_player.global_position.x, clampf(5.5 * delta, 0.0, 1.0))
	var desired_z := lerpf(global_position.z, target_player.global_position.z + trail_distance, clampf(6.0 * delta, 0.0, 1.0))
	global_position = Vector3(desired_x, 0.0, desired_z)
