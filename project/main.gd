extends Node3D
const LANES := [-2.2, 0.0, 2.2]
const SLOTS := ["chaser","hero1","hero2","hero3","hero4","hero5"]
var state := "menu"
var lane := 1
var speed := 10.0
var dist := 0.0
var score := 0
var best := 0
var vy := 0.0
var t := 0.0
var gap := 0.0
var touch := Vector2.ZERO
var cfg := ConfigFile.new()
var vol := {"Master":0.8,"Music":0.6,"SFX":0.8,"Voice":1.0,"sound":1.0,"music":1.0}
var hero: Node3D
var chaser: Node3D
var peds := []
var blocks := []
var road := []
var ui: CanvasLayer
var hud: Label
var voice := AudioStreamPlayer.new()
var sfx := AudioStreamPlayer.new()
var music := AudioStreamPlayer.new()

func _ready():
	randomize()
	cfg.load("user://save.cfg")
	best = cfg.get_value("game","best",0)
	for k in vol: vol[k] = cfg.get_value("audio",k,vol[k])
	for p in [[voice,"Voice"],[sfx,"SFX"],[music,"Music"]]:
		AudioServer.add_bus()
		AudioServer.set_bus_name(AudioServer.bus_count-1,p[1])
		p[0].bus = p[1]
		add_child(p[0])
	music.stream = tune([262,330,392,330,294,349,440,349],0.22,true)
	apply_audio()
	music.play()
	var env := WorldEnvironment.new()
	env.environment = Environment.new()
	env.environment.background_mode = Environment.BG_COLOR
	env.environment.background_color = Color("8fd3ff")
	env.environment.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	env.environment.ambient_light_color = Color.WHITE
	env.environment.ambient_light_energy = 0.45
	add_child(env)
	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-55,30,0)
	add_child(sun)
	var cam := Camera3D.new()
	cam.position = Vector3(0,5,8)
	cam.rotation_degrees.x = -22
	cam.keep_aspect = Camera3D.KEEP_WIDTH
	cam.fov = 55
	add_child(cam)
	for i in 8: road.append(segment(i))
	hero = stickman(Color("ff7a1a"))
	chaser = stickman(Color("1d3fbf"))
	box(chaser,Vector3(0.6,0.2,0.6),Vector3(0,2.25,0),Color("101b4d"))
	for i in 14: peds.append({"n":stickman(Color.from_hsv(i/14.0,0.7,0.9)),"v":Vector3.ZERO})
	for i in 5:
		var b := Node3D.new()
		add_child(b)
		box(b,Vector3(1.7,0.8,0.5),Vector3(0,0.4,0),Color("e02f2f"))
		box(b,Vector3(1.72,0.2,0.52),Vector3(0,0.55,0),Color.WHITE)
		blocks.append(b)
	ui = CanvasLayer.new()
	add_child(ui)
	menu()

func mat(c: Color) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	return m

func shape(parent: Node, mesh: Mesh, pos: Vector3, c: Color) -> MeshInstance3D:
	var m := MeshInstance3D.new()
	m.mesh = mesh
	m.material_override = mat(c)
	m.position = pos
	parent.add_child(m)
	return m

func box(p: Node, size: Vector3, pos: Vector3, c: Color):
	var b := BoxMesh.new()
	b.size = size
	return shape(p,b,pos,c)

func ball(p: Node, r: float, pos: Vector3, c: Color):
	var s := SphereMesh.new()
	s.radius = r
	s.height = r*2
	s.radial_segments = 12
	s.rings = 6
	return shape(p,s,pos,c)

func stickman(c: Color) -> Node3D:
	var n := Node3D.new()
	add_child(n)
	box(n,Vector3(0.5,0.7,0.3),Vector3(0,1.25,0),c)
	ball(n,0.33,Vector3(0,1.95,0),Color("ffd2a6"))
	for x in [-0.09,0.09]: ball(n,0.05,Vector3(x*1.3,2.0,-0.3),Color.BLACK)
	var limbs := []
	for d in [[-0.15,0.9],[0.15,0.9],[-0.35,1.55],[0.35,1.55]]:
		var j := Node3D.new()
		j.position = Vector3(d[0],d[1],0)
		n.add_child(j)
		box(j,Vector3(0.16,0.85,0.16),Vector3(0,-0.42,0),c.darkened(0.3))
		limbs.append(j)
	n.set_meta("limbs",limbs)
	return n

