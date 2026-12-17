extends Node3D
# Cidade em Movimento v3.1 — endless runner 3D (Godot 4.8, C.R Software)
# Personagem humano animado (Quaternius, CC0), veiculos proporcionais
# detalhados, cidade 3D (predios Kenney, CC0). Ver LEIA-ME.md.

const LANES := [-3.5, 0.0, 3.5]
const SEG_LEN := 20.0
const SEG_COUNT := 9

var state := "menu"
var speed := 11.0
var distance := 0.0
var coins := 0
var score := 0
var record := 0
var lane := 1
var player_x := 0.0
var player_y := 0.0
var vy := 0.0
var sliding := 0.0
var spawn_t := 0.0
var coin_t := 0.0
var rng := RandomNumberGenerator.new()

var player: Node3D
var anim: AnimationPlayer
var anim_run := ""
var anim_jump := ""
var anim_death := ""
var anim_roll := ""
var camera: Camera3D
var segments: Array = []
var obstacles: Array = []
var coin_nodes: Array = []
var building_scenes: Array = []
var tree_scene: PackedScene
var coin_scene: PackedScene
var truck_scenes: Array = []

var hud_label: Label
var menu_panel: PanelContainer
var over_panel: PanelContainer
var over_label: Label
var pause_btn: Button
var touch_start := Vector2.ZERO
var sound_on := true
var music_player: AudioStreamPlayer
var sfx_players: Array = []
var sfx_index := 0
var sfx_streams := {}
var sound_btn_menu: Button
var sound_btn_pause: Button
var pause_panel: PanelContainer
var count_label: Label
var countdown := 0.0
var count_step := -1
var preview := false
var preview_frames := 0

func mat(c: Color, rough := 0.85, metal := 0.0, emission := 0.0) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.roughness = rough
	m.metallic = metal
	if emission > 0.0:
		m.emission_enabled = true
		m.emission = c
		m.emission_energy_multiplier = emission
	return m

func box(parent: Node3D, size: Vector3, pos: Vector3, material: Material) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var bm := BoxMesh.new()
	bm.size = size
	bm.material = material
	mi.mesh = bm
	mi.position = pos
	parent.add_child(mi)
	return mi

func cyl(parent: Node3D, radius: float, height: float, pos: Vector3, material: Material, rot := Vector3.ZERO) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var cm := CylinderMesh.new()
	cm.top_radius = radius
	cm.bottom_radius = radius
	cm.height = height
	cm.radial_segments = 20
	cm.material = material
	mi.mesh = cm
	mi.position = pos
	mi.rotation = rot
	parent.add_child(mi)
	return mi

func sphere(parent: Node3D, radius: float, pos: Vector3, material: Material) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var sm := SphereMesh.new()
	sm.radius = radius
	sm.height = radius * 2.0
	sm.radial_segments = 20
	sm.rings = 12
	sm.material = material
	mi.mesh = sm
	mi.position = pos
	parent.add_child(mi)
	return mi

func extrude(parent: Node3D, pts: Array, width: float, material: Material) -> MeshInstance3D:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var n := pts.size()
	var hw := width * 0.5
	for side in [-hw, hw]:
		for i in range(1, n - 1):
			var a: Vector2 = pts[0]
			var b: Vector2 = pts[i]
			var c: Vector2 = pts[i + 1]
			if side > 0:
				st.add_vertex(Vector3(a.x, a.y, side))
				st.add_vertex(Vector3(b.x, b.y, side))
				st.add_vertex(Vector3(c.x, c.y, side))
			else:
				st.add_vertex(Vector3(a.x, a.y, side))
				st.add_vertex(Vector3(c.x, c.y, side))
				st.add_vertex(Vector3(b.x, b.y, side))
	for i in n:
		var a: Vector2 = pts[i]
		var b: Vector2 = pts[(i + 1) % n]
		var v1 := Vector3(a.x, a.y, -hw)
		var v2 := Vector3(b.x, b.y, -hw)
		var v3 := Vector3(b.x, b.y, hw)
		var v4 := Vector3(a.x, a.y, hw)
		st.add_vertex(v1); st.add_vertex(v2); st.add_vertex(v3)
		st.add_vertex(v1); st.add_vertex(v3); st.add_vertex(v4)
	st.generate_normals()
	var mi := MeshInstance3D.new()
	mi.mesh = st.commit()
	mi.material_override = material
	parent.add_child(mi)
	return mi

func aabb_of(node: Node) -> AABB:
	var result := AABB()
	var first := true
	var stack: Array = [node]
	while not stack.is_empty():
		var nd: Node = stack.pop_back()
		if nd is MeshInstance3D:
			var mi := nd as MeshInstance3D
			var world: AABB = mi.global_transform * mi.get_aabb()
			if first:
				result = world
				first = false
			else:
				result = result.merge(world)
		for ch in nd.get_children():
			stack.append(ch)
	return result

