extends Node3D
## Slap Runner - a simple 3D endless runner.

const LANES := [-2.0, 0.0, 2.0]
const GRAVITY := 24.0
const JUMP_SPEED := 8.5
const HURDLE_CLEAR_HEIGHT := 0.95
const MAX_CHASERS := 30
const TILE_LENGTH := 60.0
const TILE_COUNT := 4
const ROW_GAP_MIN := 9.0
const ROW_GAP_MAX := 13.0
const SPAWN_AHEAD := 110.0
const DESPAWN_BEHIND := 12.0
const SAVE_PATH := "user://best_score.cfg"

const RED := Color(0.9, 0.12, 0.12)
const RED_DARK := Color(0.6, 0.05, 0.05)

const CHAT_LINES := [
    "Did you see that?!",
    "Traffic is crazy today.",
    "Lunch was amazing!",
    "Ugh, Mondays...",
    "Nice weather, huh?",
    "Wait, what was that?",
    "Look at that guy!",
    "I'm so late for work!",
    "Can you believe this?",
    "Coffee first, always.",
]
const SMACK_TEXTS := ["SMACK!", "WHAP!", "BAM!", "SLAP!"]
const POW_TEXTS := ["POW!", "BAP!", "THWACK!", "BAM!"]

# Set before a restart so the loading screen is skipped on reload.
static var skip_loading := false

var state := "loading"
var speed := 14.0
var distance := 0.0
var slaps := 0
var coins := 0
var best := 0
var run_time := 0.0
var lane := 1
var player_x := 0.0
var jump_y := 0.0
var jump_vel := 0.0
var touch_start := Vector2.ZERO
var loading_progress := 0.0
var next_row_z := -30.0

var world_items: Array = []
var chasers: Array = []
var tiles: Array = []

var player: Node3D
var camera: Camera3D
var world_root: Node3D
var shake_tween: Tween
var rng := RandomNumberGenerator.new()

var ui: CanvasLayer
var loading_panel: Control
var progress_bar: ProgressBar
var progress_label: Label
var play_button: Button
var hud_label: Label
var game_over_panel: Control
var game_over_label: Label


func _ready() -> void:
    rng.randomize()
    _load_best()
    _build_environment()
    _build_world()
    _build_player()
    _build_ui()
    if skip_loading:
        skip_loading = false
        start_game()
    else:
        state = "loading"


func _process(delta: float) -> void:
    match state:
        "loading":
            _update_loading(delta)
        "playing":
            _update_playing(delta)
        "dying":
            _update_dying(delta)


# ---------------------------------------------------------------- BUILD

func _build_environment() -> void:
    var env := Environment.new()
    env.background_mode = Environment.BG_COLOR
    env.background_color = Color(0.55, 0.8, 1.0)
    env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
    env.ambient_light_color = Color(1, 1, 1)
    env.ambient_light_energy = 0.9
    var we := WorldEnvironment.new()
    we.environment = env
    add_child(we)

    var sun := DirectionalLight3D.new()
    sun.rotation_degrees = Vector3(-55, 30, 0)
    sun.shadow_enabled = false
    add_child(sun)

    camera = Camera3D.new()
    camera.fov = 70.0
    add_child(camera)


func _build_world() -> void:
    world_root = Node3D.new()
    add_child(world_root)
    for i in TILE_COUNT:
        var tile := Node3D.new()
        tile.position = Vector3(0.0, 0.0, -TILE_LENGTH * 0.5 - i * TILE_LENGTH)
        world_root.add_child(tile)
        _add_box(tile, Vector3(80.0, 0.2, TILE_LENGTH), Vector3(0, -0.15, 0), Color(0.35, 0.68, 0.35))
        _add_box(tile, Vector3(6.0, 0.2, TILE_LENGTH), Vector3(0, -0.1, 0), Color(0.22, 0.22, 0.26))
        _add_box(tile, Vector3(3.0, 0.2, TILE_LENGTH), Vector3(-4.5, 0.0, 0), Color(0.72, 0.72, 0.7))
        _add_box(tile, Vector3(3.0, 0.2, TILE_LENGTH), Vector3(4.5, 0.0, 0), Color(0.72, 0.72, 0.7))
        for x in [-1.0, 1.0]:
            for d in 10:
                _add_box(tile, Vector3(0.12, 0.02, 3.0), Vector3(x, 0.02, -TILE_LENGTH * 0.5 + 3.0 + d * 6.0), Color.WHITE)
        tiles.append(tile)


