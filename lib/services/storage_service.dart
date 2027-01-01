import 'dart:convert';
import 'dart:io';
import 'package:path_provider/path_provider.dart';
import '../models/models.dart';

class StorageService {
  static const String nuvioCatalogUrl = 'https://catalog.nuvio.tv/manifest.json';
  static const String cinemetaFallbackUrl =
      'https://v3-cinemeta.strem.io/manifest.json';
  static const String hdhubStreamUrl =
      'https://hdhub.thevolecitor.qzz.io/eyJ0b3Jib3giOiJ1bnNldCIsInF1YWxpdGllcyI6IjIxNjBwLDEwODBwLDcyMHAiLCJzb3J0IjoiZGVzYyJ9/manifest.json';
  static const String pipeStreamUrl =
      'https://pipe.boringways.workers.dev/manifest.json';
  static const String communityProvidersUrl =
      'https://raw.githubusercontent.com/TheARCreactorGUY/Plugins/main/manifest.json';

  Directory? _storeDir;

  Future<Directory> _dir() async {
    if (_storeDir != null) return _storeDir!;
    final supportDir = await getApplicationSupportDirectory();
    final dir = Directory('${supportDir.path}/cinestream_store');
    if (!await dir.exists()) {
      await dir.create(recursive: true);
    }
    _storeDir = dir;
    return dir;
  }

  static List<CatalogAddonConfig> defaultCatalogAddons() => const [
        CatalogAddonConfig(
          id: 'nuvio_catalog_default',
          name: 'Nuvio Catalog Addon',
          manifestUrl: nuvioCatalogUrl,
          enabled: true,
          isDefault: true,
          isOfficial: true,
        ),
      ];

  static List<StreamAddonConfig> defaultStreamAddons() => const [
        StreamAddonConfig(
          id: 'hdhub_default',
          name: 'HdHub',
          manifestUrl: hdhubStreamUrl,
          enabled: true,
          isDefault: true,
        ),
        StreamAddonConfig(
          id: 'pipe_default',
          name: 'Pipe',
          manifestUrl: pipeStreamUrl,
          enabled: true,
          isDefault: true,
        ),
      ];

  static List<ProviderManifestConfig> defaultProviderManifests() => const [
        ProviderManifestConfig(
          id: 'community_providers_default',
          name: 'Community-Providers',
          manifestUrl: communityProvidersUrl,
          enabled: true,
          isDefault: true,
        ),
      ];

  Future<T> _read<T>(
    String filename,
    T Function(dynamic json) parser,
    T Function() fallback,
  ) async {
    try {
      final dir = await _dir();
      final file = File('${dir.path}/$filename');
      if (!await file.exists()) return fallback();
      final raw = await file.readAsString();
      if (raw.trim().isEmpty) return fallback();
      return parser(jsonDecode(raw));
    } catch (_) {
      return fallback();
    }
  }

  Future<void> _write(String filename, dynamic data) async {
    try {
      final dir = await _dir();
      final file = File('${dir.path}/$filename');
      final tmp = File('${dir.path}/$filename.tmp');
      await tmp.writeAsString(jsonEncode(data), flush: true);
      await tmp.rename(file.path);
    } catch (_) {}
  }

  Future<AppSettings> loadSettings() => _read(
        'settings.json',
        (j) => AppSettings.fromJson(j as Map<String, dynamic>),
        () => const AppSettings(),
      );

  Future<void> saveSettings(AppSettings settings) =>
      _write('settings.json', settings.toJson());

  Future<List<CatalogAddonConfig>> loadCatalogAddons() async {
    final loaded = await _read<List<CatalogAddonConfig>>(
      'catalog_addons.json',
      (j) => (j as List)
          .whereType<Map<String, dynamic>>()
          .map(CatalogAddonConfig.fromJson)
          .toList(),
      defaultCatalogAddons,
    );
    return loaded.isEmpty ? defaultCatalogAddons() : loaded;
  }

  Future<void> saveCatalogAddons(List<CatalogAddonConfig> addons) =>
      _write('catalog_addons.json', addons.map((e) => e.toJson()).toList());

  Future<List<StreamAddonConfig>> loadStreamAddons() async {
    final loaded = await _read<List<StreamAddonConfig>>(
      'stream_addons.json',
      (j) => (j as List)
          .whereType<Map<String, dynamic>>()
          .map(StreamAddonConfig.fromJson)
          .toList(),
      defaultStreamAddons,
    );
    return loaded.isEmpty ? defaultStreamAddons() : loaded;
  }

  Future<void> saveStreamAddons(List<StreamAddonConfig> addons) =>
      _write('stream_addons.json', addons.map((e) => e.toJson()).toList());

  Future<List<ProviderManifestConfig>> loadProviderManifests() async {
    final loaded = await _read<List<ProviderManifestConfig>>(
      'provider_manifests.json',
      (j) => (j as List)
          .whereType<Map<String, dynamic>>()
          .map(ProviderManifestConfig.fromJson)
          .toList(),
      defaultProviderManifests,
    );
    return loaded.isEmpty ? defaultProviderManifests() : loaded;
  }

  Future<void> saveProviderManifests(List<ProviderManifestConfig> manifests) =>
      _write(
          'provider_manifests.json', manifests.map((e) => e.toJson()).toList());

  Future<List<WatchlistItem>> loadWatchlist() => _read<List<WatchlistItem>>(
        'watchlist.json',
        (j) => (j as List)
            .whereType<Map<String, dynamic>>()
            .map(WatchlistItem.fromJson)
            .toList(),
        () => <WatchlistItem>[],
      );

  Future<void> saveWatchlist(List<WatchlistItem> items) =>
      _write('watchlist.json', items.map((e) => e.toJson()).toList());

  Future<List<WatchHistoryItem>> loadWatchHistory() =>
      _read<List<WatchHistoryItem>>(
        'watch_history.json',
        (j) => (j as List)
            .whereType<Map<String, dynamic>>()
            .map(WatchHistoryItem.fromJson)
            .toList(),
        () => <WatchHistoryItem>[],
      );

  Future<void> saveWatchHistory(List<WatchHistoryItem> items) =>
      _write('watch_history.json', items.map((e) => e.toJson()).toList());

  Future<List<String>> loadRecentSearches() => _read<List<String>>(
        'recent_searches.json',
        (j) => (j as List).map((e) => e.toString()).toList(),
        () => <String>[],
      );

  Future<void> saveRecentSearches(List<String> queries) =>
      _write('recent_searches.json', queries.take(12).toList());

  Future<List<DownloadRecord>> loadDownloads() => _read<List<DownloadRecord>>(
        'downloads.json',
        (j) => (j as List)
            .whereType<Map<String, dynamic>>()
            .map(DownloadRecord.fromJson)
            .toList(),
        () => <DownloadRecord>[],
      );

  Future<void> saveDownloads(List<DownloadRecord> records) =>
      _write('downloads.json', records.map((e) => e.toJson()).toList());
}