func scaled_instance(scene: PackedScene, target_h: float) -> Node3D:
	var inst: Node3D = scene.instantiate()
	add_child(inst)
	var bb := aabb_of(inst)
	if bb.size.y > 0.001:
		inst.scale = Vector3.ONE * (target_h / bb.size.y)
	remove_child(inst)
	return inst

func _ready() -> void:
	rng.randomize()
	preview = "preview" in OS.get_cmdline_user_args()
	var cfg := ConfigFile.new()
	if cfg.load("user://recorde.cfg") == OK:
		record = int(cfg.get_value("jogo", "recorde", 0))
		sound_on = bool(cfg.get_value("jogo", "som", true))
	_build_audio()
	_build_world()
	_build_player()
	_build_ui()
	for i in SEG_COUNT:
		segments.append(_make_segment(i))
	_reset_run()
	menu_panel.show()
	over_panel.hide()
	pause_btn.hide()
	if preview:
		start_game()
		_spawn_vehicle(0, -20.0, "sedan")
		_spawn_vehicle(2, -33.0, "suv")
		_spawn_vehicle(1, -48.0, "onibus")
		_spawn_vehicle(0, -72.0, "caminhonete")
		for i in 6:
			_spawn_coin(1, -13.0 - i * 3.0)

func _build_audio() -> void:
	for name in ["moeda", "pulo", "deslize", "colisao", "clique", "contagem", "vai"]:
		sfx_streams[name] = load("res://audio/%s.wav" % name)
	music_player = AudioStreamPlayer.new()
	var music: AudioStreamWAV = load("res://audio/musica.wav")
	music.loop_mode = AudioStreamWAV.LOOP_FORWARD
	music.loop_begin = 0
	music.loop_end = int(music.get_length() * music.mix_rate)
	music_player.stream = music
	music_player.volume_db = -14.0
	add_child(music_player)
	for i in 6:
		var p := AudioStreamPlayer.new()
		p.volume_db = -4.0
		add_child(p)
		sfx_players.append(p)
	if sound_on:
		music_player.play()

func _sfx(name: String) -> void:
	if not sound_on or not sfx_streams.has(name):
		return
	var p: AudioStreamPlayer = sfx_players[sfx_index]
	sfx_index = (sfx_index + 1) % sfx_players.size()
	p.stream = sfx_streams[name]
	p.play()

func _save_cfg() -> void:
	var cfg := ConfigFile.new()
	cfg.load("user://recorde.cfg")
	cfg.set_value("jogo", "recorde", record)
	cfg.set_value("jogo", "som", sound_on)
	cfg.save("user://recorde.cfg")

func _toggle_sound() -> void:
	sound_on = not sound_on
	_save_cfg()
	if sound_on:
		if not music_player.playing:
			music_player.play()
		_sfx("clique")
	else:
		music_player.stop()
	_update_sound_buttons()

func _update_sound_buttons() -> void:
	var txt := "🔊 Som: LIGADO" if sound_on else "🔇 Som: DESLIGADO"
	if sound_btn_menu:
		sound_btn_menu.text = txt
	if sound_btn_pause:
		sound_btn_pause.text = txt

func _build_world() -> void:
	var we := WorldEnvironment.new()
	var env := Environment.new()
	var sky := Sky.new()
	var sky_mat := ProceduralSkyMaterial.new()
	sky_mat.sky_top_color = Color(0.2, 0.45, 0.85)
	sky_mat.sky_horizon_color = Color(0.75, 0.85, 0.95)
	sky_mat.ground_bottom_color = Color(0.25, 0.3, 0.35)
	sky_mat.ground_horizon_color = Color(0.7, 0.78, 0.85)
	sky.sky_material = sky_mat
	env.sky = sky
	env.background_mode = Environment.BG_SKY
	env.ambient_light_source = Environment.AMBIENT_SOURCE_SKY
	env.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	we.environment = env
	add_child(we)
	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-52, -28, 0)
	sun.light_energy = 0.95
	sun.shadow_enabled = true
	sun.directional_shadow_max_distance = 140.0
	add_child(sun)
	camera = Camera3D.new()
	camera.position = Vector3(0, 5.4, 9.6)
	camera.fov = 68.0
	add_child(camera)
	camera.look_at(Vector3(0, 1.0, -9), Vector3.UP)
	for p in ["building-small-a", "building-small-b", "building-small-c", "building-small-d"]:
		building_scenes.append(load("res://models/%s.glb" % p))
	tree_scene = load("res://models/grass-trees-tall.glb")
	coin_scene = load("res://models/moeda.glb")
	truck_scenes = [load("res://models/vehicle-truck-green.glb"), load("res://models/vehicle-truck-red.glb")]