func _build_player() -> void:
    player = make_human(RED, RED_DARK, RED)
    world_root.add_child(player)


func _build_ui() -> void:
    ui = CanvasLayer.new()
    add_child(ui)

    # Loading + menu screen
    loading_panel = _full_rect_control()
    ui.add_child(loading_panel)

    var bg := ColorRect.new()
    bg.color = Color(0.07, 0.09, 0.16)
    bg.set_anchors_preset(Control.PRESET_FULL_RECT)
    loading_panel.add_child(bg)

    var box := VBoxContainer.new()
    box.set_anchors_preset(Control.PRESET_FULL_RECT)
    box.alignment = BoxContainer.ALIGNMENT_CENTER
    box.add_theme_constant_override("separation", 28)
    loading_panel.add_child(box)

    box.add_child(_make_label("SLAP RUNNER", 72, Color(1, 0.3, 0.25)))
    box.add_child(_make_label("Swipe left / right : change lane\nSwipe up : jump\nSlap the people you pass.\nDon't crash into objects!", 30, Color.WHITE))

    progress_bar = ProgressBar.new()
    progress_bar.max_value = 100.0
    progress_bar.custom_minimum_size = Vector2(480, 40)
    progress_bar.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
    box.add_child(progress_bar)

    progress_label = _make_label("Loading... 0%", 30, Color.WHITE)
    box.add_child(progress_label)

    play_button = _make_button("PLAY", Vector2(320, 110))
    play_button.visible = false
    play_button.pressed.connect(start_game)
    box.add_child(play_button)

    # HUD
    hud_label = _make_label("", 40, Color.WHITE)
    hud_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_LEFT
    hud_label.position = Vector2(24, 24)
    hud_label.add_theme_color_override("font_outline_color", Color.BLACK)
    hud_label.add_theme_constant_override("outline_size", 10)
    hud_label.visible = false
    ui.add_child(hud_label)

    # Game over screen
    game_over_panel = _full_rect_control()
    game_over_panel.visible = false
    ui.add_child(game_over_panel)

    var dim := ColorRect.new()
    dim.color = Color(0, 0, 0, 0.6)
    dim.set_anchors_preset(Control.PRESET_FULL_RECT)
    game_over_panel.add_child(dim)

    var gbox := VBoxContainer.new()
    gbox.set_anchors_preset(Control.PRESET_FULL_RECT)
    gbox.alignment = BoxContainer.ALIGNMENT_CENTER
    gbox.add_theme_constant_override("separation", 28)
    game_over_panel.add_child(gbox)

    gbox.add_child(_make_label("GAME OVER", 80, Color(1, 0.3, 0.25)))
    game_over_label = _make_label("", 36, Color.WHITE)
    gbox.add_child(game_over_label)
    var restart := _make_button("RESTART", Vector2(320, 110))
    restart.pressed.connect(_on_restart_pressed)
    gbox.add_child(restart)


func _full_rect_control() -> Control:
    var c := Control.new()
    c.set_anchors_preset(Control.PRESET_FULL_RECT)
    return c


func _make_label(text: String, font_size: int, color: Color) -> Label:
    var l := Label.new()
    l.text = text
    l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
    l.add_theme_font_size_override("font_size", font_size)
    l.add_theme_color_override("font_color", color)
    return l


