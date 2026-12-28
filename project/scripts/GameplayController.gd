extends Node3D

@onready var player: PlayerController = $Player
@onready var chaser: ChaserController = $Chaser
@onready var camera: FollowCamera = $FollowCamera
@onready var road_manager: RoadManager = $RoadManager
@onready var ped_manager: PedestrianManager = $PedestrianManager

@onready var score_label: Label = $CanvasLayer/HUD/TopBar/ScoreLabel
@onready var dist_label: Label = $CanvasLayer/HUD/TopBar/DistLabel
@onready var speed_label: Label = $CanvasLayer/HUD/TopBar/SpeedLabel
@onready var sound_btn: Button = $CanvasLayer/HUD/TopBar/SoundToggleBtn
@onready var pause_btn: Button = $CanvasLayer/HUD/TopBar/PauseBtn

@onready var opening_banner: PanelContainer = $CanvasLayer/HUD/OpeningBanner
@onready var comic_popup: Label = $CanvasLayer/HUD/ComicPopup
@onready var mobile_controls: HBoxContainer = $CanvasLayer/HUD/MobileControls
@onready var left_btn: Button = $CanvasLayer/HUD/MobileControls/LeftBtn
@onready var jump_btn: Button = $CanvasLayer/HUD/MobileControls/JumpBtn
@onready var right_btn: Button = $CanvasLayer/HUD/MobileControls/RightBtn

@onready var pause_panel: ColorRect = $CanvasLayer/PauseOverlay
@onready var gameover_panel: ColorRect = $CanvasLayer/GameOverOverlay
@onready var go_score_label: Label = $CanvasLayer/GameOverOverlay/Card/VBox/FinalScoreLabel
@onready var go_dist_label: Label = $CanvasLayer/GameOverOverlay/Card/VBox/FinalDistLabel
@onready var go_best_label: Label = $CanvasLayer/GameOverOverlay/Card/VBox/BestScoreLabel
@onready var audio_popup: Control = $CanvasLayer/AudioSettingsPopup

var _comic_timer: float = 0.0
const COMIC_WORDS := ["BONK!", "BOING!", "WHOOPS!", "SPLAT!", "ZAP!", "POW!"]


func _ready() -> void:
	camera.target = player

	GameManager.score_changed.connect(_on_score_changed)
	GameManager.stats_changed.connect(_on_stats_changed)
	GameManager.game_paused_changed.connect(_on_pause_changed)
	GameManager.game_over_triggered.connect(_on_game_over)
	AudioManager.settings_changed.connect(_refresh_hud_controls)

	player.slapstick_performed.connect(_on_slapstick)
	player.obstacle_hit.connect(_on_obstacle_hit)

	pause_btn.pressed.connect(func(): AudioManager.play_sfx("button"); GameManager.set_paused(true))
	sound_btn.pressed.connect(_on_sound_toggle)
	left_btn.pressed.connect(func(): player.switch_lane(-1))
	right_btn.pressed.connect(func(): player.switch_lane(1))
	jump_btn.pressed.connect(func(): player.trigger_jump())

	$CanvasLayer/PauseOverlay/Card/VBox/ResumeBtn.pressed.connect(func(): AudioManager.play_sfx("button"); GameManager.set_paused(false))
	$CanvasLayer/PauseOverlay/Card/VBox/RestartBtn.pressed.connect(func(): AudioManager.play_sfx("button"); _start_new_run())
	$CanvasLayer/PauseOverlay/Card/VBox/SettingsBtn.pressed.connect(func(): AudioManager.play_sfx("button"); audio_popup.visible = true)
	$CanvasLayer/PauseOverlay/Card/VBox/MainMenuBtn.pressed.connect(_go_main_menu)

	$CanvasLayer/GameOverOverlay/Card/VBox/RestartBtn.pressed.connect(func(): AudioManager.play_sfx("button"); _start_new_run())
	$CanvasLayer/GameOverOverlay/Card/VBox/MainMenuBtn.pressed.connect(_go_main_menu)

	audio_popup.visible = false
	_refresh_hud_controls()
	_start_new_run()


func _notification(what: int) -> void:
	if what == NOTIFICATION_WM_GO_BACK_REQUEST:
		if audio_popup.visible:
			audio_popup.visible = false
		elif not GameManager.is_game_over:
			GameManager.set_paused(not get_tree().paused)


func _start_new_run() -> void:
	pause_panel.visible = false
	gameover_panel.visible = false
	comic_popup.visible = false
	GameManager.reset_run()
	road_manager.reset_road()
	ped_manager.reset_spawner()
	player.reset_player()
	player.start_running()
	chaser.start_opening_chase(player)

	# Show humorous opening chase banner briefly
	opening_banner.visible = true
	var tw := create_tween()
	tw.tween_interval(2.4)
	tw.tween_callback(func(): opening_banner.visible = false)


func _process(delta: float) -> void:
	if GameManager.is_running and not GameManager.is_game_over:
		GameManager.advance_run(delta)
		road_manager.update_road(player.global_position.z, delta)
		ped_manager.update_spawner(player.global_position.z)

	if _comic_timer > 0.0:
		_comic_timer -= delta
		if _comic_timer <= 0.0:
			comic_popup.visible = false


func _on_slapstick(_pos: Vector3) -> void:
	camera.trigger_slapstick_bump()
	comic_popup.text = COMIC_WORDS[randi() % COMIC_WORDS.size()] + " +50"
	comic_popup.visible = true
	_comic_timer = 0.65


func _on_obstacle_hit() -> void:
	chaser.on_player_caught()


func _on_score_changed(new_score: int, _best: int) -> void:
	score_label.text = "SCORE: %d" % new_score


func _on_stats_changed(dist: float, spd: float) -> void:
	dist_label.text = "%d m" % int(dist)
	speed_label.text = "%d km/h" % int(spd * 3.2)


func _on_pause_changed(paused: bool) -> void:
	pause_panel.visible = paused


func _on_game_over(final_score: int, dist: float, best: int) -> void:
	go_score_label.text = "Final Score: %d" % final_score
	go_dist_label.text = "Distance: %d m" % int(dist)
	go_best_label.text = "Best Score: %d" % best
	gameover_panel.visible = true


func _on_sound_toggle() -> void:
	AudioManager.set_sound_enabled(not AudioManager.sound_enabled)
	AudioManager.play_sfx("button")


func _refresh_hud_controls() -> void:
	sound_btn.text = "SFX: ON" if AudioManager.sound_enabled else "SFX: OFF"
	mobile_controls.visible = GameManager.show_onscreen_buttons


func _go_main_menu() -> void:
	AudioManager.play_sfx("button")
	get_tree().paused = false
	GameManager.is_running = false
	get_tree().change_scene_to_file("res://scenes/MainMenu.tscn")