func _build_player() -> void:
	var scene: PackedScene = load("res://models/personagem.glb")
	player = scaled_instance(scene, 1.72)
	add_child(player)
	player.rotation.y = PI
	var stack: Array = [player]
	while not stack.is_empty():
		var nd: Node = stack.pop_back()
		if nd is AnimationPlayer:
			anim = nd
		for ch in nd.get_children():
			stack.append(ch)
	if anim:
		for a in anim.get_animation_list():
			var low := a.to_lower()
			if "run" in low:
				anim_run = a
			elif "jump" in low:
				anim_jump = a
			elif "death" in low:
				anim_death = a
			elif low == "roll":
				anim_roll = a
		if anim_run != "":
			anim.get_animation(anim_run).loop_mode = Animation.LOOP_LINEAR
			anim.play(anim_run)

func tint_instance(node: Node, c: Color, emission := 0.0) -> void:
	var stack: Array = [node]
	while not stack.is_empty():
		var nd: Node = stack.pop_back()
		if nd is MeshInstance3D:
			(nd as MeshInstance3D).material_override = mat(c, 0.8, 0.0, emission)
		for ch in nd.get_children():
			stack.append(ch)

func _make_segment(idx: int) -> Node3D:
	var seg := Node3D.new()
	seg.position.z = -idx * SEG_LEN
	add_child(seg)
	box(seg, Vector3(12.6, 0.1, SEG_LEN), Vector3(0, -0.05, -SEG_LEN / 2), mat(Color(0.16, 0.16, 0.18), 0.95))
	box(seg, Vector3(3.4, 0.22, SEG_LEN), Vector3(-8.0, 0.06, -SEG_LEN / 2), mat(Color(0.48, 0.48, 0.5), 0.95))
	box(seg, Vector3(3.4, 0.22, SEG_LEN), Vector3(8.0, 0.06, -SEG_LEN / 2), mat(Color(0.48, 0.48, 0.5), 0.95))
	box(seg, Vector3(26, 0.05, SEG_LEN), Vector3(-22.5, -0.03, -SEG_LEN / 2), mat(Color(0.22, 0.45, 0.22), 1.0))
	box(seg, Vector3(26, 0.05, SEG_LEN), Vector3(22.5, -0.03, -SEG_LEN / 2), mat(Color(0.22, 0.45, 0.22), 1.0))
	var line := mat(Color(0.95, 0.95, 0.9), 0.6)
	var yellow := mat(Color(0.95, 0.75, 0.15), 0.6)
	box(seg, Vector3(0.16, 0.02, SEG_LEN), Vector3(-5.45, 0.01, -SEG_LEN / 2), yellow)
	box(seg, Vector3(0.16, 0.02, SEG_LEN), Vector3(5.45, 0.01, -SEG_LEN / 2), yellow)
	for lx in [-1.75, 1.75]:
		for i in 4:
			box(seg, Vector3(0.15, 0.02, 2.4), Vector3(lx, 0.01, -2.5 - i * 5.0), line)
	_fill_segment(seg)
	return seg

func _fill_segment(seg: Node3D) -> void:
	while seg.get_child_count() > 15:
		var ch := seg.get_child(seg.get_child_count() - 1)
		seg.remove_child(ch)
		ch.queue_free()
	for side in [-1.0, 1.0]:
		var z := -3.0
		while z > -SEG_LEN + 1.0:
			var h := rng.randf_range(7.0, 16.0)
			var b := scaled_instance(building_scenes[rng.randi() % building_scenes.size()], h)
			var palette := [Color(0.85, 0.62, 0.45), Color(0.55, 0.65, 0.8), Color(0.8, 0.75, 0.6), Color(0.65, 0.55, 0.7), Color(0.5, 0.7, 0.65), Color(0.85, 0.55, 0.5)]
			tint_instance(b, palette[rng.randi() % palette.size()])
			b.position = Vector3(side * rng.randf_range(15.0, 18.5), 0, z)
			b.rotation.y = (PI / 2 if side > 0 else -PI / 2) + rng.randf_range(-0.05, 0.05)
			seg.add_child(b)
			z -= rng.randf_range(8.0, 13.0)
		for i in 2:
			var t := scaled_instance(tree_scene, rng.randf_range(3.2, 4.6))
			tint_instance(t, Color(0.2, 0.5, 0.25))
			t.position = Vector3(side * 8.6, 0.15, -4.0 - i * 10.0 - rng.randf_range(0, 3))
			seg.add_child(t)
			_make_lamp(seg, side * 6.6, -8.0 - i * 10.0, side)
	if rng.randf() < 0.5:
		_make_sign(seg, 6.9 if rng.randf() < 0.5 else -6.9, rng.randf_range(-16, -4))