func _make_button(text: String, min_size: Vector2) -> Button:
    var b := Button.new()
    b.text = text
    b.custom_minimum_size = min_size
    b.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
    b.add_theme_font_size_override("font_size", 44)
    return b


# ---------------------------------------------------------------- MODELS

func _mat(color: Color) -> StandardMaterial3D:
    var m := StandardMaterial3D.new()
    m.albedo_color = color
    m.roughness = 0.9
    return m


func _add_box(parent: Node, size: Vector3, pos: Vector3, color: Color) -> MeshInstance3D:
    var mi := MeshInstance3D.new()
    var mesh := BoxMesh.new()
    mesh.size = size
    mi.mesh = mesh
    mi.material_override = _mat(color)
    mi.position = pos
    parent.add_child(mi)
    return mi


func _add_sphere(parent: Node, radius: float, pos: Vector3, color: Color) -> MeshInstance3D:
    var mi := MeshInstance3D.new()
    var mesh := SphereMesh.new()
    mesh.radius = radius
    mesh.height = radius * 2.0
    mi.mesh = mesh
    mi.material_override = _mat(color)
    mi.position = pos
    parent.add_child(mi)
    return mi


func _limb(limb_name: String, pivot_pos: Vector3, length: float, color: Color) -> Node3D:
    var pivot := Node3D.new()
    pivot.name = limb_name
    pivot.position = pivot_pos
    var mi := MeshInstance3D.new()
    var cap := CapsuleMesh.new()
    cap.radius = 0.11
    cap.height = length
    mi.mesh = cap
    mi.material_override = _mat(color)
    mi.position = Vector3(0, -length * 0.5, 0)
    pivot.add_child(mi)
    return pivot


# Low-poly human made only of primitives, so it's light on the phone.
func make_human(shirt: Color, pants: Color, skin: Color) -> Node3D:
    var root := Node3D.new()
    _add_box(root, Vector3(0.6, 0.7, 0.35), Vector3(0, 1.35, 0), shirt)
    _add_sphere(root, 0.22, Vector3(0, 1.95, 0), skin)
    root.add_child(_limb("ArmL", Vector3(-0.42, 1.65, 0), 0.6, shirt))
    root.add_child(_limb("ArmR", Vector3(0.42, 1.65, 0), 0.6, shirt))
    root.add_child(_limb("LegL", Vector3(-0.17, 0.95, 0), 0.95, pants))
    root.add_child(_limb("LegR", Vector3(0.17, 0.95, 0), 0.95, pants))
    return root


func animate_legs(human: Node3D, t: float) -> void:
    var s := sin(t)
    var leg_l := human.get_node_or_null("LegL") as Node3D
    var leg_r := human.get_node_or_null("LegR") as Node3D
    var arm_l := human.get_node_or_null("ArmL") as Node3D
    var arm_r := human.get_node_or_null("ArmR") as Node3D
    if leg_l:
        leg_l.rotation.x = s * 0.7
    if leg_r:
        leg_r.rotation.x = -s * 0.7
    if arm_l:
        arm_l.rotation.x = -s * 0.5
    if arm_r:
        arm_r.rotation.x = s * 0.5


func animate_punch(human: Node3D, t: float) -> void:
    var arm_l := human.get_node_or_null("ArmL") as Node3D
    var arm_r := human.get_node_or_null("ArmR") as Node3D
    if arm_l:
        arm_l.rotation.x = -1.4 + sin(t) * 0.7
    if arm_r:
        arm_r.rotation.x = -1.4 - sin(t) * 0.7


# ---------------------------------------------------------------- SPAWNING

func _spawn_ahead() -> void:
    while next_row_z > player.position.z - SPAWN_AHEAD:
        _spawn_row(next_row_z)
        next_row_z -= rng.randf_range(ROW_GAP_MIN, ROW_GAP_MAX)


