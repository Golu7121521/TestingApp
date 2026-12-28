class_name Pedestrian
extends Node3D

@onready var rig: StickmanRig = $StickmanRig
@onready var hit_area: Area3D = $HitArea

var in_use: bool = false
var _knocked: bool = false
var _knock_vel: Vector3 = Vector3.ZERO
var _spin_vel: Vector3 = Vector3.ZERO
var _knock_timer: float = 0.0
var _walk_speed: float = 0.0
var _star_burst: Node3D


func _ready() -> void:
	rig.role = "pedestrian"
	_build_cartoon_stars()
	deactivate()


func _build_cartoon_stars() -> void:
	_star_burst = Node3D.new()
	_star_burst.visible = false
	_star_burst.position = Vector3(0, 1.6, 0)
	add_child(_star_burst)
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(1.0, 0.92, 0.15)
	mat.emission_enabled = true
	mat.emission = Color(1.0, 0.85, 0.10)
	mat.emission_energy_multiplier = 1.6
	for i in range(4):
		var mi := MeshInstance3D.new()
		var bm := BoxMesh.new()
		bm.size = Vector3(0.22, 0.22, 0.22)
		mi.mesh = bm
		mi.material_override = mat
		var ang := float(i) * PI * 0.5
		mi.position = Vector3(cos(ang) * 0.55, 0.15, sin(ang) * 0.55)
		_star_burst.add_child(mi)


func activate(pos: Vector3, style_idx: int) -> void:
	in_use = true
	visible = true
	_knocked = false
	_knock_timer = 0.0
	_star_burst.visible = false
	global_position = pos
	rotation = Vector3(0.0, PI, 0.0) # Face toward oncoming runner
	hit_area.monitoring = true
	hit_area.monitorable = true
	rig.apply_pedestrian_style(style_idx)

	var r := randf()
	if r < 0.45:
		_walk_speed = randf_range(1.2, 2.4)
		rig.play_animation("walk")
	elif r < 0.75:
		_walk_speed = 0.0
		rig.play_animation("wave")
	else:
		_walk_speed = 0.0
		rig.play_animation("idle")


func deactivate() -> void:
	in_use = false
	visible = false
	_knocked = false
	_star_burst.visible = false
	hit_area.monitoring = false
	hit_area.monitorable = false
	global_position = Vector3(0.0, -50.0, 100.0)


func can_be_hit() -> bool:
	return in_use and not _knocked


func trigger_cartoon_knockback(side_dir: float) -> void:
	_knocked = true
	_knock_timer = 1.4
	hit_area.monitoring = false
	hit_area.monitorable = false
	_knock_vel = Vector3(side_dir * randf_range(7.5, 11.0), randf_range(9.0, 12.5), -randf_range(12.0, 18.0))
	_spin_vel = Vector3(randf_range(7.0, 11.0), randf_range(-9.0, 9.0), side_dir * randf_range(8.0, 12.0))
	rig.play_animation("knockback")
	_star_burst.visible = true


func _process(delta: float) -> void:
	if not in_use:
		return

	if _knocked:
		_knock_timer -= delta
		_knock_vel.y -= 26.0 * delta
		global_position += _knock_vel * delta
		rotation += _spin_vel * delta
		_star_burst.rotation.y += 8.0 * delta
		# Comical cartoon bounce on road
		if global_position.y < 0.25 and _knock_vel.y < 0.0:
			global_position.y = 0.25
			_knock_vel.y = absf(_knock_vel.y) * 0.48
		if _knock_timer <= 0.0:
			deactivate()
	elif _walk_speed > 0.0:
		global_position.z += _walk_speed * delta