func _make_lamp(parent: Node3D, x: float, z: float, side: float) -> void:
	var pole := mat(Color(0.25, 0.27, 0.3), 0.5, 0.6)
	cyl(parent, 0.07, 5.6, Vector3(x, 2.8, z), pole)
	box(parent, Vector3(1.5, 0.09, 0.09), Vector3(x - side * 0.7, 5.55, z), pole)
	sphere(parent, 0.17, Vector3(x - side * 1.35, 5.45, z), mat(Color(1, 0.95, 0.8), 0.3, 0, 1.6))

func _make_sign(parent: Node3D, x: float, z: float) -> void:
	cyl(parent, 0.05, 2.6, Vector3(x, 1.3, z), mat(Color(0.5, 0.5, 0.52), 0.5, 0.5))
	var plate := box(parent, Vector3(0.85, 0.85, 0.05), Vector3(x, 2.7, z), mat(Color(0.1, 0.35, 0.75), 0.4))
	plate.rotation.z = PI / 4

func _wheel(parent: Node3D, pos: Vector3, r: float) -> void:
	cyl(parent, r, 0.26, pos, mat(Color(0.05, 0.05, 0.06), 0.95), Vector3(0, 0, PI / 2))
	cyl(parent, r * 0.55, 0.28, pos, mat(Color(0.75, 0.76, 0.8), 0.35, 0.8), Vector3(0, 0, PI / 2))
	cyl(parent, r * 0.18, 0.3, pos, mat(Color(0.2, 0.2, 0.22), 0.5, 0.5), Vector3(0, 0, PI / 2))