func _spawn_row(z: float) -> void:
    var lanes := [0, 1, 2]
    lanes.shuffle()

    var blocked := 1
    if distance > 150.0 and rng.randf() < 0.5:
        blocked = 2
    elif rng.randf() < 0.3:
        blocked = 2

    for i in blocked:
        var l: int = lanes[i]
        if rng.randf() < 0.5:
            _spawn_crate(l, z)
        else:
            _spawn_hurdle(l, z)

    for i in range(blocked, 3):
        var l2: int = lanes[i]
        var roll := rng.randf()
        if roll < 0.4:
            for k in 3:
                _spawn_coin(l2, z - k * 2.0)
        elif roll < 0.7:
            _spawn_pedestrian(l2, z)

    _spawn_building(-10.5, z)
    _spawn_building(10.5, z)


func _spawn_crate(l: int, z: float) -> void:
    var n := _add_box(world_root, Vector3(1.2, 1.2, 1.2), Vector3(LANES[l], 0.6, z), Color(0.6, 0.4, 0.2))
    world_items.append({"node": n, "kind": "crate"})


func _spawn_hurdle(l: int, z: float) -> void:
    var n := _add_box(world_root, Vector3(1.4, 0.8, 0.3), Vector3(LANES[l], 0.4, z), Color(1, 0.85, 0.2))
    world_items.append({"node": n, "kind": "hurdle"})


func _spawn_coin(l: int, z: float) -> void:
    var n := _add_sphere(world_root, 0.22, Vector3(LANES[l], 0.9, z), Color(1, 0.8, 0.1))
    world_items.append({"node": n, "kind": "coin"})


func _spawn_pedestrian(l: int, z: float) -> void:
    var shirt := Color.from_hsv(rng.randf(), 0.5, 0.85)
    var pants := Color.from_hsv(rng.randf(), 0.4, 0.4)
    var skin := Color(0.95, 0.8, 0.65).darkened(rng.randf() * 0.3)
    var root := make_human(shirt, pants, skin)
    root.position = Vector3(LANES[l], 0.0, z)
    world_root.add_child(root)

    var bubble := Label3D.new()
    bubble.text = CHAT_LINES[rng.randi() % CHAT_LINES.size()]
    bubble.font_size = 40
    bubble.pixel_size = 0.009
    bubble.outline_size = 10
    bubble.billboard = BaseMaterial3D.BILLBOARD_ENABLED
    bubble.position = Vector3(0, 2.5, 0)
    bubble.visible = rng.randf() < 0.6
    root.add_child(bubble)

    world_items.append({
        "node": root,
        "kind": "ped",
        "bubble": bubble,
        "chat_timer": rng.randf_range(0.5, 3.0),
    })


func _spawn_building(x: float, z: float) -> void:
    var h := rng.randf_range(5.0, 14.0)
    var color := Color.from_hsv(rng.randf(), 0.25, 0.75)
    var n := _add_box(world_root, Vector3(6.0, h, 8.0), Vector3(x, h * 0.5, z), color)
    world_items.append({"node": n, "kind": "decor"})


# ---------------------------------------------------------------- UPDATE

func _update_loading(delta: float) -> void:
    loading_progress = minf(loading_progress + delta * 40.0, 100.0)
    progress_bar.value = loading_progress
    if loading_progress < 100.0:
        progress_label.text = "Loading... %d%%" % int(loading_progress)
    else:
        progress_label.text = "Ready!"
        play_button.visible = true
        state = "menu"


func start_game() -> void:
    loading_panel.visible = false
    game_over_panel.visible = false
    hud_label.visible = true
    state = "playing"


