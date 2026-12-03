import 'dart:async';
import 'dart:math' as math;

import 'package:better_player_plus/better_player_plus.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:wakelock_plus/wakelock_plus.dart';

import '../theme.dart';

class ExoPlayerScreen extends StatefulWidget {
  const ExoPlayerScreen({super.key, required this.path, required this.title});
  final String path;
  final String title;

  @override
  State<ExoPlayerScreen> createState() => _ExoPlayerScreenState();
}

class _ExoPlayerScreenState extends State<ExoPlayerScreen> {
  late final BetterPlayerController _c;
  Timer? _poll, _hide, _flashTimer;
  bool _show = true, _locked = false, _playing = true;
  Duration _pos = Duration.zero, _dur = Duration.zero;
  double _speed = 1.0;
  String? _flash;
  Offset _tap = Offset.zero;

  @override
  void initState() {
    super.initState();
    SystemChrome.setPreferredOrientations([
      DeviceOrientation.landscapeLeft,
      DeviceOrientation.landscapeRight,
    ]);
    SystemChrome.setEnabledSystemUIMode(SystemUiMode.immersiveSticky);
    WakelockPlus.enable();

    _c = BetterPlayerController(
      const BetterPlayerConfiguration(
        autoPlay: true,
        fit: BoxFit.contain,
        handleLifecycle: true,
        autoDispose: false,
        controlsConfiguration: BetterPlayerControlsConfiguration(showControls: false),
      ),
      betterPlayerDataSource: BetterPlayerDataSource(
        BetterPlayerDataSourceType.file,
        widget.path,
      ),
    );

    _poll = Timer.periodic(const Duration(milliseconds: 250), (_) {
      final v = _c.videoPlayerController?.value;
      if (v == null || !mounted) return;
      setState(() {
        _pos = v.position;
        _dur = v.duration ?? Duration.zero;
        _playing = v.isPlaying;
      });
    });
    _scheduleHide();
  }

  @override
  void dispose() {
    _poll?.cancel();
    _hide?.cancel();
    _flashTimer?.cancel();
    _c.dispose(forceDispose: true);
    WakelockPlus.disable();
    SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
    SystemChrome.setPreferredOrientations([DeviceOrientation.portraitUp]);
    super.dispose();
  }

  void _scheduleHide() {
    _hide?.cancel();
    _hide = Timer(const Duration(seconds: 4), () {
      if (mounted && _playing) setState(() => _show = false);
    });
  }

  void _toggleControls() {
    setState(() => _show = !_show);
    if (_show) _scheduleHide();
  }

  void _skip(int seconds) {
    final target = _pos + Duration(seconds: seconds);
    final clamped = target < Duration.zero ? Duration.zero : (target > _dur ? _dur : target);
    _c.seekTo(clamped);
    _flashTimer?.cancel();
    setState(() => _flash = seconds > 0 ? '+${seconds}s' : '${seconds}s');
    _flashTimer = Timer(const Duration(milliseconds: 700), () {
      if (mounted) setState(() => _flash = null);
    });
  }

  void _togglePlay() {
    _playing ? _c.pause() : _c.play();
    _scheduleHide();
  }

  Future<void> _pickSpeed() async {
    final s = await showDialog<double>(
      context: context,
      builder: (ctx) => SimpleDialog(
        backgroundColor: kSurface,
        title: const Text('Playback Speed'),
        children: [
          for (final v in const [0.5, 0.75, 1.0, 1.25, 1.5, 2.0])
            SimpleDialogOption(
              onPressed: () => Navigator.pop(ctx, v),
              child: Row(
                children: [
                  Icon(
                    v == _speed ? Icons.radio_button_checked : Icons.radio_button_off,
                    color: kAccent,
                    size: 20,
                  ),
                  const SizedBox(width: 10),
                  Text('${v}x'),
                ],
              ),
            ),
        ],
      ),
    );
    if (s != null) {
      await _c.setSpeed(s);
      setState(() => _speed = s);
    }
  }

  String _fmt(Duration d) {
    String two(int n) => n.toString().padLeft(2, '0');
    final h = d.inHours;
    return h > 0
        ? '$h:${two(d.inMinutes % 60)}:${two(d.inSeconds % 60)}'
        : '${two(d.inMinutes)}:${two(d.inSeconds % 60)}';
  }