func _vehicle(kind: String) -> Node3D:
	var dims := {
		"popular": Vector3(3.9, 1.76, 1.52), "sedan": Vector3(4.7, 1.82, 1.46),
		"suv": Vector3(4.6, 1.9, 1.74), "caminhonete": Vector3(5.3, 1.95, 1.82),
		"onibus": Vector3(10.5, 2.55, 3.05), "caminhao": Vector3(7.5, 2.5, 3.0),
	}
	var d: Vector3 = dims[kind]
	var root := Node3D.new()
	if kind == "caminhao":
		var truck := scaled_instance(truck_scenes[rng.randi() % truck_scenes.size()], d.z)
		truck.rotation.y = PI / 2
		root.add_child(truck)
		var bb := aabb_of(root)
		truck.position -= Vector3(bb.get_center().x, bb.position.y, bb.get_center().z)
		return root
	var colors := [Color(0.75, 0.12, 0.12), Color(0.1, 0.3, 0.75), Color(0.9, 0.9, 0.92),
		Color(0.12, 0.12, 0.14), Color(0.85, 0.55, 0.08), Color(0.15, 0.5, 0.3),
		Color(0.55, 0.57, 0.6), Color(0.45, 0.15, 0.55)]
	var paint := mat(colors[rng.randi() % colors.size()], 0.32, 0.55)
	var glass := mat(Color(0.08, 0.14, 0.2), 0.12, 0.7)
	var dark := mat(Color(0.08, 0.08, 0.09), 0.8)
	var L := d.x
	var W := d.y
	var H := d.z
	var wr := 0.33 if kind in ["popular", "sedan"] else (0.38 if kind in ["suv", "caminhonete"] else 0.5)
	if kind == "onibus":
		box(root, Vector3(W, H - 0.4, L), Vector3(0, H / 2 + 0.18, 0), paint)
		box(root, Vector3(W + 0.04, 0.95, L - 0.7), Vector3(0, H - 0.85, 0), glass)
		box(root, Vector3(W - 0.3, 0.5, 0.06), Vector3(0, 0.75, L / 2 + 0.01), dark)
		for sx in [-1, 1]:
			box(root, Vector3(0.34, 0.55, 0.07), Vector3(sx * (W / 2 - 0.3), 1.05, L / 2 + 0.02), mat(Color(0.8, 0.05, 0.05), 0.3, 0, 1.2))
			box(root, Vector3(0.3, 0.22, 0.07), Vector3(sx * (W / 2 - 0.3), 0.62, -L / 2 - 0.02), mat(Color(1, 0.95, 0.75), 0.3, 0, 1.4))
			box(root, Vector3(0.08, 0.5, 0.22), Vector3(sx * (W / 2 + 0.14), 2.15, -L / 2 + 0.35), dark)
	else:
		var prof: Array
		var cab: Array
		match kind:
			"popular":
				prof = [Vector2(-L/2, 0.28), Vector2(-L/2 + 0.15, 0.72), Vector2(-L/2 + 0.95, 0.88), Vector2(L/2 - 0.75, 0.92), Vector2(L/2, 0.85), Vector2(L/2, 0.3)]
				cab = [Vector2(-L/2 + 0.95, 0.86), Vector2(-L/2 + 1.55, H - 0.04), Vector2(L/2 - 0.55, H - 0.04), Vector2(L/2 - 0.25, 0.9)]
			"sedan":
				prof = [Vector2(-L/2, 0.26), Vector2(-L/2 + 0.2, 0.66), Vector2(-L/2 + 1.15, 0.82), Vector2(L/2 - 1.0, 0.86), Vector2(L/2, 0.8), Vector2(L/2, 0.28)]
				cab = [Vector2(-L/2 + 1.2, 0.8), Vector2(-L/2 + 1.95, H - 0.03), Vector2(L/2 - 1.35, H - 0.03), Vector2(L/2 - 0.85, 0.84)]
			"suv":
				prof = [Vector2(-L/2, 0.34), Vector2(-L/2 + 0.18, 0.95), Vector2(-L/2 + 1.05, 1.08), Vector2(L/2 - 0.25, 1.1), Vector2(L/2, 1.02), Vector2(L/2, 0.36)]
				cab = [Vector2(-L/2 + 1.05, 1.05), Vector2(-L/2 + 1.7, H - 0.03), Vector2(L/2 - 0.35, H - 0.03), Vector2(L/2 - 0.2, 1.08)]
			_:
				prof = [Vector2(-L/2, 0.36), Vector2(-L/2 + 0.2, 1.0), Vector2(-L/2 + 1.15, 1.12), Vector2(L/2 - 0.15, 1.14), Vector2(L/2, 1.05), Vector2(L/2, 0.38)]
				cab = [Vector2(-L/2 + 1.15, 1.1), Vector2(-L/2 + 1.75, H - 0.03), Vector2(-L/2 + 3.0, H - 0.03), Vector2(-L/2 + 3.15, 1.12)]
		var holder := Node3D.new()
		holder.rotation.y = -PI / 2
		root.add_child(holder)
		extrude(holder, prof, W, paint)
		extrude(holder, cab, W - 0.22, glass)
		box(root, Vector3(W - 0.3, 0.07, (cab[2].x - cab[1].x) + 0.25), Vector3(0, H - 0.02, (cab[1].x + cab[2].x) / 2), paint)
		if kind == "caminhonete":
			box(root, Vector3(W - 0.24, 0.1, 1.9), Vector3(0, 0.78, L / 2 - 1.05), dark)
		box(root, Vector3(W - 0.12, 0.3, 0.18), Vector3(0, 0.42, -L / 2 + 0.02), dark)
		box(root, Vector3(W - 0.12, 0.3, 0.18), Vector3(0, 0.42, L / 2 - 0.02), dark)
		for sx in [-1, 1]:
			box(root, Vector3(0.42, 0.17, 0.07), Vector3(sx * (W / 2 - 0.36), 0.72, -L / 2 - 0.03), mat(Color(1, 0.96, 0.8), 0.25, 0, 1.5))
			box(root, Vector3(0.44, 0.16, 0.07), Vector3(sx * (W / 2 - 0.37), 0.78, L / 2 + 0.03), mat(Color(0.85, 0.06, 0.06), 0.25, 0, 1.3))
			box(root, Vector3(0.22, 0.13, 0.06), Vector3(sx * (W / 2 + 0.1), 1.02, -L / 2 + 1.45), paint)
	var wz := L / 2 - (0.85 if kind != "onibus" else 1.7)
	for sx in [-1, 1]:
		for zz in [-wz, wz]:
			_wheel(root, Vector3(sx * (W / 2 - 0.1), wr, zz), wr)
	return root

func _spawn_vehicle(lane_i: int, z: float, kind := "") -> void:
	if kind == "":
		var kinds := ["popular", "sedan", "suv", "caminhonete", "popular", "sedan", "onibus", "caminhao"]
		kind = kinds[rng.randi() % kinds.size()]
	var v := _vehicle(kind)
	v.position = Vector3(LANES[lane_i], 0, z)
	add_child(v)
	var lens := {"popular": 3.9, "sedan": 4.7, "suv": 4.6, "caminhonete": 5.3, "onibus": 10.5, "caminhao": 7.5}
	obstacles.append({"node": v, "lane": lane_i, "len": lens[kind], "kind": "vehicle", "own_speed": rng.randf_range(3.0, 6.0)})