func _update_playing(delta: float) -> void:
    speed = minf(14.0 + distance * 0.012, 30.0)
    distance += speed * delta
    player.position.z = -distance
    player_x = lerpf(player_x, LANES[lane], minf(delta * 12.0, 1.0))
    player.position.x = player_x

    if jump_vel != 0.0 or jump_y > 0.0:
        jump_vel -= GRAVITY * delta
        jump_y += jump_vel * delta
        if jump_y <= 0.0:
            jump_y = 0.0
            jump_vel = 0.0
    player.position.y = jump_y

    run_time += delta * speed * 0.9
    animate_legs(player, run_time)
    _animate_world(delta)

    _recycle_tiles()
    _spawn_ahead()
    _check_collisions()
    if state != "playing":
        return

    _update_chasers(delta)
    _cleanup_items()
    _update_camera(delta)
    hud_label.text = "Score: %d\nCrowd: %d   Coins: %d" % [_score(), chasers.size(), coins]


func _update_dying(delta: float) -> void:
    run_time += delta * 16.0
    for c in chasers:
        animate_punch(c["node"], run_time)
    _update_camera(delta)


func _animate_world(delta: float) -> void:
    for item in world_items:
        var n: Node3D = item["node"]
        if item["kind"] == "coin":
            n.rotation.y += delta * 4.0
        elif item["kind"] == "ped":
            item["chat_timer"] -= delta
            if item["chat_timer"] <= 0.0:
                item["chat_timer"] = rng.randf_range(2.0, 4.0)
                var bubble: Label3D = item["bubble"]
                bubble.text = CHAT_LINES[rng.randi() % CHAT_LINES.size()]
                bubble.visible = rng.randf() < 0.6


func _recycle_tiles() -> void:
    var span := TILE_LENGTH * TILE_COUNT
    for tile in tiles:
        if tile.position.z > player.position.z + TILE_LENGTH:
            tile.position.z -= span


func _check_collisions() -> void:
    for item in world_items.duplicate():
        var n: Node3D = item["node"]
        if not is_instance_valid(n):
            continue
        if absf(n.position.z - player.position.z) > 1.0:
            continue
        var dx := absf(n.position.x - player_x)
        var kind: String = item["kind"]
        if kind == "crate" and dx < 0.85:
            _die()
            return
        elif kind == "hurdle" and dx < 0.85 and jump_y < HURDLE_CLEAR_HEIGHT:
            _die()
            return
        elif kind == "coin" and dx < 0.9:
            _collect_coin(item)
        elif kind == "ped" and dx < 0.9:
            _slap(item)


func _collect_coin(item: Dictionary) -> void:
    world_items.erase(item)
    coins += 1
    var n: Node3D = item["node"]
    n.queue_free()


func _slap(item: Dictionary) -> void:
    world_items.erase(item)
    slaps += 1
    var n: Node3D = item["node"]
    _float_text(n.position, SMACK_TEXTS[rng.randi() % SMACK_TEXTS.size()], Color(1, 0.9, 0.2))
    if chasers.size() < MAX_CHASERS:
        var bubble: Label3D = item["bubble"]
        bubble.text = "OW!"
        bubble.visible = true
        bubble.modulate = Color(1, 0.3, 0.3)
        chasers.append({"node": n})
    else:
        n.queue_free()


func _update_chasers(delta: float) -> void:
    for i in chasers.size():
        var n: Node3D = chasers[i]["node"]
        var col := i % 3
        var rank := floori(i / 3.0)
        var target := Vector3(player_x + (col - 1) * 1.0, 0.0, player.position.z + 2.2 + rank * 0.9)
        n.position = n.position.lerp(target, minf(delta * 7.0, 1.0))
        animate_legs(n, run_time + i * 0.6)


func _cleanup_items() -> void:
    for item in world_items.duplicate():
        var n: Node3D = item["node"]
        if n.position.z > player.position.z + DESPAWN_BEHIND:
            n.queue_free()
            world_items.erase(item)


