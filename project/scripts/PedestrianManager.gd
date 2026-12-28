class_name PedestrianManager
extends Node3D

const PED_POOL_SIZE := 18
const OBS_POOL_SIZE := 12

@export var pedestrian_scene: PackedScene
@export var obstacle_scene: PackedScene

var _ped_pool: Array[Pedestrian] = []
var _obs_pool: Array[Obstacle] = []
var _next_spawn_z: float = -28.0
var _last_style_idx: int = -1


func _ready() -> void:
	if pedestrian_scene == null:
		pedestrian_scene = load("res://scenes/Pedestrian.tscn")
	if obstacle_scene == null:
		obstacle_scene = load("res://scenes/Obstacle.tscn")
	_build_pools()


func _build_pools() -> void:
	for i in range(PED_POOL_SIZE):
		var p := pedestrian_scene.instantiate() as Pedestrian
		add_child(p)
		_ped_pool.append(p)
	for i in range(OBS_POOL_SIZE):
		var o := obstacle_scene.instantiate() as Obstacle
		add_child(o)
		_obs_pool.append(o)


func reset_spawner() -> void:
	for p in _ped_pool:
		p.deactivate()
	for o in _obs_pool:
		o.deactivate()
	_next_spawn_z = -28.0


func update_spawner(player_z: float) -> void:
	# Recycle passed entities cleanly
	for p in _ped_pool:
		if p.in_use and p.global_position.z > player_z + 12.0:
			p.deactivate()
	for o in _obs_pool:
		if o.in_use and o.global_position.z > player_z + 12.0:
			o.deactivate()

	# Spawn ahead up to 125m in front of player
	while _next_spawn_z > player_z - 125.0:
		_spawn_wave(_next_spawn_z)
		# Progressive density: spacing tightens smoothly as speed increases
		var speed_ratio := clampf((GameManager.current_speed - GameManager.BASE_SPEED) / (GameManager.MAX_SPEED - GameManager.BASE_SPEED), 0.0, 1.0)
		var gap := lerpf(16.0, 10.5, speed_ratio)
		_next_spawn_z -= randf_range(gap * 0.85, gap * 1.15)


func _spawn_wave(z_pos: float) -> void:
	var lanes := [0, 1, 2]
	lanes.shuffle()

	# Always leave at least 1 lane completely free of obstacles (fairness guarantee)
	var obs_chance := lerpf(0.32, 0.58, clampf(GameManager.distance / 800.0, 0.0, 1.0))
	var obs_count := 0
	if randf() < obs_chance:
		obs_count = 1 if randf() < 0.72 else 2

	for i in range(obs_count):
		var lane_idx: int = lanes[i]
		_spawn_obstacle(Vector3(GameManager.LANE_POSITIONS[lane_idx], 0.0, z_pos))

	# Spawn 1-2 pedestrians in remaining lanes for fun slapstick action
	var remaining := lanes.slice(obs_count)
	if remaining.size() > 0:
		var ped_count := 1 if (remaining.size() == 1 or randf() < 0.65) else 2
		for j in range(ped_count):
			var p_lane: int = remaining[j]
			_spawn_pedestrian(Vector3(GameManager.LANE_POSITIONS[p_lane], 0.0, z_pos - randf_range(-1.5, 1.5)))


func _spawn_pedestrian(pos: Vector3) -> void:
	for p in _ped_pool:
		if not p.in_use:
			var style_idx := randi() % StickmanRig.PEDESTRIAN_STYLES.size()
			if style_idx == _last_style_idx:
				style_idx = (style_idx + 1) % StickmanRig.PEDESTRIAN_STYLES.size()
			_last_style_idx = style_idx
			p.activate(pos, style_idx)
			return


func _spawn_obstacle(pos: Vector3) -> void:
	for o in _obs_pool:
		if not o.in_use:
			o.activate(pos, randi() % 3)
			return
