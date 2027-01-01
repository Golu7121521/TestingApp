import 'dart:async';
import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';
import '../models/models.dart';
import '../services/native_bridge.dart';
import '../state/app_controller.dart';
import '../theme/cine_theme.dart';
import '../widgets/cine_components.dart';

enum _PlayerDrawer { none, speed, sources, episodes, audio, subtitles, aspect }

class CinemaPlayerScreen extends StatefulWidget {
  final PlayerLaunchArgs args;

  const CinemaPlayerScreen({super.key, required this.args});

  @override
  State<CinemaPlayerScreen> createState() => _CinemaPlayerScreenState();
}

class _CinemaPlayerScreenState extends State<CinemaPlayerScreen> {
  StreamSubscription<PlayerEventState>? _playerSub;
  StreamSubscription<TorrentHudState>? _torrentSub;
  Timer? _hideHudTimer;
  Timer? _historySyncTimer;
  Timer? _seekFeedbackTimer;
  Timer? _autoNextTimer;

  PlayerEventState _playerState = const PlayerEventState();
  TorrentHudState _torrentState = const TorrentHudState();
  bool _platformReady = false;
  bool _isInPip = false;
  bool _controlsVisible = true;
  bool _locked = false;
  bool _isLandscape = true;
  _PlayerDrawer _activeDrawer = _PlayerDrawer.none;

  // Current media context (can switch episode or stream mid-playback)
  late String _title;
  late String _metaId;
  late String _type;
  int? _season;
  int? _episode;
  String? _episodeTitle;
  ResolvedStream? _currentStream;
  late List<ResolvedStream> _allStreams;
  late List<MetaVideo> _episodes;
  late bool _isOffline;
  DownloadRecord? _offlineRecord;
  late AspectRatioMode _aspectRatio;
  double _speed = 1.0;

  // Gesture state
  double _brightness = 0.5;
  double _volume = 0.5;
  bool _showBrightnessHud = false;
  bool _showVolumeHud = false;
  int? _dragSeekMs;
  String? _tapSeekBadge;
  int _autoNextCountdown = 0;
  bool _autoNextTriggered = false;
  String? _loadedTorrentStreamUrl;
  late AppController _appController;

  @override
  void initState() {
    super.initState();
    _appController = context.read<AppController>();
    final a = widget.args;
    _title = a.title;
    _metaId = a.metaId;
    _type = a.type;
    _season = a.season;
    _episode = a.episode;
    _episodeTitle = a.episodeTitle;
    _currentStream = a.selectedStream;
    _allStreams = a.allStreams;
    _episodes = a.episodes;
    _isOffline = a.isOffline;
    _offlineRecord = a.offlineRecord;

    final settings = _appController.settings;
    _aspectRatio = settings.defaultAspectRatio;
    _isLandscape = settings.autoLandscapeFullscreen;

    NativeSystemBridge.setFullscreen(true);
    if (settings.autoLandscapeFullscreen) {
      NativeSystemBridge.setOrientation('landscape');
    }
    NativeSystemBridge.getBrightness().then((v) => _brightness = v);
    NativeSystemBridge.getVolume().then((v) => _volume = v);
    NativeSystemBridge.listenPipChanges((pip) {
      if (!mounted) return;
      setState(() => _isInPip = pip);
    });

    _torrentSub = NativeTorrentBridge.events.listen((t) {
      if (!mounted) return;
      setState(() => _torrentState = t);
      if (t.ready &&
          t.localStreamUrl != null &&
          t.localStreamUrl != _loadedTorrentStreamUrl &&
          _platformReady) {
        _loadedTorrentStreamUrl = t.localStreamUrl;
        _loadUrlIntoPlayer(
          url: t.localStreamUrl!,
          headers: const {},
          isOffline: false,
          startPositionMs: widget.args.startPositionMs,
          subtitles: _currentStream?.subtitles ?? const [],
        );
      }
    });

    _historySyncTimer = Timer.periodic(const Duration(seconds: 5), (_) {
      _persistWatchHistory();
    });
    _scheduleHideControls();
  }

  void _onPlatformViewCreated() {
    _platformReady = true;
    _playerSub?.cancel();
    _playerSub = NativePlayerController.events.listen((ev) {
      if (!mounted) return;
      setState(() => _playerState = ev);
      _checkAutoNext(ev);
    });
    _startCurrentSource(startPositionMs: widget.args.startPositionMs);
  }