func _update_camera(delta: float) -> void:
    var target_x := player_x * 0.6
    camera.position.x = lerpf(camera.position.x, target_x, minf(delta * 8.0, 1.0))
    camera.position.y = 4.2
    camera.position.z = player.position.z + 7.0
    camera.look_at(Vector3(camera.position.x * 0.5, 1.0, player.position.z - 6.0), Vector3.UP)


func _float_text(pos: Vector3, text: String, color: Color) -> void:
    var lbl := Label3D.new()
    lbl.text = text
    lbl.font_size = 72
    lbl.pixel_size = 0.01
    lbl.outline_size = 14
    lbl.modulate = color
    lbl.billboard = BaseMaterial3D.BILLBOARD_ENABLED
    lbl.no_depth_test = true
    world_root.add_child(lbl)
    lbl.position = pos + Vector3(0, 2.5, 0)
    var tw := create_tween()
    tw.set_parallel(true)
    tw.tween_property(lbl, "position:y", lbl.position.y + 1.2, 0.7)
    tw.tween_property(lbl, "modulate:a", 0.0, 0.7)
    get_tree().create_timer(0.8).timeout.connect(lbl.queue_free)


# ---------------------------------------------------------------- INPUT

func _unhandled_input(event: InputEvent) -> void:
    if state != "playing":
        return
    if event.is_action_pressed("ui_left"):
        _change_lane(-1)
    elif event.is_action_pressed("ui_right"):
        _change_lane(1)
    elif event.is_action_pressed("ui_up"):
        _jump()
    elif event is InputEventScreenTouch:
        if event.pressed:
            touch_start = event.position
        else:
            _handle_swipe(event.position - touch_start)


func _handle_swipe(d: Vector2) -> void:
    if d.length() < 40.0:
        return
    if absf(d.x) > absf(d.y):
        _change_lane(1 if d.x > 0.0 else -1)
    elif d.y < 0.0:
        _jump()


func _change_lane(dir: int) -> void:
    lane = clampi(lane + dir, 0, 2)


func _jump() -> void:
    if jump_y == 0.0 and jump_vel == 0.0:
        jump_vel = JUMP_SPEED


# ---------------------------------------------------------------- DEATH / END

func _die() -> void:
    state = "dying"
    shake_tween = create_tween().set_loops()
    shake_tween.tween_property(player, "rotation:z", 0.25, 0.08)
    shake_tween.tween_property(player, "rotation:z", -0.25, 0.08)

    # Every person behind the runner rushes in and beats him up.
    for i in chasers.size():
        var n: Node3D = chasers[i]["node"]
        var target := player.position + Vector3(rng.randf_range(-1.0, 1.0), 0.0, rng.randf_range(0.2, 1.0))
        var tw := create_tween()
        tw.tween_interval(i * 0.04)
        tw.tween_property(n, "position", target, 0.35).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)
        tw.tween_callback(_float_text.bind(target, POW_TEXTS[rng.randi() % POW_TEXTS.size()], Color(1, 0.35, 0.2)))

    get_tree().create_timer(2.2).timeout.connect(_show_game_over)


func _show_game_over() -> void:
    if shake_tween:
        shake_tween.kill()
    state = "over"
    hud_label.visible = false
    var s := _score()
    if s > best:
        best = s
        _save_best()
    game_over_label.text = "Score: %d\nBest: %d\nSlaps: %d   Coins: %d\nCrowd: %d" % [s, best, slaps, coins, chasers.size()]
    game_over_panel.visible = true


func _on_restart_pressed() -> void:
    skip_loading = true
    get_tree().reload_current_scene()


func _score() -> int:
    return int(distance) + slaps * 15 + coins * 5


# ---------------------------------------------------------------- SAVE

func _load_best() -> void:
    var cfg := ConfigFile.new()
    if cfg.load(SAVE_PATH) == OK:
        best = int(cfg.get_value("score", "best", 0))


func _save_best() -> void:
    var cfg := ConfigFile.new()
    cfg.set_value("score", "best", best)
    cfg.save(SAVE_PATH)
