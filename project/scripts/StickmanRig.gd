class_name StickmanRig
extends Node3D

@export var role: String = "hero" # "hero", "chaser", "pedestrian"

var anim_state: String = "idle"
var anim_time: float = 0.0
var _slap_timer: float = 0.0

var root_pivot: Node3D
var torso_mesh: MeshInstance3D
var head_pivot: Node3D
var head_mesh: MeshInstance3D
var hat_holder: Node3D
var left_arm_pivot: Node3D
var right_arm_pivot: Node3D
var left_leg_pivot: Node3D
var right_leg_pivot: Node3D
var left_arm_mesh: MeshInstance3D
var right_arm_mesh: MeshInstance3D
var left_leg_mesh: MeshInstance3D
var right_leg_mesh: MeshInstance3D

const PEDESTRIAN_STYLES := [
	{
		"name": "Business",
		"skin": Color(1.0, 0.84, 0.68),
		"shirt": Color(0.18, 0.24, 0.38),
		"pants": Color(0.14, 0.16, 0.22),
		"hat": Color(0.12, 0.14, 0.18),
		"hat_type": "fedora",
	},
	{
		"name": "Jogger",
		"skin": Color(0.95, 0.76, 0.58),
		"shirt": Color(0.95, 0.28, 0.36),
		"pants": Color(0.20, 0.22, 0.26),
		"hat": Color(0.98, 0.85, 0.22),
		"hat_type": "headband",
	},
	{
		"name": "Tourist",
		"skin": Color(0.88, 0.66, 0.48),
		"shirt": Color(0.15, 0.78, 0.68),
		"pants": Color(0.86, 0.76, 0.52),
		"hat": Color(0.96, 0.86, 0.48),
		"hat_type": "sunhat",
	},
	{
		"name": "Chef",
		"skin": Color(1.0, 0.86, 0.74),
		"shirt": Color(0.96, 0.96, 0.98),
		"pants": Color(0.22, 0.22, 0.24),
		"hat": Color(0.98, 0.98, 1.0),
		"hat_type": "chef",
	},
	{
		"name": "Skater",
		"skin": Color(0.76, 0.54, 0.38),
		"shirt": Color(0.62, 0.28, 0.92),
		"pants": Color(0.18, 0.36, 0.62),
		"hat": Color(0.98, 0.48, 0.12),
		"hat_type": "beanie",
	},
	{
		"name": "Punk",
		"skin": Color(0.98, 0.82, 0.66),
		"shirt": Color(0.16, 0.16, 0.18),
		"pants": Color(0.28, 0.14, 0.34),
		"hat": Color(0.15, 0.92, 0.38),
		"hat_type": "mohawk",
	},
]


func _ready() -> void:
	_build_rig()
	if role == "hero":
		apply_hero_style()
	elif role == "chaser":
		apply_chaser_style()
	else:
		apply_pedestrian_style(0)


func _make_mat(col: Color, roughness: float = 0.65) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = col
	m.roughness = roughness
	return m


func _make_capsule(radius: float, height: float, mat: Material) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var cap := CapsuleMesh.new()
	cap.radius = radius
	cap.height = height
	cap.radial_segments = 10
	cap.rings = 4
	mi.mesh = cap
	mi.material_override = mat
	return mi


