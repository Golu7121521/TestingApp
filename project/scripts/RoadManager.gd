class_name RoadManager
extends Node3D

const SEGMENT_LENGTH := 24.0
const POOL_COUNT := 7

@export var segment_scene: PackedScene
@export var world_env: WorldEnvironment
@export var sun_light: DirectionalLight3D

var _segments: Array[Node3D] = []
var _next_z: float = 12.0
var _env_phase: int = 0

const BUILDING_PALETTE := [
	Color(0.95, 0.54, 0.42),
	Color(0.42, 0.76, 0.94),
	Color(0.96, 0.80, 0.34),
	Color(0.56, 0.86, 0.54),
	Color(0.78, 0.58, 0.94),
	Color(0.94, 0.64, 0.78),
]


func _ready() -> void:
	if segment_scene == null:
		segment_scene = load("res://scenes/RoadSegment.tscn")
	_init_pool()


func _init_pool() -> void:
	for c in _segments:
		c.queue_free()
	_segments.clear()
	_next_z = 12.0
	for i in range(POOL_COUNT):
		var seg := segment_scene.instantiate() as Node3D
		add_child(seg)
		_place_segment(seg, i)
		_segments.append(seg)


func reset_road() -> void:
	_next_z = 12.0
	_env_phase = 0
	for i in range(_segments.size()):
		_place_segment(_segments[i], i)
	_apply_theme(0)


func _place_segment(seg: Node3D, variant_seed: int) -> void:
	seg.position = Vector3(0.0, 0.0, _next_z)
	_next_z -= SEGMENT_LENGTH
	# Tint buildings differently per recycled segment for visual variety
	var left_b := seg.get_node_or_null("BuildingLeft") as MeshInstance3D
	var right_b := seg.get_node_or_null("BuildingRight") as MeshInstance3D
	if left_b and left_b.material_override is StandardMaterial3D:
		var m1 := left_b.material_override.duplicate() as StandardMaterial3D
		m1.albedo_color = BUILDING_PALETTE[variant_seed % BUILDING_PALETTE.size()]
		left_b.material_override = m1
		left_b.scale.y = randf_range(0.85, 1.45)
	if right_b and right_b.material_override is StandardMaterial3D:
		var m2 := right_b.material_override.duplicate() as StandardMaterial3D
		m2.albedo_color = BUILDING_PALETTE[(variant_seed + 3) % BUILDING_PALETTE.size()]
		right_b.material_override = m2
		right_b.scale.y = randf_range(0.85, 1.45)


func update_road(player_z: float, delta: float) -> void:
	var sway := sin(Time.get_ticks_msec() * 0.0022) * 0.05
	for seg in _segments:
		# Subtle animated tree sway
		var tree_l := seg.get_node_or_null("TreeLeft") as Node3D
		var tree_r := seg.get_node_or_null("TreeRight") as Node3D
		if tree_l:
			tree_l.rotation.z = sway
		if tree_r:
			tree_r.rotation.z = -sway

		# Recycle segment once safely behind the camera
		if seg.position.z > player_z + SEGMENT_LENGTH * 1.1:
			_place_segment(seg, randi() % 100)

	# Progressive environment theme shifts every 250m
	var new_phase := int(GameManager.distance / 250.0) % 3
	if new_phase != _env_phase:
		_env_phase = new_phase
		_apply_theme(_env_phase)


func _apply_theme(phase: int) -> void:
	if world_env == null or world_env.environment == null:
		return
	var env := world_env.environment
	match phase:
		0: # Bright Sunny Day
			env.ambient_light_color = Color(0.82, 0.88, 0.96)
			env.fog_light_color = Color(0.74, 0.88, 0.98)
			if sun_light:
				sun_light.light_color = Color(1.0, 0.97, 0.90)
				sun_light.light_energy = 1.25
		1: # Golden Sunset Boulevard
			env.ambient_light_color = Color(0.98, 0.72, 0.56)
			env.fog_light_color = Color(0.98, 0.68, 0.48)
			if sun_light:
				sun_light.light_color = Color(1.0, 0.72, 0.42)
				sun_light.light_energy = 1.15
		2: # Stylized Twilight City
			env.ambient_light_color = Color(0.46, 0.54, 0.88)
			env.fog_light_color = Color(0.24, 0.28, 0.52)
			if sun_light:
				sun_light.light_color = Color(0.75, 0.84, 1.0)
				sun_light.light_energy = 0.95