func _spawn_barrier(lane_i: int, z: float) -> void:
	var root := Node3D.new()
	root.position = Vector3(LANES[lane_i], 0, z)
	var orange := mat(Color(0.95, 0.45, 0.08), 0.6)
	var white := mat(Color(0.95, 0.95, 0.95), 0.6)
	for i in 5:
		box(root, Vector3(0.55, 0.85, 0.18), Vector3(-1.1 + i * 0.55, 0.45, 0), orange if i % 2 == 0 else white)
	box(root, Vector3(2.9, 0.12, 0.3), Vector3(0, 0.06, 0), mat(Color(0.2, 0.2, 0.22), 0.8))
	add_child(root)
	obstacles.append({"node": root, "lane": lane_i, "len": 0.5, "kind": "barrier", "own_speed": 0.0})

func _spawn_overhead(lane_i: int, z: float) -> void:
	var root := Node3D.new()
	root.position = Vector3(LANES[lane_i], 0, z)
	var steel := mat(Color(0.35, 0.38, 0.42), 0.45, 0.6)
	for sx in [-1.55, 1.55]:
		cyl(root, 0.07, 3.4, Vector3(sx, 1.7, 0), steel)
	box(root, Vector3(3.3, 0.14, 0.14), Vector3(0, 3.35, 0), steel)
	box(root, Vector3(2.6, 1.15, 0.1), Vector3(0, 2.55, 0), mat(Color(0.08, 0.4, 0.75), 0.4))
	box(root, Vector3(2.3, 0.28, 0.12), Vector3(0, 2.55, 0.01), mat(Color(0.95, 0.8, 0.15), 0.4, 0, 0.5))
	add_child(root)
	obstacles.append({"node": root, "lane": lane_i, "len": 0.5, "kind": "overhead", "own_speed": 0.0})

func _spawn_coin(lane_i: int, z: float) -> void:
	var c := scaled_instance(coin_scene, 0.85)
	tint_instance(c, Color(1.0, 0.78, 0.12), 0.7)
	c.position = Vector3(LANES[lane_i], 0.85, z)
	add_child(c)
	coin_nodes.append(c)

func _label(parent: Node, text: String, size: int, color := Color.WHITE) -> Label:
	var l := Label.new()
	l.text = text
	l.add_theme_font_size_override("font_size", size)
	l.add_theme_color_override("font_color", color)
	l.add_theme_color_override("font_shadow_color", Color(0, 0, 0, 0.6))
	l.add_theme_constant_override("shadow_offset_x", 2)
	l.add_theme_constant_override("shadow_offset_y", 2)
	parent.add_child(l)
	return l

func _button(parent: Node, text: String, size := 34) -> Button:
	var b := Button.new()
	b.text = text
	b.add_theme_font_size_override("font_size", size)
	b.custom_minimum_size = Vector2(0, 78)
	parent.add_child(b)
	b.pressed.connect(func() -> void: _sfx("clique"))
	return b

func _panel(layer: CanvasLayer) -> PanelContainer:
	var p := PanelContainer.new()
	var style := StyleBoxFlat.new()
	style.bg_color = Color(0.05, 0.1, 0.22, 0.88)
	style.set_corner_radius_all(28)
	style.content_margin_left = 36
	style.content_margin_right = 36
	style.content_margin_top = 32
	style.content_margin_bottom = 32
	p.add_theme_stylebox_override("panel", style)
	p.set_anchors_preset(Control.PRESET_CENTER)
	p.position = Vector2(-310, -330)
	p.size = Vector2(620, 660)
	layer.add_child(p)
	var v := VBoxContainer.new()
	v.add_theme_constant_override("separation", 22)
	p.add_child(v)
	return p

