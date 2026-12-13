# Slap Runner (Godot 4.3 - Android)

Ek 3D endless runner game. Red body wala character daudta hai, raaste mein logon ko thappad maarta hai,
thappad khaye log peeche aakar crowd banate hain, aur kisi object se takrane par crowd mil ke maarta hai = GAME OVER.

## Controls
- Swipe left / right: lane change
- Swipe up: jump (hurdle ke upar se)
- PC par testing: arrow keys (left/right/up)

## GitHub par build kaise karein
1. Is folder ko ek naye GitHub repository mein push karo (branch kuch bhi ho).
2. Push hote hi GitHub Actions apne aap start ho jayega (manual run ki zaroorat nahi).
3. Build khatam hone par repository ke "Releases" section mein `build-<number>` naam ki release ban jayegi,
   usme `SlapRunner-arm64.apk` attached hogi. Wahi APK phone par install karo.
4. Phone mein install karne ke liye "Install unknown apps" permission deni hogi.

## Zaroori badlaav
- `export_presets.cfg` mein `package/unique_name` ko apne naam se badal lo, jaise `com.yourname.slaprunner`.
- Galti se build fail ho to Actions ke log mein error dekho aur mujhe bhejo.

## Project structure
- `project.godot` - engine settings (portrait, mobile renderer)
- `export_presets.cfg` - Android export (sirf arm64-v8a)
- `scripts/game.gd` - poora game logic aur UI (loading screen, play button, game over)
- `.github/workflows/build.yml` - auto build + release workflow
