import 'dart:async';
import 'package:flutter/services.dart';
import '../models/models.dart';

class NativeQuickJsBridge {
  static const _channel = MethodChannel('com.cinestream.app/quickjs');

  static Future<String> executeProvider({
    required String scriptUrl,
    required String tmdbId,
    required String mediaType,
    int? season,
    int? episode,
    String? extraArgsJson,
  }) async {
    try {
      final res = await _channel.invokeMethod<String>('executeProvider', {
        'scriptUrl': scriptUrl,
        'tmdbId': tmdbId,
        'mediaType': mediaType,
        'season': season,
        'episode': episode,
        'extraArgsJson': extraArgsJson,
      });
      return res ?? '[]';
    } catch (_) {
      return '[]';
    }
  }

  static Future<int> getScriptCacheSizeBytes() async {
    try {
      final val = await _channel.invokeMethod<num>('getScriptCacheSizeBytes');
      return val?.toInt() ?? 0;
    } catch (_) {
      return 0;
    }
  }

  static Future<void> clearScriptCache() async {
    try {
      await _channel.invokeMethod('clearScriptCache');
    } catch (_) {}
  }
}

class NativeTorrentBridge {
  static const _channel = MethodChannel('com.cinestream.app/torrent');
  static const _events = EventChannel('com.cinestream.app/torrent_events');

  static Stream<TorrentHudState> get events => _events
      .receiveBroadcastStream()
      .where((e) => e is Map)
      .map((e) => TorrentHudState.fromMap(e as Map));

  static Future<void> startMagnet(String magnetUri, {int? preferredFileIdx}) async {
    try {
      await _channel.invokeMethod('startMagnet', {
        'magnetUri': magnetUri,
        'preferredFileIdx': preferredFileIdx,
      });
    } catch (_) {}
  }

  static Future<void> stop() async {
    try {
      await _channel.invokeMethod('stop');
    } catch (_) {}
  }
}

class NativeDownloadBridge {
  static const _channel = MethodChannel('com.cinestream.app/downloads');
  static const _events = EventChannel('com.cinestream.app/download_events');

  static Stream<Map<dynamic, dynamic>> get events =>
      _events.receiveBroadcastStream().where((e) => e is Map).cast<Map>();

  static Future<bool> enqueueDownload({
    required String downloadId,
    required String streamUrl,
    required Map<String, String> headers,
    required List<SubtitleTrack> subtitles,
  }) async {
    try {
      final ok = await _channel.invokeMethod<bool>('enqueueDownload', {
        'downloadId': downloadId,
        'streamUrl': streamUrl,
        'headers': headers,
        'subtitles': subtitles
            .map((s) => {
                  'url': s.url,
                  'lang': s.lang,
                  'label': s.displayLabel,
                })
            .toList(),
      });
      return ok ?? false;
    } catch (_) {
      return false;
    }
  }

  static Future<void> pause(String downloadId) async {
    try {
      await _channel.invokeMethod('pause', {'downloadId': downloadId});
    } catch (_) {}
  }

  static Future<void> resume(String downloadId) async {
    try {
      await _channel.invokeMethod('resume', {'downloadId': downloadId});
    } catch (_) {}
  }

  static Future<void> retry(
    String downloadId,
    String streamUrl,
    Map<String, String> headers,
  ) async {
    try {
      await _channel.invokeMethod('retry', {
        'downloadId': downloadId,
        'streamUrl': streamUrl,
        'headers': headers,
      });
    } catch (_) {}
  }

  static Future<void> pauseAll() async {
    try {
      await _channel.invokeMethod('pauseAll');
    } catch (_) {}
  }

  static Future<void> resumeAll() async {
    try {
      await _channel.invokeMethod('resumeAll');
    } catch (_) {}
  }

  static Future<void> delete(String downloadId) async {
    try {
      await _channel.invokeMethod('delete', {'downloadId': downloadId});
    } catch (_) {}
  }

  static Future<void> deleteAll() async {
    try {
      await _channel.invokeMethod('deleteAll');
    } catch (_) {}
  }

  static Future<int> getVaultSizeBytes() async {
    try {
      final val = await _channel.invokeMethod<num>('getVaultSizeBytes');
      return val?.toInt() ?? 0;
    } catch (_) {
      return 0;
    }
  }

  static Future<List<Map<dynamic, dynamic>>> syncAll() async {
    try {
      final list = await _channel.invokeMethod<List>('syncAll');
      return list?.whereType<Map>().toList() ?? const [];
    } catch (_) {
      return const [];
    }
  }
}

class NativePlayerController {
  static const _channel = MethodChannel('com.cinestream.app/player');
  static const _events = EventChannel('com.cinestream.app/player_events');