func animate(n: Node3D, amp: float, offset := 0.0):
	var l: Array = n.get_meta("limbs")
	var s := sin(t*12+offset)*amp
	for i in 4: l[i].rotation.x = s if i in [0,3] else -s

func segment(i: int) -> Node3D:
	var n := Node3D.new()
	n.position.z = -i*12+12
	add_child(n)
	box(n,Vector3(7,0.2,12),Vector3(0,-0.1,0),Color("454a55"))
	for x in [-1.1,1.1]:
		for z in [-3,3]: box(n,Vector3(0.12,0.02,2.5),Vector3(x,0.01,z),Color.WHITE)
	for s in [-1,1]:
		box(n,Vector3(3,0.3,12),Vector3(s*5,-0.05,0),Color("b9b2a6"))
		var h := randf_range(3,9)
		box(n,Vector3(3,h,8),Vector3(s*8,h/2,randf_range(-2,2)),Color.from_hsv(randf(),0.4,0.85))
		box(n,Vector3(0.3,1.4,0.3),Vector3(s*4.2,0.7,3),Color("7a4a25"))
		ball(n,0.8,Vector3(s*4.2,1.9,3),Color("3d9b45"))
		box(n,Vector3(0.12,3.4,0.12),Vector3(s*3.8,1.7,-3),Color("333333"))
		ball(n,0.22,Vector3(s*3.8,3.4,-3),Color("fff3a0"))
	return n

func tune(notes: Array, step: float, loop := false) -> AudioStreamWAV:
	var data := PackedByteArray()
	var count := int(22050*step)
	for f in notes:
		for i in count:
			data.resize(data.size()+2)
			data.encode_s16(data.size()-2,int(sin(TAU*f*i/22050.0)*6000*(1.0-float(i)/count)))
	var w := AudioStreamWAV.new()
	w.format = AudioStreamWAV.FORMAT_16_BITS
	w.mix_rate = 22050
	w.data = data
	if loop:
		w.loop_mode = AudioStreamWAV.LOOP_FORWARD
		w.loop_end = data.size()/2
	return w

func load_mp3(path: String) -> AudioStreamMP3:
	var bytes := FileAccess.get_file_as_bytes(path)
	if bytes.is_empty(): return null
	var s := AudioStreamMP3.new()
	s.data = bytes
	return s if s.get_length() > 0 else null

func speak(slot: String, force := false):
	if voice.playing and not force: return
	var s: AudioStream = load_mp3("user://%s.mp3" % slot)
	if s == null: s = tune([180,150,180] if slot=="chaser" else [500,700],0.15)
	voice.stream = s
	voice.play()

func apply_audio():
	for k in ["Master","Music","SFX","Voice"]:
		var on: float = vol.sound if k=="Master" else (vol.music if k=="Music" else 1.0)
		AudioServer.set_bus_volume_db(AudioServer.get_bus_index(k),linear_to_db(vol[k]*on*0.9))
	for k in vol: cfg.set_value("audio",k,vol[k])
	cfg.save("user://save.cfg")

func panel(title: String) -> VBoxContainer:
	for c in ui.get_children(): c.queue_free()
	var v := VBoxContainer.new()
	ui.add_child(v)
	v.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT,Control.PRESET_MODE_MINSIZE,40)
	v.add_theme_constant_override("separation",14)
	label(v,title,54)
	return v

func label(p: Node, s: String, size := 30) -> Label:
	var l := Label.new()
	l.text = s
	l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	l.add_theme_font_size_override("font_size",size)
	l.add_theme_constant_override("outline_size",8)
	l.add_theme_color_override("font_outline_color",Color.BLACK)
	p.add_child(l)
	return l

func button(p: Node, s: String, f: Callable) -> Button:
	var b := Button.new()
	b.text = s
	b.custom_minimum_size.y = 80
	b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	b.add_theme_font_size_override("font_size",32)
	b.pressed.connect(f)
	p.add_child(b)
	return b

func reset():
	lane = 1
	speed = 10.0
	dist = 0.0
	score = 0
	vy = 0.0
	gap = 0.0
	hero.position = Vector3.ZERO
	chaser.position = Vector3(0,0,3.5)
	for p in peds: hide_item(p.n)
	for b in blocks: hide_item(b)

