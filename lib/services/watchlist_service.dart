import 'dart:convert';
import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';
import '../models/media_item.dart';

class WatchlistService extends ChangeNotifier {
  WatchlistService._();
  static final instance = WatchlistService._();

  static const _prefKey = 'watchlist_v1';
  final List<MediaItem> _items = [];

  List<MediaItem> get items => List.unmodifiable(_items);
  bool contains(String id) => _items.any((m) => m.id == id);

  Future<void> init() async {
    final p = await SharedPreferences.getInstance();
    final raw = p.getStringList(_prefKey) ?? [];
    _items.clear();
    for (final s in raw) {
      try {
        _items.add(MediaItem.fromJson(jsonDecode(s)));
      } catch (_) {}
    }
  }

  Future<void> toggle(MediaItem item) async {
    final idx = _items.indexWhere((m) => m.id == item.id);
    if (idx >= 0) {
      _items.removeAt(idx);
    } else {
      _items.insert(0, item);
    }
    notifyListeners();
    await _persist();
  }

  Future<void> remove(String id) async {
    _items.removeWhere((m) => m.id == id);
    notifyListeners();
    await _persist();
  }

  Future<void> _persist() async {
    final p = await SharedPreferences.getInstance();
    await p.setStringList(_prefKey, _items.map((m) => jsonEncode(m.toJson())).toList());
  }
}
