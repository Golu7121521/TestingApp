Funny Runner 3D - Character Animation Architecture
==================================================
All 3D stickman/humanoid characters (Main Character, Officer Chaser, and 6 Pedestrian styles)
use an articulated 3D joint hierarchy built in res://scripts/StickmanRig.gd:
- Root -> Pelvis -> Torso -> Head (+ Eyes / Hats / Accessories)
- Left & Right Shoulder Pivots -> Arms
- Left & Right Hip Pivots -> Legs

Supported animation states (smoothly blended every frame at 60 FPS for mobile efficiency):
- idle: Gentle breathing bob and arm sway
- run: Energetic high-knee cartoon sprint cycle with torso lean
- jump: Tucked knees + raised arms mid-air pose
- slapstick: Exaggerated cartoon comic wind-up & slap/bonk swing
- chase: Aggressive forward-leaning pursuit sprint with waving arm
- walk: Relaxed pedestrian stroll
- wave: Pedestrian idle greeting wave
- knockback: Exaggerated cartoon spin-tumble reaction with zero graphic violence