func hide_item(n: Node3D):
	n.visible = false
	n.position = Vector3(0,0,50)
	n.rotation = Vector3.ZERO

func menu():
	state = "menu"
	reset()
	hero.rotation.y = PI
	chaser.visible = false
	var v := panel("FUNNY RUNNER")
	var space := Control.new()
	space.size_flags_vertical = Control.SIZE_EXPAND_FILL
	v.add_child(space)
	button(v,"PLAY",start)
	toggle(v,"sound","Sound")
	toggle(v,"music","Music")
	button(v,"Audio Settings",settings.bind(menu))
	button(v,"Instructions",info.bind("Swipe left or right to change lanes. Swipe up to jump red barriers. Bump into people for points. Do not hit barriers!"))
	button(v,"Credits",info.bind("Made with Godot Engine (MIT license). All shapes and sounds are generated by the game."))

func toggle(v: Node, key: String, title: String):
	var b := button(v,"",func(): pass)
	var show := func(): b.text = "%s: %s" % [title,"ON" if vol[key]>0 else "OFF"]
	show.call()
	b.pressed.connect(func():
		vol[key] = 1.0-vol[key]
		apply_audio()
		show.call())

func info(text: String):
	var v := panel("INFO")
	label(v,text)
	button(v,"Back",menu)

func settings(back: Callable):
	var v := panel("AUDIO")
	var scroll := ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	v.add_child(scroll)
	var list := VBoxContainer.new()
	list.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	scroll.add_child(list)
	for k in ["Master","Music","SFX","Voice"]:
		label(list,k+" Volume")
		var s := HSlider.new()
		s.max_value = 1.0
		s.step = 0.05
		s.value = vol[k]
		s.custom_minimum_size.y = 50
		s.value_changed.connect(func(x):
			vol[k] = x
			apply_audio())
		list.add_child(s)
	for slot in SLOTS:
		var file: String = cfg.get_value("files",slot,"Default")
		label(list,"%s (max %ds): %s" % [slot.capitalize(),5 if slot=="chaser" else 3,file],26)
		var row := HBoxContainer.new()
		list.add_child(row)
		button(row,"Choose",pick.bind(slot,back))
		button(row,"Preview",speak.bind(slot,true))
		button(row,"Remove",remove.bind(slot,back))
	button(list,"Reset All to Default",func():
		for s in SLOTS: remove(s,back))
	button(v,"Back",back)

func remove(slot: String, back: Callable):
	DirAccess.remove_absolute("user://%s.mp3" % slot)
	cfg.set_value("files",slot,"Default")
	cfg.save("user://save.cfg")
	settings(back)

func message(text: String, back: Callable):
	var d := AcceptDialog.new()
	d.dialog_text = text
	ui.add_child(d)
	d.confirmed.connect(settings.bind(back))
	d.popup_centered()

func pick(slot: String, back: Callable):
	if not DisplayServer.has_feature(DisplayServer.FEATURE_NATIVE_DIALOG_FILE):
		message("No file picker on this device.",back)
		return
	DisplayServer.file_dialog_show("Choose MP3","","",false,DisplayServer.FILE_DIALOG_MODE_OPEN_FILE,PackedStringArray(["*.mp3;MP3 audio;audio/mpeg"]),
		func(ok: bool, paths: PackedStringArray, _i: int):
			if ok and paths.size() > 0: import_file.call_deferred(slot,paths[0],back))

func import_file(slot: String, path: String, back: Callable):
	var s := load_mp3(path)
	var limit := 5.0 if slot=="chaser" else 3.0
	if s == null:
		message("That is not a valid MP3 file.",back)
	elif s.get_length() > limit+0.05:
		message("Too long: %.1f s. The limit is %d s." % [s.get_length(),limit],back)
	else:
		var f := FileAccess.open("user://%s.mp3" % slot,FileAccess.WRITE)
		if f == null:
			message("Could not save the file.",back)
			return
		f.store_buffer(s.data)
		f.close()
		cfg.set_value("files",slot,path.get_file().uri_decode())
		cfg.save("user://save.cfg")
		settings(back)

func start():
	reset()
	hero.rotation.y = 0
	chaser.visible = true
	resume()
	speak("chaser",true)

func resume():
	state = "play"
	for c in ui.get_children(): c.queue_free()
	hud = label(ui,"",30)
	hud.position = Vector2(20,50)
	var b := button(ui,"II",pause)
	b.set_anchors_and_offsets_preset(Control.PRESET_TOP_RIGHT,Control.PRESET_MODE_MINSIZE,30)

