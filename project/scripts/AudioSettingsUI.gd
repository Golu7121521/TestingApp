extends ColorRect

@onready var master_slider: HSlider = $Panel/Margin/Scroll/VBox/MasterSlider
@onready var music_slider: HSlider = $Panel/Margin/Scroll/VBox/MusicSlider
@onready var sfx_slider: HSlider = $Panel/Margin/Scroll/VBox/SfxSlider
@onready var voice_slider: HSlider = $Panel/Margin/Scroll/VBox/VoiceSlider
@onready var sound_toggle: CheckButton = $Panel/Margin/Scroll/VBox/SoundToggle
@onready var music_toggle: CheckButton = $Panel/Margin/Scroll/VBox/MusicToggle
@onready var buttons_toggle: CheckButton = $Panel/Margin/Scroll/VBox/ButtonsToggle
@onready var status_label: Label = $Panel/Margin/Scroll/VBox/StatusLabel
@onready var voice_slots_box: VBoxContainer = $Panel/Margin/Scroll/VBox/VoiceSlotsBox
@onready var close_btn: Button = $Panel/Margin/Scroll/VBox/HeaderRow/CloseBtn

var _file_dialog: FileDialog
var _active_pick_slot: String = ""
var _slot_labels: Dictionary = {}


func _ready() -> void:
	process_mode = Node.PROCESS_MODE_ALWAYS
	_setup_file_dialog()
	_build_voice_slot_rows()
	_sync_from_managers()

	master_slider.value_changed.connect(_on_slider_changed)
	music_slider.value_changed.connect(_on_slider_changed)
	sfx_slider.value_changed.connect(_on_slider_changed)
	voice_slider.value_changed.connect(_on_slider_changed)
	sound_toggle.toggled.connect(func(v): AudioManager.set_sound_enabled(v))
	music_toggle.toggled.connect(func(v): AudioManager.set_music_enabled(v))
	buttons_toggle.toggled.connect(func(v): GameManager.show_onscreen_buttons = v; GameManager.save_data(); AudioManager.settings_changed.emit())
	close_btn.pressed.connect(func(): AudioManager.stop_preview(); AudioManager.play_sfx("button"); visible = false)

	AudioManager.voice_slot_updated.connect(_refresh_slot_label)
	AudioManager.settings_changed.connect(_sync_from_managers)


func _setup_file_dialog() -> void:
	_file_dialog = FileDialog.new()
	_file_dialog.file_mode = FileDialog.FILE_MODE_OPEN_FILE
	# ACCESS_FILESYSTEM + use_native_dialog = true uses Android Storage Access Framework (SAF)
	# in Godot 4.6 without requiring MANAGE_EXTERNAL_STORAGE or READ_EXTERNAL_STORAGE!
	_file_dialog.access = FileDialog.ACCESS_FILESYSTEM
	_file_dialog.use_native_dialog = true
	_file_dialog.title = "Select MP3 Voice Clip"
	_file_dialog.filters = PackedStringArray(["*.mp3 ; MP3 Audio Files"])
	_file_dialog.file_selected.connect(_on_file_selected)
	add_child(_file_dialog)


func _build_voice_slot_rows() -> void:
	for c in voice_slots_box.get_children():
		c.queue_free()
	_slot_labels.clear()

	_add_slot_card(AudioManager.CHASER_SLOT, "Chaser Character Voice (MP3, Max 5s)")
	for i in range(AudioManager.MAIN_SLOTS.size()):
		var sid: String = AudioManager.MAIN_SLOTS[i]
		_add_slot_card(sid, "Main Character Slapstick Clip #%d (MP3, Max 3s)" % (i + 1))


func _add_slot_card(slot_id: String, title_text: String) -> void:
	var card := PanelContainer.new()
	var vbox := VBoxContainer.new()
	vbox.add_theme_constant_override("separation", 6)
	card.add_child(vbox)

	var title := Label.new()
	title.text = title_text
	title.add_theme_font_size_override("font_size", 20)
	vbox.add_child(title)

	var file_lbl := Label.new()
	file_lbl.text = "Selected: " + AudioManager.get_voice_display_name(slot_id)
	file_lbl.add_theme_font_size_override("font_size", 16)
	file_lbl.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	vbox.add_child(file_lbl)
	_slot_labels[slot_id] = file_lbl

	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 8)
	vbox.add_child(row)

	var pick_btn := Button.new()
	pick_btn.text = "Pick MP3"
	pick_btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	pick_btn.custom_minimum_size = Vector2(0, 48)
	pick_btn.pressed.connect(func(): _open_picker(slot_id))
	row.add_child(pick_btn)

	var prev_btn := Button.new()
	prev_btn.text = "Preview"
	prev_btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	prev_btn.custom_minimum_size = Vector2(0, 48)
	prev_btn.pressed.connect(func(): AudioManager.preview_voice(slot_id))
	row.add_child(prev_btn)

	var rem_btn := Button.new()
	rem_btn.text = "Remove"
	rem_btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	rem_btn.custom_minimum_size = Vector2(0, 48)
	rem_btn.pressed.connect(func(): _on_remove_slot(slot_id))
	row.add_child(rem_btn)

	var rst_btn := Button.new()
	rst_btn.text = "Default"
	rst_btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	rst_btn.custom_minimum_size = Vector2(0, 48)
	rst_btn.pressed.connect(func(): _on_reset_slot(slot_id))
	row.add_child(rst_btn)

	voice_slots_box.add_child(card)


func _open_picker(slot_id: String) -> void:
	AudioManager.play_sfx("button")
	_active_pick_slot = slot_id
	_file_dialog.popup_centered_ratio(0.85)


func _on_file_selected(path: String) -> void:
	if _active_pick_slot.is_empty():
		return
	var res := AudioManager.import_custom_voice(_active_pick_slot, path)
	if res.get("ok", false):
		_set_status("Saved '%s' (%.1fs)!" % [res["filename"], res["duration"]], Color(0.35, 0.96, 0.45))
	else:
		_set_status("Error: " + str(res.get("error", "Invalid MP3 file.")), Color(1.0, 0.36, 0.36))


func _on_remove_slot(slot_id: String) -> void:
	AudioManager.play_sfx("button")
	AudioManager.remove_custom_voice(slot_id)
	_set_status("Custom audio removed. Reverted to default.", Color(0.98, 0.85, 0.35))


func _on_reset_slot(slot_id: String) -> void:
	AudioManager.play_sfx("button")
	AudioManager.reset_voice_to_default(slot_id)
	_set_status("Reset to default audio.", Color(0.55, 0.88, 1.0))


func _refresh_slot_label(slot_id: String) -> void:
	if _slot_labels.has(slot_id):
		var lbl: Label = _slot_labels[slot_id]
		lbl.text = "Selected: " + AudioManager.get_voice_display_name(slot_id)


func _set_status(msg: String, col: Color) -> void:
	status_label.text = msg
	status_label.modulate = col


func _sync_from_managers() -> void:
	master_slider.set_value_no_signal(AudioManager.master_volume)
	music_slider.set_value_no_signal(AudioManager.music_volume)
	sfx_slider.set_value_no_signal(AudioManager.sfx_volume)
	voice_slider.set_value_no_signal(AudioManager.voice_volume)
	sound_toggle.set_pressed_no_signal(AudioManager.sound_enabled)
	music_toggle.set_pressed_no_signal(AudioManager.music_enabled)
	buttons_toggle.set_pressed_no_signal(GameManager.show_onscreen_buttons)


func _on_slider_changed(_val: float) -> void:
	AudioManager.set_volumes(master_slider.value, music_slider.value, sfx_slider.value, voice_slider.value)