func _build_ui() -> void:
	var layer := CanvasLayer.new()
	add_child(layer)
	hud_label = _label(layer, "", 36)
	hud_label.position = Vector2(24, 20)
	pause_btn = _button(layer, "⏸", 36)
	pause_btn.set_anchors_preset(Control.PRESET_TOP_RIGHT)
	pause_btn.position = Vector2(-104, 16)
	pause_btn.size = Vector2(84, 78)
	pause_btn.pressed.connect(_toggle_pause)
	menu_panel = _panel(layer)
	var mv := menu_panel.get_child(0) as VBoxContainer
	var title := _label(mv, "🚗 Cidade em Movimento", 50, Color(1, 0.85, 0.3))
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	var sub := _label(mv, "Corrida infinita 3D pelas ruas da cidade.\nDesvie dos veículos, pule barreiras,\ndeslize sob as placas e pegue moedas!", 30)
	sub.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	var play := _button(mv, "▶  JOGAR", 44)
	play.pressed.connect(start_game)
	sound_btn_menu = _button(mv, "", 30)
	sound_btn_menu.pressed.connect(_toggle_sound)
	var how := _label(mv, "Deslize: ◀ ▶ pistas · ▲ pula · ▼ desliza", 28, Color(0.85, 0.9, 1))
	how.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	var mail := _button(mv, "C.R Software · unbrellagames@gmail.com", 25)
	mail.pressed.connect(func() -> void: OS.shell_open("mailto:unbrellagames@gmail.com"))
	var site := _button(mv, "🌐 crsoftwarenews.pages.dev", 26)
	site.pressed.connect(func() -> void: OS.shell_open("https://crsoftwarenews.pages.dev"))
	over_panel = _panel(layer)
	var ov := over_panel.get_child(0) as VBoxContainer
	var ot := _label(ov, "💥 BATEU!", 56, Color(1, 0.45, 0.35))
	ot.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	over_label = _label(ov, "", 34)
	over_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	var again := _button(ov, "↻  JOGAR DE NOVO", 40)
	again.pressed.connect(start_game)
	var to_menu := _button(ov, "Menu", 32)
	to_menu.pressed.connect(func() -> void:
		_reset_run()
		state = "menu"
		over_panel.hide()
		pause_btn.hide()
		menu_panel.show())

	pause_panel = _panel(layer)
	var pv := pause_panel.get_child(0) as VBoxContainer
	var pt := _label(pv, "⏸ PAUSA", 52, Color(1, 0.85, 0.3))
	pt.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	var resume := _button(pv, "▶  CONTINUAR", 40)
	resume.pressed.connect(_toggle_pause)
	sound_btn_pause = _button(pv, "", 32)
	sound_btn_pause.pressed.connect(_toggle_sound)
	var pmenu := _button(pv, "Menu", 32)
	pmenu.pressed.connect(func() -> void:
		_reset_run()
		state = "menu"
		pause_panel.hide()
		pause_btn.hide()
		menu_panel.show())
	pause_panel.hide()
	count_label = _label(layer, "", 120, Color(1, 0.85, 0.3))
	count_label.set_anchors_preset(Control.PRESET_CENTER)
	count_label.position = Vector2(-200, -220)
	count_label.size = Vector2(400, 160)
	count_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	count_label.hide()
	_update_sound_buttons()

func _reset_run() -> void:
	for o in obstacles:
		(o.node as Node).queue_free()
	for c in coin_nodes:
		(c as Node).queue_free()
	obstacles.clear()
	coin_nodes.clear()
	speed = 11.0
	distance = 0.0
	coins = 0
	score = 0
	lane = 1
	player_x = 0.0
	player_y = 0.0
	vy = 0.0
	sliding = 0.0
	spawn_t = 1.4
	coin_t = 0.6
	if player:
		player.rotation = Vector3(0, PI, 0)
		player.position = Vector3.ZERO
		if anim and anim_run != "":
			anim.speed_scale = 1.0
			anim.play(anim_run)
	_update_hud()

func start_game() -> void:
	_reset_run()
	menu_panel.hide()
	over_panel.hide()
	pause_panel.hide()
	pause_btn.text = "⏸"
	pause_btn.show()
	if preview:
		state = "playing"
		return
	state = "countdown"
	countdown = 1.8
	count_step = -1
	count_label.show()

func _toggle_pause() -> void:
	if state == "playing":
		state = "paused"
		pause_btn.text = "▶"
		pause_panel.show()
	elif state == "paused":
		state = "playing"
		pause_btn.text = "⏸"
		pause_panel.hide()

func _game_over() -> void:
	state = "over"
	_sfx("colisao")
	if anim and anim_death != "":
		anim.speed_scale = 1.0
		anim.play(anim_death)
	score = int(distance) + coins * 25
	if score > record:
		record = score
		_save_cfg()
	over_label.text = "Distância: %d m\nMoedas: %d\nPontos: %d\nRecorde: %d" % [int(distance), coins, score, record]
	over_panel.show()

func _update_hud() -> void:
	if hud_label:
		hud_label.text = "🪙 %d   📏 %d m   ⭐ %d" % [coins, int(distance), int(distance) + coins * 25]

func _move(dir: int) -> void:
	if state == "playing":
		lane = clampi(lane + dir, 0, 2)

func _jump() -> void:
	if state == "playing" and player_y <= 0.01:
		_sfx("pulo")
		vy = 8.6
		sliding = 0.0
		if anim and anim_jump != "":
			anim.speed_scale = 1.0
			anim.play(anim_jump)

func _slide() -> void:
	if state == "playing":
		_sfx("deslize")
		if player_y > 0.01:
			vy = -14.0
		sliding = 0.75
		if anim and anim_roll != "":
			anim.speed_scale = 1.4
			anim.play(anim_roll)

