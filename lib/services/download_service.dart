import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:http/http.dart' as http;
import 'package:permission_handler/permission_handler.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../models/media_item.dart';

enum DlStatus { queued, downloading, paused, completed, failed }

class DownloadTask {
  DownloadTask(this.item) : total = item.fileSizeBytes;
  final MediaItem item;
  DlStatus status = DlStatus.queued;
  int received = 0;
  int total;
  double speed = 0;
  String? path;
  String? dir;
  String? error;

  double get progress => total > 0 ? (received / total).clamp(0.0, 1.0).toDouble() : 0;

  Map<String, dynamic> toJson() => {
        'item': item.toJson(),
        'status': status.name,
        'received': received,
        'total': total,
        'path': path,
        'dir': dir,
      };

  factory DownloadTask.fromJson(Map<String, dynamic> j) {
    final t = DownloadTask(MediaItem.fromJson(Map<String, dynamic>.from(j['item'])));
    t.status = DlStatus.values.firstWhere((s) => s.name == j['status'], orElse: () => DlStatus.paused);
    t.received = j['received'] ?? 0;
    t.total = j['total'] ?? t.total;
    t.path = j['path'];
    t.dir = j['dir'];
    return t;
  }
}

class DownloadManager extends ChangeNotifier {
  DownloadManager._();
  static final instance = DownloadManager._();

  static const _ch = MethodChannel('com.cineflix.app/storage');
  static const _prefKey = 'downloads_v1';

  final Map<String, DownloadTask> _tasks = {};
  final Map<String, http.Client> _clients = {};
  bool _serviceOn = false;
  DateTime _lastNotify = DateTime.fromMillisecondsSinceEpoch(0);
  DateTime _lastPersist = DateTime.fromMillisecondsSinceEpoch(0);

  List<DownloadTask> get active =>
      _tasks.values.where((t) => t.status != DlStatus.completed).toList();
  List<DownloadTask> get completed =>
      _tasks.values.where((t) => t.status == DlStatus.completed).toList();
  DownloadTask? taskFor(String id) => _tasks[id];

  Future<void> init() async {
    final p = await SharedPreferences.getInstance();
    for (final s in p.getStringList(_prefKey) ?? <String>[]) {
      try {
        final t = DownloadTask.fromJson(jsonDecode(s));
        if (t.status == DlStatus.completed) {
          if (t.path == null || !File(t.path!).existsSync()) continue;
        } else {
          t.status = DlStatus.paused;
          t.speed = 0;
        }
        _tasks[t.item.id] = t;
      } catch (_) {}
    }
  }

  Future<void> start(MediaItem item) async {
    final existing = _tasks[item.id];
    if (existing != null) {
      if (existing.status == DlStatus.paused || existing.status == DlStatus.failed) {
        await resume(item.id);
      }
      return;
    }
    final t = DownloadTask(item);
    _tasks[item.id] = t;
    notifyListeners();
    await _askPermissionsOnce();
    unawaited(_run(t));
  }

  Future<void> pause(String id) async {
    final t = _tasks[id];
    if (t == null || t.status != DlStatus.downloading) return;
    t.status = DlStatus.paused;
    t.speed = 0;
    _clients[id]?.close();
    await _persist();
    notifyListeners();
  }

  Future<void> resume(String id) async {
    final t = _tasks[id];
    if (t == null || t.status == DlStatus.downloading || t.status == DlStatus.completed) return;
    unawaited(_run(t));
  }

  Future<void> delete(String id) async {
    final t = _tasks.remove(id);
    if (t == null) return;
    _clients[id]?.close();
    t.status = DlStatus.paused;
    try {
      if (t.path != null) await File(t.path!).delete();
    } catch (_) {}
    if (t.dir != null) {
      try {
        await File('${t.dir}/${t.item.id}.${t.item.ext}.part').delete();
      } catch (_) {}
    }
    await _syncService();
    await _persist();
    notifyListeners();
  }