  @override
  Widget build(BuildContext context) {
    final width = MediaQuery.of(context).size.width;
    final maxMs = math.max(1.0, _dur.inMilliseconds.toDouble());
    return Scaffold(
      backgroundColor: Colors.black,
      body: Stack(
        children: [
          Center(child: BetterPlayer(controller: _c)),
          Positioned.fill(
            child: GestureDetector(
              behavior: HitTestBehavior.translucent,
              onTap: _toggleControls,
              onDoubleTapDown: (d) => _tap = d.localPosition,
              onDoubleTap: () {
                if (_locked) return;
                _skip(_tap.dx < width / 2 ? -10 : 10);
              },
            ),
          ),
          if (_flash != null)
            Center(
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 10),
                decoration: BoxDecoration(color: Colors.black54, borderRadius: BorderRadius.circular(30)),
                child: Text(_flash!, style: const TextStyle(fontSize: 22, fontWeight: FontWeight.bold)),
              ),
            ),
          if (_show && !_locked) ...[
            Positioned(
              top: 0,
              left: 0,
              right: 0,
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
                decoration: const BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.topCenter,
                    end: Alignment.bottomCenter,
                    colors: [Colors.black87, Colors.transparent],
                  ),
                ),
                child: Row(
                  children: [
                    IconButton(icon: const Icon(Icons.arrow_back), onPressed: () => Navigator.pop(context)),
                    Expanded(
                      child: Text(
                        widget.title,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
                      ),
                    ),
                    TextButton(
                      onPressed: _pickSpeed,
                      child: Text('${_speed}x', style: const TextStyle(color: Colors.white)),
                    ),
                    IconButton(
                      icon: const Icon(Icons.lock_open),
                      onPressed: () => setState(() => _locked = true),
                    ),
                  ],
                ),
              ),
            ),
            Center(
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  IconButton(iconSize: 40, icon: const Icon(Icons.replay_10), onPressed: () => _skip(-10)),
                  const SizedBox(width: 24),
                  IconButton.filled(
                    iconSize: 44,
                    style: IconButton.styleFrom(backgroundColor: kAccent),
                    icon: Icon(_playing ? Icons.pause : Icons.play_arrow),
                    onPressed: _togglePlay,
                  ),
                  const SizedBox(width: 24),
                  IconButton(iconSize: 40, icon: const Icon(Icons.forward_10), onPressed: () => _skip(10)),
                ],
              ),
            ),
            Positioned(
              bottom: 0,
              left: 0,
              right: 0,
              child: Container(
                padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
                decoration: const BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.bottomCenter,
                    end: Alignment.topCenter,
                    colors: [Colors.black87, Colors.transparent],
                  ),
                ),
                child: Row(
                  children: [
                    Text(_fmt(_pos), style: const TextStyle(fontSize: 12)),
                    Expanded(
                      child: SliderTheme(
                        data: SliderTheme.of(context).copyWith(
                          activeTrackColor: kAccent,
                          thumbColor: kAccent,
                          inactiveTrackColor: Colors.white24,
                          trackHeight: 3,
                        ),
                        child: Slider(
                          value: _pos.inMilliseconds.toDouble().clamp(0.0, maxMs),
                          max: maxMs,
                          onChanged: (v) => setState(() => _pos = Duration(milliseconds: v.toInt())),
                          onChangeEnd: (v) {
                            _c.seekTo(Duration(milliseconds: v.toInt()));
                            _scheduleHide();
                          },
                        ),
                      ),
                    ),
                    Text(_fmt(_dur), style: const TextStyle(fontSize: 12)),
                  ],
                ),
              ),
            ),
          ],
          if (_locked)
            Positioned(
              left: 16,
              top: 0,
              bottom: 0,
              child: Center(
                child: IconButton.filled(
                  style: IconButton.styleFrom(backgroundColor: Colors.black54),
                  icon: const Icon(Icons.lock),
                  onPressed: () => setState(() {
                    _locked = false;
                    _show = true;
                    _scheduleHide();
                  }),
                ),
              ),
            ),
        ],
      ),
    );
  }
}