func _build_rig() -> void:
	root_pivot = Node3D.new()
	add_child(root_pivot)

	# Torso
	torso_mesh = _make_capsule(0.20, 0.66, _make_mat(Color(0.2, 0.6, 0.98)))
	torso_mesh.position = Vector3(0, 1.06, 0)
	root_pivot.add_child(torso_mesh)

	# Head
	head_pivot = Node3D.new()
	head_pivot.position = Vector3(0, 1.56, 0)
	root_pivot.add_child(head_pivot)

	head_mesh = MeshInstance3D.new()
	var sph := SphereMesh.new()
	sph.radius = 0.22
	sph.height = 0.44
	sph.radial_segments = 12
	sph.rings = 6
	head_mesh.mesh = sph
	head_mesh.material_override = _make_mat(Color(1.0, 0.86, 0.32))
	head_pivot.add_child(head_mesh)

	# Expressive cartoon eyes (facing -Z forward)
	var eye_mat := _make_mat(Color(0.08, 0.08, 0.12), 0.2)
	var white_mat := _make_mat(Color(1, 1, 1), 0.3)
	for side in [-1.0, 1.0]:
		var eye_bg := MeshInstance3D.new()
		var s1 := SphereMesh.new()
		s1.radius = 0.048
		s1.height = 0.096
		eye_bg.mesh = s1
		eye_bg.material_override = white_mat
		eye_bg.position = Vector3(side * 0.075, 0.03, -0.185)
		head_pivot.add_child(eye_bg)

		var pupil := MeshInstance3D.new()
		var s2 := SphereMesh.new()
		s2.radius = 0.025
		s2.height = 0.05
		pupil.mesh = s2
		pupil.material_override = eye_mat
		pupil.position = Vector3(side * 0.075, 0.03, -0.22)
		head_pivot.add_child(pupil)

	# Hat / accessory holder
	hat_holder = Node3D.new()
	hat_holder.position = Vector3(0, 0.16, 0)
	head_pivot.add_child(hat_holder)

	# Arms
	left_arm_pivot = Node3D.new()
	left_arm_pivot.position = Vector3(-0.27, 1.32, 0)
	root_pivot.add_child(left_arm_pivot)
	left_arm_mesh = _make_capsule(0.07, 0.56, _make_mat(Color(1.0, 0.86, 0.32)))
	left_arm_mesh.position = Vector3(0, -0.22, 0)
	left_arm_pivot.add_child(left_arm_mesh)

	right_arm_pivot = Node3D.new()
	right_arm_pivot.position = Vector3(0.27, 1.32, 0)
	root_pivot.add_child(right_arm_pivot)
	right_arm_mesh = _make_capsule(0.07, 0.56, _make_mat(Color(1.0, 0.86, 0.32)))
	right_arm_mesh.position = Vector3(0, -0.22, 0)
	right_arm_pivot.add_child(right_arm_mesh)

	# Legs
	left_leg_pivot = Node3D.new()
	left_leg_pivot.position = Vector3(-0.11, 0.74, 0)
	root_pivot.add_child(left_leg_pivot)
	left_leg_mesh = _make_capsule(0.085, 0.68, _make_mat(Color(0.14, 0.22, 0.45)))
	left_leg_mesh.position = Vector3(0, -0.32, 0)
	left_leg_pivot.add_child(left_leg_mesh)

	right_leg_pivot = Node3D.new()
	right_leg_pivot.position = Vector3(0.11, 0.74, 0)
	root_pivot.add_child(right_leg_pivot)
	right_leg_mesh = _make_capsule(0.085, 0.68, _make_mat(Color(0.14, 0.22, 0.45)))
	right_leg_mesh.position = Vector3(0, -0.32, 0)
	right_leg_pivot.add_child(right_leg_mesh)


func _clear_hats() -> void:
	for c in hat_holder.get_children():
		c.queue_free()


func apply_hero_style() -> void:
	_clear_hats()
	var skin := _make_mat(Color(1.0, 0.86, 0.28))
	var shirt := _make_mat(Color(0.98, 0.36, 0.14))
	var pants := _make_mat(Color(0.12, 0.42, 0.92))
	head_mesh.material_override = skin
	left_arm_mesh.material_override = skin
	right_arm_mesh.material_override = skin
	torso_mesh.material_override = shirt
	left_leg_mesh.material_override = pants
	right_leg_mesh.material_override = pants

	# Fun red backward sports cap for hero recognition
	var cap := MeshInstance3D.new()
	var bm := BoxMesh.new()
	bm.size = Vector3(0.36, 0.12, 0.36)
	cap.mesh = bm
	cap.material_override = _make_mat(Color(0.95, 0.18, 0.22))
	cap.position = Vector3(0, 0.06, 0)
	hat_holder.add_child(cap)

	var brim := MeshInstance3D.new()
	var brim_m := BoxMesh.new()
	brim_m.size = Vector3(0.30, 0.04, 0.18)
	brim.mesh = brim_m
	brim.material_override = _make_mat(Color(0.98, 0.86, 0.18))
	brim.position = Vector3(0, 0.02, 0.22)
	hat_holder.add_child(brim)