  Future<Map<String, int>> storageInfo() async {
    try {
      final m = await _ch.invokeMapMethod<String, dynamic>('storageInfo');
      return {'total': (m?['total'] ?? 0) as int, 'free': (m?['free'] ?? 0) as int};
    } catch (_) {
      return {'total': 0, 'free': 0};
    }
  }

  Future<void> _askPermissionsOnce() async {
    final p = await SharedPreferences.getInstance();
    if (p.getBool('perm_asked') == true) return;
    await p.setBool('perm_asked', true);
    try {
      await Permission.notification.request();
      if (!await Permission.manageExternalStorage.isGranted) {
        await Permission.manageExternalStorage.request();
      }
    } catch (_) {}
  }

  Future<String> _resolveDir() async {
    final d = await _ch.invokeMethod<String>('getDownloadDir');
    return d!;
  }

  Future<void> _run(DownloadTask t) async {
    t.status = DlStatus.downloading;
    t.error = null;
    notifyListeners();
    await _syncService();

    final client = http.Client();
    _clients[t.item.id] = client;
    IOSink? sink;
    try {
      final dir = t.dir ??= await _resolveDir();
      await Directory(dir).create(recursive: true);
      final part = File('$dir/${t.item.id}.${t.item.ext}.part');
      var start = await part.exists() ? await part.length() : 0;

      final req = http.Request('GET', Uri.parse(t.item.downloadUrl));
      req.headers['User-Agent'] = 'Mozilla/5.0 (Linux; Android 13) CineFlix/1.0';
      if (start > 0) req.headers['Range'] = 'bytes=$start-';
      final res = await client.send(req);

      if (res.statusCode == 200) {
        start = 0;
      } else if (res.statusCode != 206) {
        throw HttpException('HTTP ${res.statusCode}');
      }
      final len = res.contentLength;
      if (len != null && len > 0) t.total = start + len;
      t.received = start;

      sink = part.openWrite(mode: start > 0 ? FileMode.append : FileMode.write);
      var lastT = DateTime.now();
      var lastB = t.received;

      await for (final chunk in res.stream) {
        sink.add(chunk);
        t.received += chunk.length;
        final now = DateTime.now();
        final ms = now.difference(lastT).inMilliseconds;
        if (ms >= 1000) {
          t.speed = (t.received - lastB) * 1000 / ms;
          lastT = now;
          lastB = t.received;
        }
        if (now.difference(_lastNotify).inMilliseconds > 400) {
          _lastNotify = now;
          notifyListeners();
        }
        if (now.difference(_lastPersist).inSeconds >= 3) {
          _lastPersist = now;
          unawaited(_persist());
        }
      }

      await sink.flush();
      await sink.close();
      sink = null;

      if (t.total > 0 && t.received < t.total) {
        throw const HttpException('Connection closed early');
      }
      final fin = File('$dir/${t.item.id}.${t.item.ext}');
      if (await fin.exists()) await fin.delete();
      await part.rename(fin.path);
      t.path = fin.path;
      t.total = t.received;
      t.speed = 0;
      t.status = DlStatus.completed;
      try {
        await _ch.invokeMethod('scanFile', {'path': fin.path});
      } catch (_) {}
    } catch (e) {
      if (t.status != DlStatus.paused) {
        t.status = DlStatus.failed;
        t.error = e.toString();
        t.speed = 0;
      }
    } finally {
      try {
        await sink?.close();
      } catch (_) {}
      _clients.remove(t.item.id)?.close();
      await _syncService();
      await _persist();
      notifyListeners();
    }
  }

  Future<void> _syncService() async {
    final n = _tasks.values.where((t) => t.status == DlStatus.downloading).length;
    try {
      if (n > 0 && !_serviceOn) {
        _serviceOn = true;
        await _ch.invokeMethod('startService', {'text': 'Downloading movie...'});
      } else if (n == 0 && _serviceOn) {
        _serviceOn = false;
        await _ch.invokeMethod('stopService');
      }
    } catch (_) {}
  }

  Future<void> _persist() async {
    final p = await SharedPreferences.getInstance();
    await p.setStringList(_prefKey, _tasks.values.map((t) => jsonEncode(t.toJson())).toList());
  }
}
