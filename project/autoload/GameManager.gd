extends Node

signal score_changed(score: int, best_score: int)
signal stats_changed(distance: float, speed: float)
signal game_paused_changed(is_paused: bool)
signal game_over_triggered(final_score: int, distance: float, best_score: int)

const SAVE_PATH := "user://save_data.cfg"

const BASE_SPEED := 13.5
const MAX_SPEED := 32.0
const SPEED_ACCEL := 0.24
const LANE_WIDTH := 2.6
const LANE_POSITIONS := [-2.6, 0.0, 2.6]

var score: int = 0
var best_score: int = 0
var distance: float = 0.0
var current_speed: float = BASE_SPEED
var slapstick_count: int = 0
var is_running: bool = false
var is_game_over: bool = false
var show_onscreen_buttons: bool = true


func _ready() -> void:
	process_mode = Node.PROCESS_MODE_ALWAYS
	load_save_data()


func _notification(what: int) -> void:
	match what:
		NOTIFICATION_APPLICATION_PAUSED, NOTIFICATION_APPLICATION_FOCUS_OUT:
			if is_running and not is_game_over and not get_tree().paused:
				set_paused(true)
			AudioManager.on_app_paused()
		NOTIFICATION_APPLICATION_RESUMED, NOTIFICATION_APPLICATION_FOCUS_IN:
			AudioManager.on_app_resumed()


func reset_run() -> void:
	score = 0
	distance = 0.0
	current_speed = BASE_SPEED
	slapstick_count = 0
	is_running = true
	is_game_over = false
	get_tree().paused = false
	score_changed.emit(score, best_score)
	stats_changed.emit(distance, current_speed)


func advance_run(delta: float) -> void:
	if not is_running or is_game_over:
		return
	current_speed = minf(MAX_SPEED, current_speed + SPEED_ACCEL * delta)
	var step := current_speed * delta
	distance += step
	# Distance awards steady score
	var dist_score := int(distance * 2.0) + slapstick_count * 50
	if dist_score > score:
		score = dist_score
		if score > best_score:
			best_score = score
		score_changed.emit(score, best_score)
	stats_changed.emit(distance, current_speed)


func register_slapstick_hit() -> void:
	if not is_running or is_game_over:
		return
	slapstick_count += 1
	score += 50
	if score > best_score:
		best_score = score
	score_changed.emit(score, best_score)


func trigger_game_over() -> void:
	if is_game_over:
		return
	is_game_over = true
	is_running = false
	if score > best_score:
		best_score = score
	save_data()
	AudioManager.play_sfx("gameover")
	game_over_triggered.emit(score, distance, best_score)


func set_paused(paused: bool) -> void:
	if is_game_over:
		return
	get_tree().paused = paused
	game_paused_changed.emit(paused)


func save_data() -> void:
	var cfg := ConfigFile.new()
	cfg.set_value("progress", "best_score", best_score)
	cfg.set_value("controls", "show_onscreen_buttons", show_onscreen_buttons)
	cfg.save(SAVE_PATH)


func load_save_data() -> void:
	var cfg := ConfigFile.new()
	if cfg.load(SAVE_PATH) == OK:
		best_score = int(cfg.get_value("progress", "best_score", 0))
		show_onscreen_buttons = bool(cfg.get_value("controls", "show_onscreen_buttons", true))