  void _startCurrentSource({required int startPositionMs}) {
    _autoNextTriggered = false;
    _autoNextCountdown = 0;
    _autoNextTimer?.cancel();

    if (_isOffline && _offlineRecord != null) {
      NativeTorrentBridge.stop();
      final subs = _offlineRecord!.localSubtitles
          .map((s) => SubtitleTrack(
                url: s.filePath,
                lang: s.lang,
                label: s.label,
                isLocal: true,
              ))
          .toList();
      _loadUrlIntoPlayer(
        url: _offlineRecord!.streamUrl,
        headers: _offlineRecord!.headers,
        isOffline: true,
        startPositionMs: startPositionMs,
        subtitles: subs,
      );
      return;
    }

    final stream = _currentStream;
    if (stream == null) return;

    if (stream.isTorrent && stream.magnetUri != null) {
      _loadedTorrentStreamUrl = null;
      NativeTorrentBridge.startMagnet(
        stream.magnetUri!,
        preferredFileIdx: stream.fileIdx,
      );
    } else if (stream.url != null) {
      NativeTorrentBridge.stop();
      _loadUrlIntoPlayer(
        url: stream.url!,
        headers: stream.headers,
        isOffline: false,
        startPositionMs: startPositionMs,
        subtitles: stream.subtitles,
      );
    }
  }

  void _loadUrlIntoPlayer({
    required String url,
    required Map<String, String> headers,
    required bool isOffline,
    required int startPositionMs,
    required List<SubtitleTrack> subtitles,
  }) {
    NativePlayerController.load(
      url: url,
      headers: headers,
      isOffline: isOffline,
      startPositionMs: startPositionMs,
      subtitles: subtitles,
      aspectRatio: _aspectRatio,
      speed: _speed,
    );
  }

  void _checkAutoNext(PlayerEventState ev) {
    final settings = _appController.settings;
    if (!settings.autoPlayNextEpisode) return;
    if (_episodes.isEmpty || _season == null || _episode == null) return;
    final nextEp = _findAdjacentEpisode(1);
    if (nextEp == null) return;
    if (ev.durationMs > 60000 &&
        ev.positionMs > 0 &&
        (ev.durationMs - ev.positionMs) <= 18000 &&
        !_autoNextTriggered) {
      _autoNextTriggered = true;
      _autoNextCountdown = 8;
      _autoNextTimer?.cancel();
      _autoNextTimer = Timer.periodic(const Duration(seconds: 1), (t) {
        if (!mounted) {
          t.cancel();
          return;
        }
        if (_autoNextCountdown <= 1) {
          t.cancel();
          setState(() => _autoNextCountdown = 0);
          _switchToEpisode(nextEp);
        } else {
          setState(() => _autoNextCountdown--);
        }
      });
    }
  }

  MetaVideo? _findAdjacentEpisode(int delta) {
    if (_episodes.isEmpty || _season == null || _episode == null) return null;
    final idx = _episodes.indexWhere(
        (v) => v.season == _season && v.episodeNumber == _episode);
    if (idx < 0) return null;
    final target = idx + delta;
    if (target < 0 || target >= _episodes.length) return null;
    return _episodes[target];
  }

  Future<void> _switchToEpisode(MetaVideo ep) async {
    await _persistWatchHistory();
    final dl = _appController.getDownloadRecord(_metaId, ep.season, ep.episodeNumber);
    if (dl != null && dl.status == DownloadStatus.completed) {
      setState(() {
        _season = ep.season;
        _episode = ep.episodeNumber;
        _episodeTitle = ep.displayTitle;
        _isOffline = true;
        _offlineRecord = dl;
        _activeDrawer = _PlayerDrawer.none;
      });
      _startCurrentSource(startPositionMs: 0);
      return;
    }

    setState(() {
      _season = ep.season;
      _episode = ep.episodeNumber;
      _episodeTitle = ep.displayTitle;
      _isOffline = false;
      _offlineRecord = null;
      _activeDrawer = _PlayerDrawer.none;
      _allStreams = const [];
    });

    StreamSearchState? last;
    await for (final state in _appController.searchStreams(
      metaId: _metaId,
      type: _type,
      season: ep.season,
      episode: ep.episodeNumber,
    )) {
      last = state;
      if (state.streams.isNotEmpty && !state.isSearching) break;
    }
    if (!mounted) return;
    final found = last?.streams ?? const <ResolvedStream>[];
    if (found.isNotEmpty) {
      setState(() {
        _allStreams = found;
        _currentStream = found.first;
      });
      _startCurrentSource(startPositionMs: 0);
    }
  }

  Future<void> _persistWatchHistory() async {
    if (_playerState.durationMs <= 0) return;
    final pos = _playerState.positionMs;
    final dur = _playerState.durationMs;
    final completed = (pos / dur) >= 0.92;
    await _appController.upsertHistory(
          WatchHistoryItem(
            contentKey: AppController.makeContentKey(_metaId, _season, _episode),
            metaId: _metaId,
            type: _type,
            title: _title,
            poster: widget.args.poster,
            backdrop: widget.args.backdrop,
            season: _season,
            episode: _episode,
            episodeTitle: _episodeTitle,
            positionMs: pos,
            durationMs: dur,
            completed: completed,
            updatedAtMs: DateTime.now().millisecondsSinceEpoch,
          ),
        );
  }