func apply_chaser_style() -> void:
	_clear_hats()
	var skin := _make_mat(Color(1.0, 0.78, 0.62))
	var uniform := _make_mat(Color(0.10, 0.22, 0.56))
	var pants := _make_mat(Color(0.06, 0.10, 0.24))
	head_mesh.material_override = skin
	torso_mesh.material_override = uniform
	left_arm_mesh.material_override = uniform
	right_arm_mesh.material_override = uniform
	left_leg_mesh.material_override = pants
	right_leg_mesh.material_override = pants

	# Attach police cap GLB if available, fallback to primitive cap
	if ResourceLoader.exists("res://models/police_cap.glb"):
		var cap_scene: PackedScene = load("res://models/police_cap.glb")
		if cap_scene:
			var inst := cap_scene.instantiate()
			inst.position = Vector3(0, 0.02, 0)
			hat_holder.add_child(inst)
			return

	var cap := MeshInstance3D.new()
	var bm := BoxMesh.new()
	bm.size = Vector3(0.40, 0.15, 0.40)
	cap.mesh = bm
	cap.material_override = uniform
	hat_holder.add_child(cap)


func apply_pedestrian_style(style_index: int) -> void:
	_clear_hats()
	var s: Dictionary = PEDESTRIAN_STYLES[style_index % PEDESTRIAN_STYLES.size()]
	var skin_mat := _make_mat(s["skin"])
	var shirt_mat := _make_mat(s["shirt"])
	var pants_mat := _make_mat(s["pants"])
	var hat_mat := _make_mat(s["hat"])

	head_mesh.material_override = skin_mat
	left_arm_mesh.material_override = shirt_mat
	right_arm_mesh.material_override = shirt_mat
	torso_mesh.material_override = shirt_mat
	left_leg_mesh.material_override = pants_mat
	right_leg_mesh.material_override = pants_mat

	var hat_mesh := MeshInstance3D.new()
	var hat_type: String = s["hat_type"]
	if hat_type == "chef":
		var cyl := CylinderMesh.new()
		cyl.top_radius = 0.22
		cyl.bottom_radius = 0.16
		cyl.height = 0.32
		hat_mesh.mesh = cyl
		hat_mesh.position = Vector3(0, 0.16, 0)
	elif hat_type == "sunhat":
		var cyl := CylinderMesh.new()
		cyl.top_radius = 0.36
		cyl.bottom_radius = 0.38
		cyl.height = 0.05
		hat_mesh.mesh = cyl
		hat_mesh.position = Vector3(0, 0.04, 0)
	elif hat_type == "mohawk":
		var bm := BoxMesh.new()
		bm.size = Vector3(0.08, 0.24, 0.34)
		hat_mesh.mesh = bm
		hat_mesh.position = Vector3(0, 0.12, 0)
	elif hat_type == "headband":
		var cyl := CylinderMesh.new()
		cyl.top_radius = 0.23
		cyl.bottom_radius = 0.23
		cyl.height = 0.07
		hat_mesh.mesh = cyl
		hat_mesh.position = Vector3(0, -0.05, 0)
	else:
		var bm := BoxMesh.new()
		bm.size = Vector3(0.36, 0.14, 0.36)
		hat_mesh.mesh = bm
		hat_mesh.position = Vector3(0, 0.06, 0)
	hat_mesh.material_override = hat_mat
	hat_holder.add_child(hat_mesh)


func play_animation(state_name: String) -> void:
	anim_state = state_name
	if state_name == "slapstick":
		_slap_timer = 0.36


