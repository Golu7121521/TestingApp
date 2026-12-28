extends Node

signal settings_changed
signal voice_slot_updated(slot_id: String)

const SETTINGS_PATH := "user://audio_settings.cfg"
const CUSTOM_VOICE_DIR := "user://custom_voices"

const CHASER_SLOT := "chaser"
const MAIN_SLOTS := ["main_1", "main_2", "main_3", "main_4", "main_5"]

const MAX_DURATION := {
	"chaser": 5.0,
	"main_1": 3.0,
	"main_2": 3.0,
	"main_3": 3.0,
	"main_4": 3.0,
	"main_5": 3.0,
}

const DEFAULT_VOICE_PATHS := {
	"chaser": "res://audio/default_chaser_voice.mp3",
	"main_1": "res://audio/default_main_voice_1.mp3",
	"main_2": "res://audio/default_main_voice_2.mp3",
	"main_3": "res://audio/default_main_voice_3.mp3",
	"main_4": "res://audio/default_main_voice_4.mp3",
	"main_5": "res://audio/default_main_voice_5.mp3",
}

const SFX_PATHS := {
	"whoosh": "res://audio/sfx_whoosh.wav",
	"jump": "res://audio/sfx_jump.wav",
	"slapstick": "res://audio/sfx_slapstick.wav",
	"gameover": "res://audio/sfx_gameover.wav",
	"button": "res://audio/sfx_button.wav",
}

var master_volume: float = 0.90
var music_volume: float = 0.65
var sfx_volume: float = 0.85
var voice_volume: float = 1.00
var sound_enabled: bool = true
var music_enabled: bool = true

var custom_voice_names: Dictionary = {}
var _loaded_voices: Dictionary = {}
var _sfx_streams: Dictionary = {}
var _last_main_voice_idx: int = -1
var _was_music_playing_before_pause: bool = false

var _music_player: AudioStreamPlayer
var _sfx_player: AudioStreamPlayer
var _voice_player: AudioStreamPlayer
var _preview_player: AudioStreamPlayer


func _ready() -> void:
	process_mode = Node.PROCESS_MODE_ALWAYS
	DirAccess.make_dir_recursive_absolute(CUSTOM_VOICE_DIR)
	_setup_players()
	_preload_sfx()
	load_settings()
	_reload_all_voices()
	apply_audio_settings()
	start_music()


func _setup_players() -> void:
	_music_player = AudioStreamPlayer.new()
	_music_player.bus = &"Music"
	add_child(_music_player)
	var bgm := load("res://audio/bgm_arcade.wav")
	if bgm is AudioStreamWAV:
		bgm.loop_mode = AudioStreamWAV.LOOP_FORWARD
		bgm.loop_begin = 0
		bgm.loop_end = int(bgm.get_length() * bgm.mix_rate)
	_music_player.stream = bgm

	_sfx_player = AudioStreamPlayer.new()
	_sfx_player.bus = &"SFX"
	add_child(_sfx_player)

	_voice_player = AudioStreamPlayer.new()
	_voice_player.bus = &"Voice"
	add_child(_voice_player)

	_preview_player = AudioStreamPlayer.new()
	_preview_player.bus = &"Voice"
	add_child(_preview_player)


func _preload_sfx() -> void:
	for key in SFX_PATHS.keys():
		var stream := load(SFX_PATHS[key])
		if stream:
			_sfx_streams[key] = stream


func start_music() -> void:
	if music_enabled and _music_player.stream and not _music_player.playing:
		_music_player.play()


func stop_music() -> void:
	if _music_player.playing:
		_music_player.stop()


func on_app_paused() -> void:
	_was_music_playing_before_pause = _music_player.playing
	_music_player.stream_paused = true
	_voice_player.stream_paused = true
	_preview_player.stream_paused = true


func on_app_resumed() -> void:
	_music_player.stream_paused = false
	_voice_player.stream_paused = false
	_preview_player.stream_paused = false
	if _was_music_playing_before_pause and music_enabled and not _music_player.playing:
		_music_player.play()


func apply_audio_settings() -> void:
	_set_bus_volume(&"Master", master_volume, false)
	_set_bus_volume(&"Music", music_volume, not music_enabled)
	_set_bus_volume(&"SFX", sfx_volume, not sound_enabled)
	_set_bus_volume(&"Voice", voice_volume, not sound_enabled)
	if music_enabled:
		start_music()
	else:
		stop_music()
	settings_changed.emit()


func _set_bus_volume(bus_name: StringName, linear_vol: float, muted: bool) -> void:
	var idx := AudioServer.get_bus_index(bus_name)
	if idx == -1:
		return
	AudioServer.set_bus_mute(idx, muted or linear_vol <= 0.001)
	var db := linear_to_db(clampf(linear_vol, 0.001, 1.0))
	AudioServer.set_bus_volume_db(idx, db)