  void _scheduleHideControls() {
    _hideHudTimer?.cancel();
    _hideHudTimer = Timer(const Duration(seconds: 4), () {
      if (!mounted) return;
      if (_activeDrawer == _PlayerDrawer.none && _playerState.isPlaying) {
        setState(() => _controlsVisible = false);
      }
    });
  }

  void _showControlsTemporarily() {
    setState(() => _controlsVisible = true);
    _scheduleHideControls();
  }

  void _seekRelative(int deltaMs, String label) {
    final dur = _playerState.durationMs;
    final target = (_playerState.positionMs + deltaMs)
        .clamp(0, dur > 0 ? dur : 1 << 30);
    NativePlayerController.seekTo(target);
    _seekFeedbackTimer?.cancel();
    setState(() => _tapSeekBadge = label);
    _seekFeedbackTimer = Timer(const Duration(milliseconds: 700), () {
      if (mounted) setState(() => _tapSeekBadge = null);
    });
    _scheduleHideControls();
  }

  String _formatDuration(int ms) {
    final totalSec = (ms / 1000).floor().clamp(0, 359999);
    final h = totalSec ~/ 3600;
    final m = (totalSec % 3600) ~/ 60;
    final s = totalSec % 60;
    final mm = m.toString().padLeft(2, '0');
    final ss = s.toString().padLeft(2, '0');
    return h > 0 ? '$h:$mm:$ss' : '$mm:$ss';
  }

