extends Control

@onready var preview_rig: StickmanRig = $MainVBox/PreviewContainer/SubViewport/PreviewWorld/PreviewRig
@onready var best_score_label: Label = $MainVBox/BestScoreLabel
@onready var sound_btn: Button = $MainVBox/QuickRow/SoundBtn
@onready var music_btn: Button = $MainVBox/QuickRow/MusicBtn
@onready var audio_popup: Control = $AudioSettingsPopup
@onready var instructions_popup: Control = $InstructionsPopup
@onready var credits_popup: Control = $CreditsPopup


func _ready() -> void:
	get_tree().paused = false
	GameManager.is_running = false

	preview_rig.role = "hero"
	preview_rig.play_animation("run")

	$MainVBox/PlayBtn.pressed.connect(_on_play_pressed)
	sound_btn.pressed.connect(_on_sound_pressed)
	music_btn.pressed.connect(_on_music_pressed)
	$MainVBox/VoiceSettingsBtn.pressed.connect(func(): AudioManager.play_sfx("button"); audio_popup.visible = true)
	$MainVBox/InfoRow/InstructionsBtn.pressed.connect(func(): AudioManager.play_sfx("button"); instructions_popup.visible = true)
	$MainVBox/InfoRow/CreditsBtn.pressed.connect(func(): AudioManager.play_sfx("button"); credits_popup.visible = true)

	AudioManager.settings_changed.connect(_refresh_buttons)
	audio_popup.visible = false
	instructions_popup.visible = false
	credits_popup.visible = false
	best_score_label.text = "BEST SCORE: %d" % GameManager.best_score
	_refresh_buttons()


func _process(delta: float) -> void:
	if preview_rig:
		preview_rig.rotation.y += delta * 0.9


func _notification(what: int) -> void:
	if what == NOTIFICATION_WM_GO_BACK_REQUEST:
		if audio_popup.visible:
			audio_popup.visible = false
		elif instructions_popup.visible:
			instructions_popup.visible = false
		elif credits_popup.visible:
			credits_popup.visible = false


func _on_play_pressed() -> void:
	AudioManager.play_sfx("button")
	get_tree().change_scene_to_file("res://scenes/Gameplay.tscn")


func _on_sound_pressed() -> void:
	AudioManager.set_sound_enabled(not AudioManager.sound_enabled)
	AudioManager.play_sfx("button")


func _on_music_pressed() -> void:
	AudioManager.set_music_enabled(not AudioManager.music_enabled)
	AudioManager.play_sfx("button")


func _refresh_buttons() -> void:
	sound_btn.text = "SOUND: ON" if AudioManager.sound_enabled else "SOUND: OFF"
	music_btn.text = "MUSIC: ON" if AudioManager.music_enabled else "MUSIC: OFF"