func _process(delta: float) -> void:
	anim_time += delta
	if _slap_timer > 0.0:
		_slap_timer -= delta
		if _slap_timer <= 0.0 and anim_state == "slapstick":
			anim_state = "run"

	var t := anim_time
	match anim_state:
		"run":
			var s := sin(t * 14.0)
			root_pivot.position.y = absf(s) * 0.14
			root_pivot.rotation = Vector3(-0.14, 0.0, 0.0)
			left_leg_pivot.rotation = Vector3(s * 0.95, 0.0, 0.0)
			right_leg_pivot.rotation = Vector3(-s * 0.95, 0.0, 0.0)
			left_arm_pivot.rotation = Vector3(-s * 0.85, 0.0, 0.15)
			right_arm_pivot.rotation = Vector3(s * 0.85, 0.0, -0.15)
			head_pivot.rotation = Vector3(0.08, sin(t * 7.0) * 0.08, 0.0)
		"chase":
			var s := sin(t * 16.0)
			root_pivot.position.y = absf(s) * 0.16
			root_pivot.rotation = Vector3(-0.22, 0.0, 0.0)
			left_leg_pivot.rotation = Vector3(s * 1.05, 0.0, 0.0)
			right_leg_pivot.rotation = Vector3(-s * 1.05, 0.0, 0.0)
			left_arm_pivot.rotation = Vector3(-s * 0.85, 0.0, 0.2)
			# Right arm raised shaking in comical pursuit
			right_arm_pivot.rotation = Vector3(-2.3 + sin(t * 18.0) * 0.35, 0.0, -0.25)
			head_pivot.rotation = Vector3(0.15, sin(t * 12.0) * 0.12, 0.0)
		"jump":
			root_pivot.position.y = 0.08
			root_pivot.rotation = Vector3(-0.1, 0.0, 0.0)
			left_leg_pivot.rotation = Vector3(-0.75, 0.0, 0.1)
			right_leg_pivot.rotation = Vector3(0.45, 0.0, -0.1)
			left_arm_pivot.rotation = Vector3(-2.4, 0.0, 0.45)
			right_arm_pivot.rotation = Vector3(-2.4, 0.0, -0.45)
			head_pivot.rotation = Vector3(-0.1, 0.0, 0.0)
		"slapstick":
			var p := clampf(1.0 - (_slap_timer / 0.36), 0.0, 1.0)
			var swing := sin(p * PI)
			root_pivot.position.y = swing * 0.16
			root_pivot.rotation = Vector3(-0.18, swing * 0.45, 0.0)
			right_arm_pivot.rotation = Vector3(-1.6, -swing * 1.8, -0.9)
			left_arm_pivot.rotation = Vector3(0.4, 0.0, 0.5)
			var run_s := sin(t * 14.0)
			left_leg_pivot.rotation = Vector3(run_s * 0.85, 0.0, 0.0)
			right_leg_pivot.rotation = Vector3(-run_s * 0.85, 0.0, 0.0)
			head_pivot.rotation = Vector3(0.0, -swing * 0.3, 0.0)
		"walk":
			var s := sin(t * 6.5)
			root_pivot.position.y = absf(s) * 0.05
			root_pivot.rotation = Vector3.ZERO
			left_leg_pivot.rotation = Vector3(s * 0.48, 0.0, 0.0)
			right_leg_pivot.rotation = Vector3(-s * 0.48, 0.0, 0.0)
			left_arm_pivot.rotation = Vector3(-s * 0.35, 0.0, 0.1)
			right_arm_pivot.rotation = Vector3(s * 0.35, 0.0, -0.1)
			head_pivot.rotation = Vector3(0.0, sin(t * 2.0) * 0.15, 0.0)
		"wave":
			root_pivot.position.y = sin(t * 3.0) * 0.03
			root_pivot.rotation = Vector3.ZERO
			left_leg_pivot.rotation = Vector3.ZERO
			right_leg_pivot.rotation = Vector3.ZERO
			left_arm_pivot.rotation = Vector3(0.0, 0.0, 0.15)
			right_arm_pivot.rotation = Vector3(-2.6, 0.0, -0.35 + sin(t * 10.0) * 0.35)
			head_pivot.rotation = Vector3(0.0, sin(t * 3.0) * 0.2, 0.0)
		"knockback":
			# Exaggerated cartoon flailing limbs while tumbling
			var s := sin(t * 24.0)
			left_arm_pivot.rotation = Vector3(-2.5 + s * 0.5, 0.0, 0.8)
			right_arm_pivot.rotation = Vector3(-2.5 - s * 0.5, 0.0, -0.8)
			left_leg_pivot.rotation = Vector3(s * 0.9, 0.0, 0.35)
			right_leg_pivot.rotation = Vector3(-s * 0.9, 0.0, -0.35)
			head_pivot.rotation = Vector3(0.25, s * 0.4, 0.0)
		_:
			# Idle
			root_pivot.position.y = sin(t * 3.2) * 0.04
			root_pivot.rotation = Vector3.ZERO
			left_leg_pivot.rotation = Vector3.ZERO
			right_leg_pivot.rotation = Vector3.ZERO
			left_arm_pivot.rotation = Vector3(sin(t * 2.0) * 0.1, 0.0, 0.15)
			right_arm_pivot.rotation = Vector3(-sin(t * 2.0) * 0.1, 0.0, -0.15)
			head_pivot.rotation = Vector3(0.0, sin(t * 1.6) * 0.18, 0.0)
