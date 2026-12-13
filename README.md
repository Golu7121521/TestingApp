# Slap Runner 3D (Android)

A lightweight, low-poly 3D endless runner game for Android built with Kotlin and OpenGL ES 2.0.

## Features
- **Loading Screen & Main Menu**: Clean English UI with high score tracking and sound toggle.
- **Red Body Structure Runner**: 3D low-poly character with animated running, jumping, and wide slap swings.
- **Slap & Chase Mechanic**: Run past walking and talking NPCs to slap them. Slapped people turn angry and chase behind you!
- **Crowd Beatdown Game Over**: Hit any road obstacle (barrier, crate, or cone) and the angry crowd catches up to jump and beat you up before Game Over.
- **Extras**: Combo multiplier, golden coin pickups, 3D particle bursts, screen shake, vibration feedback, and procedural sound effects.

## Automatic GitHub Actions Build (ARM64 Only -> Releases)
1. Create a new GitHub repository.
2. Upload/push all files from this project to the `main` branch.
3. GitHub Actions will **automatically** build the `arm64-v8a` APK on every push and publish it directly to **Releases** (without using GitHub Artifacts).