  @override
  void dispose() {
    _hideHudTimer?.cancel();
    _historySyncTimer?.cancel();
    _seekFeedbackTimer?.cancel();
    _autoNextTimer?.cancel();
    _playerSub?.cancel();
    _torrentSub?.cancel();
    _persistWatchHistory();
    NativeTorrentBridge.stop();
    NativeSystemBridge.setFullscreen(false);
    NativeSystemBridge.setOrientation('auto');
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final isBuffering = _playerState.isBuffering ||
        (_currentStream?.isTorrent == true && !_torrentState.ready);
    final prevEp = _findAdjacentEpisode(-1);
    final nextEp = _findAdjacentEpisode(1);
    final duration = _playerState.durationMs;
    final position = _dragSeekMs ?? _playerState.positionMs;

    return PopScope(
      canPop: true,
      child: Scaffold(
        backgroundColor: Colors.black,
        body: Stack(
          fit: StackFit.expand,
          children: [
            // Native ExoPlayer TextureView
            AndroidView(
              viewType: 'com.cinestream.app/exo_player',
              creationParamsCodec: const StandardMessageCodec(),
              onPlatformViewCreated: (_) => _onPlatformViewCreated(),
            ),

            // Gesture Layer (Tap, Double-Tap, Vertical Brightness/Volume, Horizontal Seek)
            if (!_isInPip)
              GestureDetector(
                behavior: HitTestBehavior.translucent,
                onTap: () {
                  if (_activeDrawer != _PlayerDrawer.none) {
                    setState(() => _activeDrawer = _PlayerDrawer.none);
                    return;
                  }
                  if (_controlsVisible) {
                    setState(() => _controlsVisible = false);
                  } else {
                    _showControlsTemporarily();
                  }
                },
                onDoubleTapDown: _locked
                    ? null
                    : (details) {
                        final w = MediaQuery.of(context).size.width;
                        if (details.localPosition.dx < w * 0.45) {
                          _seekRelative(-10000, '-10s');
                        } else if (details.localPosition.dx > w * 0.55) {
                          _seekRelative(10000, '+10s');
                        } else {
                          _playerState.isPlaying
                              ? NativePlayerController.pause()
                              : NativePlayerController.play();
                        }
                      },
                onVerticalDragStart: _locked
                    ? null
                    : (details) {
                        final w = MediaQuery.of(context).size.width;
                        setState(() {
                          if (details.localPosition.dx < w * 0.5) {
                            _showBrightnessHud = true;
                          } else {
                            _showVolumeHud = true;
                          }
                        });
                      },
                onVerticalDragUpdate: _locked
                    ? null
                    : (details) {
                        final h = MediaQuery.of(context).size.height;
                        final delta = -details.delta.dy / (h * 0.7);
                        if (_showBrightnessHud) {
                          _brightness = (_brightness + delta).clamp(0.05, 1.0);
                          NativeSystemBridge.setBrightness(_brightness);
                          setState(() {});
                        } else if (_showVolumeHud) {
                          _volume = (_volume + delta).clamp(0.0, 1.0);
                          NativeSystemBridge.setVolume(_volume);
                          setState(() {});
                        }
                      },
                onVerticalDragEnd: (_) {
                  setState(() {
                    _showBrightnessHud = false;
                    _showVolumeHud = false;
                  });
                },
                onHorizontalDragStart: _locked
                    ? null
                    : (_) {
                        if (duration > 0) {
                          setState(() => _dragSeekMs = _playerState.positionMs);
                        }
                      },
                onHorizontalDragUpdate: _locked
                    ? null
                    : (details) {
                        if (duration <= 0 || _dragSeekMs == null) return;
                        final w = MediaQuery.of(context).size.width;
                        final deltaMs = ((details.delta.dx / w) * 90000).round();
                        setState(() {
                          _dragSeekMs = (_dragSeekMs! + deltaMs).clamp(0, duration);
                        });
                      },
                onHorizontalDragEnd: (_) {
                  if (_dragSeekMs != null) {
                    NativePlayerController.seekTo(_dragSeekMs!);
                    setState(() => _dragSeekMs = null);
                  }
                },
                child: const SizedBox.expand(),
              ),

            // Buffering / Torrent Initialization Indicator
            if (isBuffering && !_isInPip)
              Center(
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    const CircularProgressIndicator(
                      color: CineColors.accentBright,
                      strokeWidth: 3,
                    ),
                    if (_torrentState.active) ...[
                      const SizedBox(height: 12),
                      Container(
                        padding: const EdgeInsets.symmetric(
                            horizontal: 14, vertical: 7),
                        decoration: BoxDecoration(
                          color: CineColors.glassBg,
                          borderRadius: BorderRadius.circular(18),
                          border: Border.all(color: CineColors.glassBorder),
                        ),
                        child: Text(
                          _torrentState.error ?? _torrentState.statusText,
                          style: const TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w600,
                            color: Colors.white,
                          ),
                        ),
                      ),
                    ],
                  ],
                ),
              ),

            // Error Banner
            if (_playerState.error != null && !_isInPip)
              Center(
                child: Container(
                  margin: const EdgeInsets.symmetric(horizontal: 28),
                  padding: const EdgeInsets.all(16),
                  decoration: BoxDecoration(
                    color: CineColors.surfaceDark,
                    borderRadius: BorderRadius.circular(16),
                    border: Border.all(color: CineColors.errorRed),
                  ),
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      const Icon(Icons.error_outline_rounded,
                          color: CineColors.errorRed, size: 32),
                      const SizedBox(height: 8),
                      Text(
                        _playerState.error!,
                        textAlign: TextAlign.center,
                        style: const TextStyle(color: Colors.white, fontSize: 13),
                      ),
                      const SizedBox(height: 12),
                      Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          if (_allStreams.length > 1)
                            ElevatedButton(
                              style: ElevatedButton.styleFrom(
                                backgroundColor: CineColors.accent,
                                foregroundColor: Colors.white,
                              ),
                              onPressed: () => setState(
                                  () => _activeDrawer = _PlayerDrawer.sources),
                              child: const Text('Switch Source'),
                            ),
                          const SizedBox(width: 10),
                          OutlinedButton(
                            onPressed: () => _startCurrentSource(
                                startPositionMs: _playerState.positionMs),
                            child: const Text('Retry'),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
              ),

            // Tap Seek Pill (-10s / +10s)
            if (_tapSeekBadge != null && !_isInPip)
              Center(
                child: Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 18, vertical: 10),
                  decoration: BoxDecoration(
                    color: CineColors.glassBg,
                    borderRadius: BorderRadius.circular(24),
                    border: Border.all(color: CineColors.glassBorder),
                  ),
                  child: Text(
                    _tapSeekBadge!,
                    style: const TextStyle(
                      fontSize: 18,
                      fontWeight: FontWeight.w800,
                      color: Colors.white,
                    ),
                  ),
                ),
              ),

            // Drag Seek Preview Pill
            if (_dragSeekMs != null && !_isInPip)
              Center(
                child: Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 18, vertical: 10),
                  decoration: BoxDecoration(
                    color: CineColors.glassBg,
                    borderRadius: BorderRadius.circular(20),
                    border: Border.all(color: CineColors.glassBorder),
                  ),
                  child: Text(
                    '${_formatDuration(_dragSeekMs!)} / ${_formatDuration(duration)}',
                    style: const TextStyle(
                      fontSize: 16,
                      fontWeight: FontWeight.w700,
                      color: Colors.white,
                    ),
                  ),
                ),
              ),

