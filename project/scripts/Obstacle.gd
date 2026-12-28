class_name Obstacle
extends Node3D

@onready var hit_area: Area3D = $HitArea
@onready var visual_root: Node3D = $VisualRoot

var in_use: bool = false


func _ready() -> void:
	deactivate()


func activate(pos: Vector3, variant: int) -> void:
	in_use = true
	visible = true
	global_position = pos
	hit_area.monitoring = true
	hit_area.monitorable = true
	_build_visual(variant % 3)


func deactivate() -> void:
	in_use = false
	visible = false
	hit_area.monitoring = false
	hit_area.monitorable = false
	global_position = Vector3(0.0, -50.0, 100.0)


func _build_visual(variant: int) -> void:
	for c in visual_root.get_children():
		c.queue_free()

	if variant == 0 and ResourceLoader.exists("res://models/traffic_cone.glb"):
		var cone_scene: PackedScene = load("res://models/traffic_cone.glb")
		if cone_scene:
			for x_off in [-0.55, 0.0, 0.55]:
				var c_inst := cone_scene.instantiate()
				c_inst.position = Vector3(x_off, 0.0, 0.0)
				visual_root.add_child(c_inst)
			return

	if variant == 1:
		# Yellow/Red Road Barrier
		var bar := MeshInstance3D.new()
		var bm := BoxMesh.new()
		bm.size = Vector3(1.85, 0.85, 0.35)
		bar.mesh = bm
		var mat := StandardMaterial3D.new()
		mat.albedo_color = Color(0.96, 0.22, 0.16)
		bar.material_override = mat
		bar.position = Vector3(0, 0.52, 0)
		visual_root.add_child(bar)

		var stripe := MeshInstance3D.new()
		var sm := BoxMesh.new()
		sm.size = Vector3(1.88, 0.22, 0.38)
		stripe.mesh = sm
		var smat := StandardMaterial3D.new()
		smat.albedo_color = Color(1.0, 0.88, 0.16)
		stripe.material_override = smat
		stripe.position = Vector3(0, 0.62, 0)
		visual_root.add_child(stripe)
	else:
		# Cartoon City Trash Bin
		var bin := MeshInstance3D.new()
		var cyl := CylinderMesh.new()
		cyl.top_radius = 0.45
		cyl.bottom_radius = 0.38
		cyl.height = 0.95
		bin.mesh = cyl
		var mat := StandardMaterial3D.new()
		mat.albedo_color = Color(0.18, 0.62, 0.34)
		bin.material_override = mat
		bin.position = Vector3(0, 0.48, 0)
		visual_root.add_child(bin)