  static Stream<PlayerEventState> get events => _events
      .receiveBroadcastStream()
      .where((e) => e is Map)
      .map((e) => PlayerEventState.fromMap(e as Map));

  static Future<void> load({
    required String url,
    Map<String, String> headers = const {},
    bool isOffline = false,
    int startPositionMs = 0,
    List<SubtitleTrack> subtitles = const [],
    AspectRatioMode aspectRatio = AspectRatioMode.fit,
    double speed = 1.0,
  }) async {
    try {
      await _channel.invokeMethod('load', {
        'url': url,
        'headers': headers,
        'isOffline': isOffline,
        'startPositionMs': startPositionMs,
        'subtitles': subtitles.map((s) => s.toJson()).toList(),
        'aspectRatio': aspectRatio.nativeKey,
        'speed': speed,
      });
    } catch (_) {}
  }

  static Future<void> play() async {
    try {
      await _channel.invokeMethod('play');
    } catch (_) {}
  }

  static Future<void> pause() async {
    try {
      await _channel.invokeMethod('pause');
    } catch (_) {}
  }

  static Future<void> seekTo(int positionMs) async {
    try {
      await _channel.invokeMethod('seekTo', {'positionMs': positionMs});
    } catch (_) {}
  }

  static Future<void> setSpeed(double speed) async {
    try {
      await _channel.invokeMethod('setSpeed', {'speed': speed});
    } catch (_) {}
  }

  static Future<void> setAspectRatio(AspectRatioMode mode) async {
    try {
      await _channel.invokeMethod('setAspectRatio', {'mode': mode.nativeKey});
    } catch (_) {}
  }

  static Future<void> selectAudioTrack(int groupIndex, int trackIndex) async {
    try {
      await _channel.invokeMethod('selectAudioTrack', {
        'groupIndex': groupIndex,
        'trackIndex': trackIndex,
      });
    } catch (_) {}
  }

  static Future<void> selectSubtitleTrack(int groupIndex, int trackIndex) async {
    try {
      await _channel.invokeMethod('selectSubtitleTrack', {
        'groupIndex': groupIndex,
        'trackIndex': trackIndex,
      });
    } catch (_) {}
  }

  static Future<void> disableSubtitles() async {
    try {
      await _channel.invokeMethod('disableSubtitles');
    } catch (_) {}
  }
}

class NativeSystemBridge {
  static const _channel = MethodChannel('com.cinestream.app/system');

  static void listenPipChanges(void Function(bool isInPip) onChanged) {
    _channel.setMethodCallHandler((call) async {
      if (call.method == 'onPipChanged') {
        onChanged(call.arguments == true);
      }
    });
  }

  static Future<void> setOrientation(String mode) async {
    try {
      await _channel.invokeMethod('setOrientation', {'mode': mode});
    } catch (_) {}
  }

  static Future<void> setFullscreen(bool enabled) async {
    try {
      await _channel.invokeMethod('setFullscreen', {'enabled': enabled});
    } catch (_) {}
  }

  static Future<bool> enterPip() async {
    try {
      return await _channel.invokeMethod<bool>('enterPip') ?? false;
    } catch (_) {
      return false;
    }
  }

  static Future<double> getBrightness() async {
    try {
      return (await _channel.invokeMethod<num>('getBrightness'))?.toDouble() ??
          0.5;
    } catch (_) {
      return 0.5;
    }
  }

  static Future<void> setBrightness(double value) async {
    try {
      await _channel.invokeMethod('setBrightness', {'value': value});
    } catch (_) {}
  }

  static Future<double> getVolume() async {
    try {
      return (await _channel.invokeMethod<num>('getVolume'))?.toDouble() ?? 0.5;
    } catch (_) {
      return 0.5;
    }
  }

  static Future<void> setVolume(double value) async {
    try {
      await _channel.invokeMethod('setVolume', {'value': value});
    } catch (_) {}
  }

  static Future<void> shareText(String text, {String subject = ''}) async {
    try {
      await _channel.invokeMethod('shareText', {
        'text': text,
        'subject': subject,
      });
    } catch (_) {}
  }

  static Future<bool> openUrl(String url) async {
    try {
      return await _channel.invokeMethod<bool>('openUrl', {'url': url}) ??
          false;
    } catch (_) {
      return false;
    }
  }

  static Future<Map<String, String>> getAppInfo() async {
    try {
      final res = await _channel.invokeMethod<Map>('getAppInfo');
      return {
        'versionName': res?['versionName']?.toString() ?? '1.0.0',
        'versionCode': res?['versionCode']?.toString() ?? '1',
        'abi': res?['abi']?.toString() ?? 'arm64-v8a',
      };
    } catch (_) {
      return const {
        'versionName': '1.0.0',
        'versionCode': '1',
        'abi': 'arm64-v8a',
      };
    }
  }
}
