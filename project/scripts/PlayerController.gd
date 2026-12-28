class_name PlayerController
extends CharacterBody3D

signal slapstick_performed(pedestrian_pos: Vector3)
signal obstacle_hit

const LANE_LERP_SPEED := 14.0
const JUMP_VELOCITY := 11.2
const GRAVITY := 28.0
const SWIPE_THRESHOLD := 48.0

@onready var rig: StickmanRig = $StickmanRig
@onready var hit_area: Area3D = $HitArea

var current_lane: int = 1 # 0 = Left, 1 = Center, 2 = Right
var vertical_vel: float = 0.0
var is_grounded: bool = true
var active_run: bool = false

var _touch_start: Vector2 = Vector2.ZERO
var _touch_active: bool = false


func _ready() -> void:
	rig.role = "hero"
	hit_area.area_entered.connect(_on_hit_area_entered)
	reset_player()


func reset_player() -> void:
	current_lane = 1
	vertical_vel = 0.0
	is_grounded = true
	active_run = false
	global_position = Vector3(GameManager.LANE_POSITIONS[current_lane], 0.0, 0.0)
	rotation = Vector3.ZERO
	rig.play_animation("idle")


func start_running() -> void:
	active_run = true
	rig.play_animation("run")


func stop_running() -> void:
	active_run = false
	rig.play_animation("idle")


func switch_lane(delta_lane: int) -> void:
	if not active_run or GameManager.is_game_over:
		return
	var target := clampi(current_lane + delta_lane, 0, 2)
	if target != current_lane:
		current_lane = target
		AudioManager.play_sfx("whoosh")


func trigger_jump() -> void:
	if not active_run or GameManager.is_game_over or not is_grounded:
		return
	vertical_vel = JUMP_VELOCITY
	is_grounded = false
	rig.play_animation("jump")
	AudioManager.play_sfx("jump")


func _unhandled_input(event: InputEvent) -> void:
	if not active_run or GameManager.is_game_over:
		return

	# Keyboard controls (desktop / Bluetooth gamepad testing)
	if event is InputEventKey and event.pressed and not event.echo:
		if event.keycode == KEY_LEFT or event.keycode == KEY_A:
			switch_lane(-1)
		elif event.keycode == KEY_RIGHT or event.keycode == KEY_D:
			switch_lane(1)
		elif event.keycode == KEY_UP or event.keycode == KEY_W or event.keycode == KEY_SPACE:
			trigger_jump()

	# Touch swipe controls (Android mobile)
	if event is InputEventScreenTouch:
		if event.pressed:
			_touch_start = event.position
			_touch_active = true
		else:
			_touch_active = false
	elif event is InputEventScreenDrag and _touch_active:
		var delta_vec: Vector2 = event.position - _touch_start
		if delta_vec.length() >= SWIPE_THRESHOLD:
			_touch_active = false
			if absf(delta_vec.x) > absf(delta_vec.y):
				if delta_vec.x > 0.0:
					switch_lane(1)
				else:
					switch_lane(-1)
			elif delta_vec.y < 0.0:
				trigger_jump()


func _physics_process(delta: float) -> void:
	if not active_run or GameManager.is_game_over:
		return

	# Forward continuous movement (-Z)
	global_position.z -= GameManager.current_speed * delta

	# Smooth lane transition (zero teleportation)
	var target_x: float = GameManager.LANE_POSITIONS[current_lane]
	var prev_x := global_position.x
	global_position.x = lerpf(global_position.x, target_x, clampf(LANE_LERP_SPEED * delta, 0.0, 1.0))

	# Playful cartoon lean during lane switching
	var lateral_vel := (global_position.x - prev_x) / maxf(delta, 0.001)
	rotation.z = lerpf(rotation.z, clampf(-lateral_vel * 0.028, -0.28, 0.28), clampf(12.0 * delta, 0.0, 1.0))

	# Vertical jump arc
	if not is_grounded:
		vertical_vel -= GRAVITY * delta
		global_position.y += vertical_vel * delta
		if global_position.y <= 0.0:
			global_position.y = 0.0
			vertical_vel = 0.0
			is_grounded = true
			if rig.anim_state == "jump":
				rig.play_animation("run")


func _on_hit_area_entered(area: Area3D) -> void:
	if not active_run or GameManager.is_game_over:
		return

	var parent_node := area.get_parent()
	if parent_node is Pedestrian:
		var ped: Pedestrian = parent_node
		if ped.can_be_hit():
			var dir_x := -1.0 if (current_lane == 0 or (current_lane == 1 and randf() < 0.5)) else 1.0
			ped.trigger_cartoon_knockback(dir_x)
			rig.play_animation("slapstick")
			GameManager.register_slapstick_hit()
			AudioManager.play_sfx("slapstick")
			AudioManager.play_main_voice()
			slapstick_performed.emit(ped.global_position)
	elif parent_node is Obstacle:
		# Allow jumping cleanly over low obstacles
		if global_position.y > 1.05:
			return
		active_run = false
		rig.play_animation("knockback")
		obstacle_hit.emit()
		GameManager.trigger_game_over()