            // Brightness / Volume Capsule HUD
            if ((_showBrightnessHud || _showVolumeHud) && !_isInPip)
              Positioned(
                left: _showBrightnessHud ? 24 : null,
                right: _showVolumeHud ? 24 : null,
                top: 0,
                bottom: 0,
                child: Center(
                  child: Container(
                    padding: const EdgeInsets.symmetric(
                        horizontal: 12, vertical: 14),
                    decoration: BoxDecoration(
                      color: CineColors.glassBg,
                      borderRadius: BorderRadius.circular(20),
                      border: Border.all(color: CineColors.glassBorder),
                    ),
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Icon(
                          _showBrightnessHud
                              ? Icons.brightness_high_rounded
                              : Icons.volume_up_rounded,
                          color: Colors.white,
                          size: 20,
                        ),
                        const SizedBox(height: 8),
                        SizedBox(
                          height: 96,
                          width: 6,
                          child: RotatedBox(
                            quarterTurns: 3,
                            child: LinearProgressIndicator(
                              value: _showBrightnessHud ? _brightness : _volume,
                              backgroundColor: Colors.white24,
                              valueColor: const AlwaysStoppedAnimation<Color>(
                                  CineColors.accentBright),
                            ),
                          ),
                        ),
                        const SizedBox(height: 6),
                        Text(
                          '${((_showBrightnessHud ? _brightness : _volume) * 100).round()}%',
                          style: const TextStyle(
                            fontSize: 11,
                            fontWeight: FontWeight.w700,
                            color: Colors.white,
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),

            // Auto-Next Episode Countdown Card
            if (_autoNextCountdown > 0 && nextEp != null && !_isInPip)
              Positioned(
                right: 20,
                bottom: 96,
                child: Container(
                  padding: const EdgeInsets.all(14),
                  decoration: BoxDecoration(
                    color: CineColors.surfaceDark.withValues(alpha: 0.94),
                    borderRadius: BorderRadius.circular(16),
                    border: Border.all(color: CineColors.glassBorder),
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            'Next Episode in ${_autoNextCountdown}s',
                            style: const TextStyle(
                              fontSize: 12,
                              fontWeight: FontWeight.w700,
                              color: CineColors.skyAccent,
                            ),
                          ),
                          Text(
                            'S${nextEp.season}E${nextEp.episodeNumber} • ${nextEp.displayTitle}',
                            style: const TextStyle(
                              fontSize: 13,
                              fontWeight: FontWeight.w700,
                              color: Colors.white,
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(width: 12),
                      ElevatedButton(
                        style: ElevatedButton.styleFrom(
                          backgroundColor: CineColors.accent,
                          foregroundColor: Colors.white,
                        ),
                        onPressed: () => _switchToEpisode(nextEp),
                        child: const Text('Play Now'),
                      ),
                    ],
                  ),
                ),
              ),

            // Player HUD Controls Overlay
            if (_controlsVisible && !_isInPip)
              AnimatedOpacity(
                opacity: _controlsVisible ? 1 : 0,
                duration: const Duration(milliseconds: 200),
                child: _locked
                    ? Align(
                        alignment: Alignment.centerLeft,
                        child: Padding(
                          padding: const EdgeInsets.only(left: 20),
                          child: GlassIconButton(
                            icon: Icons.lock_rounded,
                            tooltip: 'Unlock Controls',
                            onPressed: () {
                              setState(() => _locked = false);
                              _scheduleHideControls();
                            },
                          ),
                        ),
                      )
                    : Container(
                        decoration: const BoxDecoration(
                          gradient: LinearGradient(
                            begin: Alignment.topCenter,
                            end: Alignment.bottomCenter,
                            colors: [
                              Color(0xAA000000),
                              Colors.transparent,
                              Colors.transparent,
                              Color(0xCC000000),
                            ],
                            stops: [0.0, 0.25, 0.72, 1.0],
                          ),
                        ),
                        child: SafeArea(
                          child: Column(
                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                            children: [
                              // Top Player Bar
                              Padding(
                                padding: const EdgeInsets.symmetric(
                                    horizontal: 14, vertical: 8),
                                child: Row(
                                  children: [
                                    GlassIconButton(
                                      icon: Icons.arrow_back_rounded,
                                      tooltip: 'Back',
                                      onPressed: () =>
                                          Navigator.of(context).pop(),
                                    ),
                                    const SizedBox(width: 12),
                                    Expanded(
                                      child: Column(
                                        crossAxisAlignment:
                                            CrossAxisAlignment.start,
                                        children: [
                                          Text(
                                            _title,
                                            maxLines: 1,
                                            overflow: TextOverflow.ellipsis,
                                            style: const TextStyle(
                                              fontSize: 16,
                                              fontWeight: FontWeight.w800,
                                              color: Colors.white,
                                            ),
                                          ),
                                          if (_season != null &&
                                              _episode != null)
                                            Text(
                                              'S${_season.toString().padLeft(2, '0')}E${_episode.toString().padLeft(2, '0')}${_episodeTitle != null ? ' • $_episodeTitle' : ''}',
                                              maxLines: 1,
                                              overflow: TextOverflow.ellipsis,
                                              style: const TextStyle(
                                                fontSize: 12,
                                                color: CineColors.textSecondary,
                                              ),
                                            ),
                                        ],
                                      ),
                                    ),
                                    if (_torrentState.active &&
                                        _torrentState.ready) ...[
                                      BadgePill(
                                        text: _torrentState.statusText,
                                        bgColor: CineColors.goldBadge
                                            .withValues(alpha: 0.22),
                                        textColor: CineColors.goldBadge,
                                      ),
                                      const SizedBox(width: 8),
                                    ],
                                    GlassIconButton(
                                      icon: Icons.lock_open_rounded,
                                      tooltip: 'Lock',
                                      onPressed: () =>
                                          setState(() => _locked = true),
                                    ),
                                    const SizedBox(width: 8),
                                    GlassIconButton(
                                      icon: Icons.screen_rotation_rounded,
                                      tooltip: 'Rotate',
                                      onPressed: () {
                                        _isLandscape = !_isLandscape;
                                        NativeSystemBridge.setOrientation(
                                          _isLandscape
                                              ? 'landscape'
                                              : 'portrait',
                                        );
                                      },
                                    ),
                                    const SizedBox(width: 8),
                                    GlassIconButton(
                                      icon: Icons.picture_in_picture_alt_rounded,
                                      tooltip: 'PiP',
                                      onPressed: () =>
                                          NativeSystemBridge.enterPip(),
                                    ),
                                  ],
                                ),
                              ),

                              // Center Transport Row
                              Row(
                                mainAxisAlignment: MainAxisAlignment.center,
                                children: [
                                  if (prevEp != null) ...[
                                    GlassIconButton(
                                      icon: Icons.skip_previous_rounded,
                                      tooltip: 'Previous Episode',
                                      size: 46,
                                      onPressed: () => _switchToEpisode(prevEp),
                                    ),
                                    const SizedBox(width: 18),
                                  ],
                                  GlassIconButton(
                                    icon: Icons.replay_10_rounded,
                                    tooltip: 'Rewind 10s',
                                    size: 50,
                                    onPressed: () =>
                                        _seekRelative(-10000, '-10s'),
                                  ),
                                  const SizedBox(width: 24),
                                  InkWell(
                                    borderRadius: BorderRadius.circular(34),
                                    onTap: () {
                                      _playerState.isPlaying
                                          ? NativePlayerController.pause()
                                          : NativePlayerController.play();
                                      _scheduleHideControls();
                                    },
                                    child: Container(
                                      width: 64,
                                      height: 64,
                                      decoration: const BoxDecoration(
                                        gradient: CineGradients.primary,
                                        shape: BoxShape.circle,
                                      ),
                                      child: Icon(
                                        _playerState.isPlaying
                                            ? Icons.pause_rounded
                                            : Icons.play_arrow_rounded,
                                        color: Colors.white,
                                        size: 36,
                                      ),
                                    ),
                                  ),
                                  const SizedBox(width: 24),
                                  GlassIconButton(
                                    icon: Icons.forward_10_rounded,
                                    tooltip: 'Forward 10s',
                                    size: 50,
                                    onPressed: () =>
                                        _seekRelative(10000, '+10s'),
                                  ),
                                  if (nextEp != null) ...[
                                    const SizedBox(width: 18),
                                    GlassIconButton(
                                      icon: Icons.skip_next_rounded,
                                      tooltip: 'Next Episode',
                                      size: 46,
                                      onPressed: () => _switchToEpisode(nextEp),
                                    ),
                                  ],
                                ],
                              ),

                              // Bottom Timeline + Action Pills
                              Padding(
                                padding: const EdgeInsets.fromLTRB(
                                    16, 0, 16, 10),
                                child: Column(
                                  children: [
                                    Row(
                                      children: [
                                        Text(
                                          _formatDuration(position),
                                          style: const TextStyle(
                                            fontSize: 12,
                                            fontWeight: FontWeight.w600,
                                            color: Colors.white,
                                          ),
                                        ),
                                        Expanded(
                                          child: SliderTheme(
                                            data: SliderTheme.of(context)
                                                .copyWith(
                                              trackHeight: 3.5,
                                              thumbShape:
                                                  const RoundSliderThumbShape(
                                                      enabledThumbRadius: 7),
                                              activeTrackColor:
                                                  CineColors.accentBright,
                                              inactiveTrackColor:
                                                  Colors.white24,
                                              thumbColor: Colors.white,
                                            ),
                                            child: Slider(
                                              min: 0,
                                              max: (duration > 0 ? duration : 1)
                                                  .toDouble(),
                                              value: position
                                                  .clamp(0,
                                                      duration > 0 ? duration : 1)
                                                  .toDouble(),
                                              onChanged: (val) {
                                                setState(() =>
                                                    _dragSeekMs = val.round());
                                              },
                                              onChangeEnd: (val) {
                                                NativePlayerController.seekTo(
                                                    val.round());
                                                setState(
                                                    () => _dragSeekMs = null);
                                                _scheduleHideControls();
                                              },
                                            ),
                                          ),
                                        ),
                                        Text(
                                          _formatDuration(duration),
                                          style: const TextStyle(
                                            fontSize: 12,
                                            fontWeight: FontWeight.w600,
                                            color: CineColors.textSecondary,
                                          ),
                                        ),
                                      ],
                                    ),
                                    SingleChildScrollView(
                                      scrollDirection: Axis.horizontal,
                                      child: Row(
                                        children: [
                                          _PlayerActionChip(
                                            icon: Icons.speed_rounded,
                                            label: '${_speed}x',
                                            onTap: () => setState(() =>
                                                _activeDrawer =
                                                    _PlayerDrawer.speed),
                                          ),
                                          _PlayerActionChip(
                                            icon: Icons.aspect_ratio_rounded,
                                            label: _aspectRatio.label,
                                            onTap: () => setState(() =>
                                                _activeDrawer =
                                                    _PlayerDrawer.aspect),
                                          ),
                                          _PlayerActionChip(
                                            icon: Icons.audiotrack_rounded,
                                            label: 'Audio',
                                            onTap: () => setState(() =>
                                                _activeDrawer =
                                                    _PlayerDrawer.audio),
                                          ),
                                          _PlayerActionChip(
                                            icon: Icons.subtitles_rounded,
                                            label: 'Subtitles',
                                            onTap: () => setState(() =>
                                                _activeDrawer =
                                                    _PlayerDrawer.subtitles),
                                          ),
                                          if (_allStreams.isNotEmpty)
                                            _PlayerActionChip(
                                              icon: Icons.tune_rounded,
                                              label: 'Sources',
                                              onTap: () => setState(() =>
                                                  _activeDrawer =
                                                      _PlayerDrawer.sources),
                                            ),
                                          if (_episodes.isNotEmpty)
                                            _PlayerActionChip(
                                              icon: Icons.list_rounded,
                                              label: 'Episodes',
                                              onTap: () => setState(() =>
                                                  _activeDrawer =
                                                      _PlayerDrawer.episodes),
                                            ),
                                        ],
                                      ),
                                    ),
                                  ],
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
              ),

            // Side Slide-In Panel for Speed / Aspect / Audio / Subtitles / Sources / Episodes
            if (_activeDrawer != _PlayerDrawer.none && !_isInPip)
              Align(
                alignment: Alignment.centerRight,
                child: Container(
                  width: 310,
                  height: double.infinity,
                  color: CineColors.surfaceDark.withValues(alpha: 0.96),
                  padding: const EdgeInsets.fromLTRB(16, 20, 16, 16),
                  child: SafeArea(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Row(
                          mainAxisAlignment: MainAxisAlignment.spaceBetween,
                          children: [
                            Text(
                              switch (_activeDrawer) {
                                _PlayerDrawer.speed => 'Playback Speed',
                                _PlayerDrawer.aspect => 'Aspect Ratio',
                                _PlayerDrawer.audio => 'Audio Tracks',
                                _PlayerDrawer.subtitles => 'Subtitles',
                                _PlayerDrawer.sources => 'Switch Source',
                                _PlayerDrawer.episodes => 'Episodes',
                                _PlayerDrawer.none => '',
                              },
                              style: Theme.of(context).textTheme.titleLarge,
                            ),
                            IconButton(
                              icon: const Icon(Icons.close_rounded,
                                  color: Colors.white),
                              onPressed: () => setState(
                                  () => _activeDrawer = _PlayerDrawer.none),
                            ),
                          ],
                        ),
                        const Divider(color: CineColors.dividerSubtle),
                        Expanded(child: _buildDrawerContent()),
                      ],
                    ),
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }

  Widget _buildDrawerContent() {
    switch (_activeDrawer) {
      case _PlayerDrawer.speed:
        const speeds = [0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0];
        return ListView(
          children: speeds.map((s) {
            final active = (_speed - s).abs() < 0.05;
            return ListTile(
              title: Text('${s}x',
                  style: TextStyle(
                      color: active ? CineColors.accentBright : Colors.white,
                      fontWeight: active ? FontWeight.w800 : FontWeight.w500)),
              trailing: active
                  ? const Icon(Icons.check_rounded,
                      color: CineColors.accentBright)
                  : null,
              onTap: () {
                setState(() {
                  _speed = s;
                  _activeDrawer = _PlayerDrawer.none;
                });
                NativePlayerController.setSpeed(s);
              },
            );
          }).toList(),
        );

      case _PlayerDrawer.aspect:
        return ListView(
          children: AspectRatioMode.values.map((m) {
            final active = m == _aspectRatio;
            return ListTile(
              title: Text(m.label,
                  style: TextStyle(
                      color: active ? CineColors.accentBright : Colors.white,
                      fontWeight: active ? FontWeight.w800 : FontWeight.w500)),
              trailing: active
                  ? const Icon(Icons.check_rounded,
                      color: CineColors.accentBright)
                  : null,
              onTap: () {
                setState(() {
                  _aspectRatio = m;
                  _activeDrawer = _PlayerDrawer.none;
                });
                NativePlayerController.setAspectRatio(m);
              },
            );
          }).toList(),
        );

      case _PlayerDrawer.audio:
        final tracks = _playerState.audioTracks;
        if (tracks.isEmpty) {
          return const Center(
            child: Text('No alternate audio tracks detected.',
                style: TextStyle(color: CineColors.textMuted)),
          );
        }
        return ListView(
          children: tracks.map((t) {
            return ListTile(
              title: Text(t.label,
                  style: TextStyle(
                      color:
                          t.selected ? CineColors.accentBright : Colors.white)),
              trailing: t.selected
                  ? const Icon(Icons.check_rounded,
                      color: CineColors.accentBright)
                  : null,
              onTap: () {
                NativePlayerController.selectAudioTrack(
                    t.groupIndex, t.trackIndex);
                setState(() => _activeDrawer = _PlayerDrawer.none);
              },
            );
          }).toList(),
        );

      case _PlayerDrawer.subtitles:
        final tracks = _playerState.subtitleTracks;
        return ListView(
          children: [
            ListTile(
              title: Text(
                'Off',
                style: TextStyle(
                  color: _playerState.subtitlesDisabled
                      ? CineColors.accentBright
                      : Colors.white,
                ),
              ),
              trailing: _playerState.subtitlesDisabled
                  ? const Icon(Icons.check_rounded,
                      color: CineColors.accentBright)
                  : null,
              onTap: () {
                NativePlayerController.disableSubtitles();
                setState(() => _activeDrawer = _PlayerDrawer.none);
              },
            ),
            ...tracks.map((t) {
              final active = t.selected && !_playerState.subtitlesDisabled;
              return ListTile(
                title: Text(
                  t.label,
                  style: TextStyle(
                      color: active ? CineColors.accentBright : Colors.white),
                ),
                trailing: active
                    ? const Icon(Icons.check_rounded,
                        color: CineColors.accentBright)
                    : null,
                onTap: () {
                  NativePlayerController.selectSubtitleTrack(
                      t.groupIndex, t.trackIndex);
                  setState(() => _activeDrawer = _PlayerDrawer.none);
                },
              );
            }),
          ],
        );

      case _PlayerDrawer.sources:
        return ListView.separated(
          itemCount: _allStreams.length,
          separatorBuilder: (_, _) => const SizedBox(height: 8),
          itemBuilder: (context, idx) {
            final s = _allStreams[idx];
            final active = s.id == _currentStream?.id;
            return InkWell(
              borderRadius: BorderRadius.circular(12),
              onTap: () {
                final pos = _playerState.positionMs;
                setState(() {
                  _currentStream = s;
                  _isOffline = false;
                  _activeDrawer = _PlayerDrawer.none;
                });
                _startCurrentSource(startPositionMs: pos);
              },
              child: Container(
                padding: const EdgeInsets.all(10),
                decoration: BoxDecoration(
                  color: active
                      ? CineColors.accent.withValues(alpha: 0.16)
                      : CineColors.surfaceElevated,
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(
                      color: active
                          ? CineColors.accentBright
                          : CineColors.glassBorder),
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        QualityBadge(quality: s.quality),
                        const SizedBox(width: 6),
                        FormatBadge(format: s.format),
                        const Spacer(),
                        if (active)
                          const Icon(Icons.check_circle_rounded,
                              size: 16, color: CineColors.accentBright),
                      ],
                    ),
                    const SizedBox(height: 4),
                    Text(s.title,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: const TextStyle(
                            color: Colors.white,
                            fontSize: 12.5,
                            fontWeight: FontWeight.w700)),
                    Text(s.providerName,
                        style: const TextStyle(
                            color: CineColors.skyAccent, fontSize: 11)),
                  ],
                ),
              ),
            );
          },
        );

      case _PlayerDrawer.episodes:
        return ListView.separated(
          itemCount: _episodes.length,
          separatorBuilder: (_, _) => const SizedBox(height: 8),
          itemBuilder: (context, idx) {
            final ep = _episodes[idx];
            final active =
                ep.season == _season && ep.episodeNumber == _episode;
            return ListTile(
              tileColor: active
                  ? CineColors.accent.withValues(alpha: 0.16)
                  : CineColors.surfaceElevated,
              shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(10)),
              title: Text(
                'S${ep.season}E${ep.episodeNumber} • ${ep.displayTitle}',
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(
                    color: active ? CineColors.accentBright : Colors.white,
                    fontSize: 13,
                    fontWeight: FontWeight.w600),
              ),
              onTap: () => _switchToEpisode(ep),
            );
          },
        );

      case _PlayerDrawer.none:
        return const SizedBox.shrink();
    }
  }
}

class _PlayerActionChip extends StatelessWidget {
  final IconData icon;
  final String label;
  final VoidCallback onTap;

  const _PlayerActionChip({
    required this.icon,
    required this.label,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(right: 8),
      child: InkWell(
        borderRadius: BorderRadius.circular(18),
        onTap: onTap,
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 6),
          decoration: BoxDecoration(
            color: CineColors.glassBg,
            borderRadius: BorderRadius.circular(18),
            border: Border.all(color: CineColors.glassBorder),
          ),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(icon, size: 15, color: Colors.white),
              const SizedBox(width: 5),
              Text(
                label,
                style: const TextStyle(
                  fontSize: 11.5,
                  fontWeight: FontWeight.w700,
                  color: Colors.white,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