func set_sound_enabled(enabled: bool) -> void:
	sound_enabled = enabled
	if not enabled:
		_voice_player.stop()
		_sfx_player.stop()
	apply_audio_settings()
	save_settings()


func set_music_enabled(enabled: bool) -> void:
	music_enabled = enabled
	apply_audio_settings()
	save_settings()


func set_volumes(master: float, music: float, sfx: float, voice: float) -> void:
	master_volume = clampf(master, 0.0, 1.0)
	music_volume = clampf(music, 0.0, 1.0)
	sfx_volume = clampf(sfx, 0.0, 1.0)
	voice_volume = clampf(voice, 0.0, 1.0)
	apply_audio_settings()
	save_settings()


func play_sfx(sfx_name: String) -> void:
	if not sound_enabled:
		return
	if not _sfx_streams.has(sfx_name):
		return
	_sfx_player.stream = _sfx_streams[sfx_name]
	_sfx_player.play()


func play_chaser_voice() -> void:
	if not sound_enabled:
		return
	var stream := _get_voice_stream(CHASER_SLOT)
	if stream == null:
		return
	# Chaser voice takes priority; stop any overlapping voice clip first
	_voice_player.stop()
	_preview_player.stop()
	_voice_player.stream = stream
	_voice_player.play()


func play_main_voice(slot_index: int = -1) -> void:
	if not sound_enabled:
		return
	# Avoid overlapping voice playback
	if _voice_player.playing:
		return
	var idx := slot_index
	if idx < 0 or idx >= MAIN_SLOTS.size():
		idx = randi() % MAIN_SLOTS.size()
		if idx == _last_main_voice_idx:
			idx = (idx + 1) % MAIN_SLOTS.size()
	_last_main_voice_idx = idx
	var slot_id: String = MAIN_SLOTS[idx]
	var stream := _get_voice_stream(slot_id)
	if stream == null:
		return
	_voice_player.stream = stream
	_voice_player.play()


func preview_voice(slot_id: String) -> void:
	_voice_player.stop()
	_preview_player.stop()
	var stream := _get_voice_stream(slot_id)
	if stream == null:
		return
	_preview_player.stream = stream
	_preview_player.play()


func stop_preview() -> void:
	_preview_player.stop()


func get_voice_display_name(slot_id: String) -> String:
	if custom_voice_names.has(slot_id) and FileAccess.file_exists(_get_custom_path(slot_id)):
		return str(custom_voice_names[slot_id])
	return "Default Audio"


func has_custom_voice(slot_id: String) -> bool:
	return custom_voice_names.has(slot_id) and FileAccess.file_exists(_get_custom_path(slot_id))


func import_custom_voice(slot_id: String, source_path: String) -> Dictionary:
	if not MAX_DURATION.has(slot_id):
		return {"ok": false, "error": "Unknown voice slot."}

	var max_sec: float = float(MAX_DURATION[slot_id])
	var f := FileAccess.open(source_path, FileAccess.READ)
	if f == null:
		return {"ok": false, "error": "Could not read selected file. Please choose a valid MP3 file."}

	var raw_bytes: PackedByteArray = f.get_buffer(f.get_length())
	f.close()

	if raw_bytes.size() < 128:
		return {"ok": false, "error": "File is too small or empty to be a valid MP3."}

	# Validate MP3 signature (ID3 header or MPEG audio frame sync)
	if not _looks_like_mp3(raw_bytes, source_path):
		return {"ok": false, "error": "Unsupported format. Please select an MP3 (.mp3) audio file."}

	var mp3 := AudioStreamMP3.new()
	mp3.data = raw_bytes
	var duration := mp3.get_length()

	if duration <= 0.05:
		return {"ok": false, "error": "Could not decode MP3 audio. Please choose a standard MP3 file."}

	if duration > max_sec + 0.05:
		return {
			"ok": false,
			"error": "Audio is %.1f seconds long. Maximum allowed for this slot is %.0f seconds." % [duration, max_sec]
		}

	# Persist into app private storage (survives restarts & updates)
	DirAccess.make_dir_recursive_absolute(CUSTOM_VOICE_DIR)
	var dest_path := _get_custom_path(slot_id)
	var out_file := FileAccess.open(dest_path, FileAccess.WRITE)
	if out_file == null:
		return {"ok": false, "error": "Failed to save audio file into app storage."}
	out_file.store_buffer(raw_bytes)
	out_file.close()

	var display_name := _extract_display_filename(source_path)
	custom_voice_names[slot_id] = display_name
	_loaded_voices[slot_id] = mp3
	save_settings()
	voice_slot_updated.emit(slot_id)

	return {
		"ok": true,
		"filename": display_name,
		"duration": duration,
	}