func pause():
	if state != "play" and state != "pause": return
	state = "pause"
	var v := panel("PAUSED")
	button(v,"Resume",resume)
	button(v,"Restart",start)
	button(v,"Settings",settings.bind(pause))
	button(v,"Main Menu",menu)

func game_over():
	state = "over"
	best = max(best,score)
	cfg.set_value("game","best",best)
	cfg.save("user://save.cfg")
	var v := panel("GAME OVER")
	label(v,"Score: %d\nDistance: %d m\nBest: %d" % [score,dist,best],40)
	button(v,"Restart",start)
	button(v,"Main Menu",menu)

func spawn():
	var order := [0,1,2]
	order.shuffle()
	for b in blocks:
		if not b.visible and randf() < min(0.3+dist/2000.0,0.75):
			b.visible = true
			b.position = Vector3(LANES[order[0]],0,-60)
			break
	var want := 2 if dist > 300 and randf() < 0.5 else 1
	for p in peds:
		if want == 0: break
		if not p.n.visible:
			p.n.visible = true
			p.n.position = Vector3(LANES[order[want]],0,-60)
			p.n.rotation = Vector3(0,PI,0)
			p.v = Vector3.ZERO
			want -= 1

func _process(delta: float):
	if state == "pause" or state == "over": return
	t += delta
	if state == "menu":
		animate(hero,0.1)
		return
	speed = min(10.0+dist*0.012,24.0)
	var move := speed*delta
	dist += move
	gap -= move
	if gap <= 0:
		spawn()
		gap = max(16.0-dist/150.0,11.0)
	for r in road:
		r.position.z += move
		if r.position.z > 24: r.position.z -= 96
	hero.position.x = move_toward(hero.position.x,LANES[lane],14*delta)
	vy -= 25*delta
	hero.position.y = max(hero.position.y+vy*delta,0.0)
	animate(hero,0.9)
	chaser.position.x = lerp(chaser.position.x,hero.position.x,3*delta)
	chaser.position.z = min(3.5+dist*0.02,6.0)
	animate(chaser,0.9,1.5)
	for b in blocks:
		if not b.visible: continue
		b.position.z += move
		if abs(b.position.z) < 0.5 and abs(b.position.x-hero.position.x) < 1.1 and hero.position.y < 0.7:
			game_over()
			return
		if b.position.z > 10: hide_item(b)
	for p in peds:
		var n: Node3D = p.n
		if not n.visible: continue
		n.position.z += move
		if p.v == Vector3.ZERO:
			animate(n,0.25,n.get_instance_id()%7)
			if abs(n.position.z) < 0.7 and abs(n.position.x-hero.position.x) < 1.0 and hero.position.y < 1.2:
				p.v = Vector3(randf_range(-6,6),10,-speed-8)
				score += 100
				sfx.stream = tune([220,110],0.08)
				sfx.play()
				speak("hero%d" % randi_range(1,5))
		else:
			p.v.y -= 20*delta
			n.position += p.v*delta
			n.rotation += Vector3(9,5,7)*delta
		if n.position.z > 10 or n.position.y < -3: hide_item(n)
	hud.text = "Score %d\n%d m\n%d km/h" % [score,dist,speed*3.6]

func _unhandled_input(e):
	if state != "play": return
	if e is InputEventScreenTouch:
		if e.pressed: touch = e.position
		else:
			var d: Vector2 = e.position-touch
			if d.y < -60 and abs(d.y) > abs(d.x): jump()
			elif abs(d.x) > 60: lane = clampi(lane+int(sign(d.x)),0,2)
	elif e.is_action_pressed("ui_left"): lane = max(lane-1,0)
	elif e.is_action_pressed("ui_right"): lane = min(lane+1,2)
	elif e.is_action_pressed("ui_up"): jump()

func jump():
	if hero.position.y == 0: vy = 9.0

func _notification(what):
	if what == NOTIFICATION_APPLICATION_PAUSED:
		if state == "play": pause()
	elif what == NOTIFICATION_WM_GO_BACK_REQUEST:
		if state == "play": pause()
		elif state == "menu" and ui.get_child(0).get_child(0).text == "FUNNY RUNNER": get_tree().quit()
		elif state == "pause": resume()
		else: menu()
