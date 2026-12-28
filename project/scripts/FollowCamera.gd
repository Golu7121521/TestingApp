class_name FollowCamera
extends Camera3D

var target: Node3D
var base_offset := Vector3(0.0, 5.2, 7.8)
var look_ahead := Vector3(0.0, 1.4, -7.5)
var _punch_timer: float = 0.0


func _ready() -> void:
	fov = 62.0
	_adjust_fov_for_screen()
	get_viewport().size_changed.connect(_adjust_fov_for_screen)


func _adjust_fov_for_screen() -> void:
	var sz := get_viewport().get_visible_rect().size
	if sz.y <= 0.0:
		return
	var aspect := sz.x / sz.y
	# Slightly wider FOV on ultra-tall portrait phones so all 3 lanes remain visible
	if aspect < 0.50:
		fov = 68.0
	elif aspect < 0.60:
		fov = 64.0
	else:
		fov = 58.0


func trigger_slapstick_bump() -> void:
	_punch_timer = 0.16


func _process(delta: float) -> void:
	if target == null:
		return

	var desired_x := target.global_position.x * 0.52
	var desired_y := base_offset.y + target.global_position.y * 0.25
	var desired_z := target.global_position.z + base_offset.z

	if _punch_timer > 0.0:
		_punch_timer -= delta
		desired_y += sin(_punch_timer * 40.0) * 0.08

	global_position.x = lerpf(global_position.x, desired_x, clampf(7.5 * delta, 0.0, 1.0))
	global_position.y = lerpf(global_position.y, desired_y, clampf(6.5 * delta, 0.0, 1.0))
	global_position.z = desired_z

	var look_pt := Vector3(
		global_position.x * 0.65,
		look_ahead.y,
		target.global_position.z + look_ahead.z
	)
	look_at(look_pt, Vector3.UP)