func remove_custom_voice(slot_id: String) -> void:
	reset_voice_to_default(slot_id)


func reset_voice_to_default(slot_id: String) -> void:
	var dest_path := _get_custom_path(slot_id)
	if FileAccess.file_exists(dest_path):
		DirAccess.remove_absolute(dest_path)
	custom_voice_names.erase(slot_id)
	_loaded_voices[slot_id] = _load_default_stream(slot_id)
	save_settings()
	voice_slot_updated.emit(slot_id)


func _get_custom_path(slot_id: String) -> String:
	return "%s/%s.mp3" % [CUSTOM_VOICE_DIR, slot_id]


func _reload_all_voices() -> void:
	for slot_id in MAX_DURATION.keys():
		_loaded_voices[slot_id] = _load_voice_from_disk_or_default(slot_id)


func _get_voice_stream(slot_id: String) -> AudioStream:
	if _loaded_voices.has(slot_id) and _loaded_voices[slot_id] != null:
		return _loaded_voices[slot_id]
	var s := _load_voice_from_disk_or_default(slot_id)
	_loaded_voices[slot_id] = s
	return s


func _load_voice_from_disk_or_default(slot_id: String) -> AudioStream:
	var custom_path := _get_custom_path(slot_id)
	if FileAccess.file_exists(custom_path):
		var f := FileAccess.open(custom_path, FileAccess.READ)
		if f != null:
			var bytes := f.get_buffer(f.get_length())
			f.close()
			if bytes.size() >= 128:
				var mp3 := AudioStreamMP3.new()
				mp3.data = bytes
				if mp3.get_length() > 0.05:
					return mp3
		# File was corrupted or invalid — fall back safely
		custom_voice_names.erase(slot_id)
	return _load_default_stream(slot_id)


func _load_default_stream(slot_id: String) -> AudioStream:
	var res_path: String = DEFAULT_VOICE_PATHS.get(slot_id, "")
	if res_path != "" and ResourceLoader.exists(res_path):
		return load(res_path)
	return null


func _looks_like_mp3(data: PackedByteArray, path: String) -> bool:
	# Check ID3v2 header ("ID3")
	if data.size() >= 3 and data[0] == 0x49 and data[1] == 0x44 and data[2] == 0x33:
		return true
	# Scan first 4096 bytes for MPEG frame sync (11 set bits: 0xFF 0xE0)
	var limit := mini(data.size() - 1, 4096)
	for i in range(limit):
		if data[i] == 0xFF and (data[i + 1] & 0xE0) == 0xE0:
			return true
	# Fallback check if path explicitly ends with .mp3
	return path.to_lower().ends_with(".mp3")


func _extract_display_filename(path: String) -> String:
	var decoded := path.uri_decode()
	var parts := decoded.replace("\\", "/").split("/")
	var tail := parts[parts.size() - 1]
	if ":" in tail:
		var colon_parts := tail.split(":")
		tail = colon_parts[colon_parts.size() - 1]
	if tail.is_empty():
		return "Custom Voice.mp3"
	if not tail.to_lower().ends_with(".mp3"):
		tail += ".mp3"
	return tail


func save_settings() -> void:
	var cfg := ConfigFile.new()
	cfg.set_value("audio", "master_volume", master_volume)
	cfg.set_value("audio", "music_volume", music_volume)
	cfg.set_value("audio", "sfx_volume", sfx_volume)
	cfg.set_value("audio", "voice_volume", voice_volume)
	cfg.set_value("audio", "sound_enabled", sound_enabled)
	cfg.set_value("audio", "music_enabled", music_enabled)
	for slot_id in custom_voice_names.keys():
		cfg.set_value("voices", slot_id, custom_voice_names[slot_id])
	cfg.save(SETTINGS_PATH)


func load_settings() -> void:
	var cfg := ConfigFile.new()
	if cfg.load(SETTINGS_PATH) != OK:
		return
	master_volume = float(cfg.get_value("audio", "master_volume", 0.90))
	music_volume = float(cfg.get_value("audio", "music_volume", 0.65))
	sfx_volume = float(cfg.get_value("audio", "sfx_volume", 0.85))
	voice_volume = float(cfg.get_value("audio", "voice_volume", 1.00))
	sound_enabled = bool(cfg.get_value("audio", "sound_enabled", true))
	music_enabled = bool(cfg.get_value("audio", "music_enabled", true))
	if cfg.has_section("voices"):
		for slot_id in cfg.get_section_keys("voices"):
			custom_voice_names[slot_id] = str(cfg.get_value("voices", slot_id, ""))