func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventScreenTouch:
		var t := event as InputEventScreenTouch
		if t.pressed:
			touch_start = t.position
		elif state == "playing":
			var d := t.position - touch_start
			if d.length() < 36.0:
				var w := get_viewport().get_visible_rect().size.x
				if t.position.x < w * 0.33:
					_move(-1)
				elif t.position.x > w * 0.66:
					_move(1)
				else:
					_jump()
			elif absf(d.x) > absf(d.y):
				_move(1 if d.x > 0 else -1)
			elif d.y < 0:
				_jump()
			else:
				_slide()
	if event.is_action_pressed("ui_left"):
		_move(-1)
	elif event.is_action_pressed("ui_right"):
		_move(1)
	elif event.is_action_pressed("ui_up") or event.is_action_pressed("ui_accept"):
		_jump()
	elif event.is_action_pressed("ui_down"):
		_slide()

func _process(delta: float) -> void:
	if preview:
		preview_frames += 1
		if preview_frames == 12:
			var img := get_viewport().get_texture().get_image()
			img.save_png("user://previa-cidade-godot-3d.png")
			print("PREVIEW_SAVED ", img.get_size())
			get_tree().quit()
	if state == "menu":
		player.position = Vector3.ZERO
		return
	if state == "countdown":
		countdown -= delta
		var step := int(ceil(countdown / 0.6))
		if step != count_step and step >= 1:
			count_step = step
			count_label.text = str(step)
			_sfx("contagem")
		if countdown <= 0.0:
			count_label.text = "VAI!"
			_sfx("vai")
			state = "playing"
			var tw := create_tween()
			tw.tween_interval(0.45)
			tw.tween_callback(count_label.hide)
		return
	if state != "playing":
		return
	speed = minf(11.0 + distance * 0.012, 27.0)
	distance += speed * delta
	if anim and anim_run != "" and player_y <= 0.01 and sliding <= 0.0:
		if anim.current_animation != anim_run:
			anim.play(anim_run)
		anim.speed_scale = speed / 11.0
	player_x = lerpf(player_x, LANES[lane], minf(delta * 10.0, 1.0))
	if player_y > 0.0 or vy > 0.0:
		vy -= 24.0 * delta
		player_y = maxf(player_y + vy * delta, 0.0)
		if player_y == 0.0:
			vy = 0.0
	if sliding > 0.0:
		sliding -= delta
	var target_rot_x := 0.0
	player.rotation.x = lerpf(player.rotation.x, target_rot_x, minf(delta * 12.0, 1.0))
	player.position = Vector3(player_x, player_y + (0.12 if sliding > 0.0 else 0.0), 0)
	player.rotation.z = clampf((LANES[lane] - player_x) * -0.06, -0.2, 0.2)
	camera.position.x = lerpf(camera.position.x, player_x * 0.45, minf(delta * 5.0, 1.0))
	for seg in segments:
		seg.position.z += speed * delta
		if seg.position.z > SEG_LEN:
			seg.position.z -= SEG_LEN * SEG_COUNT
			_fill_segment(seg)
	spawn_t -= delta
	if spawn_t <= 0.0 and not preview:
		spawn_t = rng.randf_range(0.85, 1.5) * (14.0 / speed)
		var free_lane := rng.randi() % 3
		for l in 3:
			if l != free_lane and rng.randf() < 0.72:
				var r := rng.randf()
				if r < 0.68:
					_spawn_vehicle(l, -135.0)
				elif r < 0.84:
					_spawn_barrier(l, -135.0)
				else:
					_spawn_overhead(l, -135.0)
	coin_t -= delta
	if coin_t <= 0.0 and not preview:
		coin_t = rng.randf_range(1.6, 3.2)
		var cl := rng.randi() % 3
		for i in rng.randi_range(4, 7):
			_spawn_coin(cl, -130.0 - i * 3.0)
	var player_h := 0.95 if sliding > 0.0 else 1.72
	for i in range(obstacles.size() - 1, -1, -1):
		var o: Dictionary = obstacles[i]
		var node := o.node as Node3D
		node.position.z += (speed - float(o.own_speed)) * delta
		if node.position.z > 16.0:
			node.queue_free()
			obstacles.remove_at(i)
			continue
		var half := float(o.len) / 2.0 + 0.35
		if absf(node.position.z) < half and absf(node.position.x - player_x) < 1.25:
			var hit := false
			match String(o.kind):
				"vehicle":
					hit = player_y < 2.2
				"barrier":
					hit = player_y < 0.75
				"overhead":
					hit = player_y + player_h > 1.95
			if hit and not preview:
				_game_over()
				return
	for i in range(coin_nodes.size() - 1, -1, -1):
		var c := coin_nodes[i] as Node3D
		c.position.z += speed * delta
		c.rotation.y += delta * 4.0
		if c.position.z > 14.0:
			c.queue_free()
			coin_nodes.remove_at(i)
		elif absf(c.position.z) < 0.9 and absf(c.position.x - player_x) < 1.1 and player_y < 1.6:
			coins += 1
			_sfx("moeda")
			c.queue_free()
			coin_nodes.remove_at(i)
	_update_hud()
