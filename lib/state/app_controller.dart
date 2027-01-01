import 'dart:async';
import 'package:flutter/foundation.dart';
import 'package:flutter/painting.dart';
import '../models/models.dart';
import '../services/native_bridge.dart';
import '../services/storage_service.dart';
import '../services/stream_manager.dart';
import '../services/stremio_client.dart';

class AppController extends ChangeNotifier {
  final StorageService storage;

  AppController({StorageService? storageService})
      : storage = storageService ?? StorageService();

  AppSettings _settings = const AppSettings();
  List<CatalogAddonConfig> _catalogAddons = const [];
  List<StreamAddonConfig> _streamAddons = const [];
  List<ProviderManifestConfig> _providerManifests = const [];
  List<WatchlistItem> _watchlist = const [];
  List<WatchHistoryItem> _watchHistory = const [];
  List<String> _recentSearches = const [];
  List<DownloadRecord> _downloads = const [];
  List<CatalogRowData> _homeRows = const [];
  bool _isLoadingHome = false;
  bool _initialized = false;
  int _vaultSizeBytes = 0;
  int _scriptCacheSizeBytes = 0;
  StreamSubscription<Map<dynamic, dynamic>>? _downloadSub;

  AppSettings get settings => _settings;
  List<CatalogAddonConfig> get catalogAddons => _catalogAddons;
  List<StreamAddonConfig> get streamAddons => _streamAddons;
  List<ProviderManifestConfig> get providerManifests => _providerManifests;
  List<WatchlistItem> get watchlist => _watchlist;
  List<WatchHistoryItem> get watchHistory => _watchHistory;
  List<String> get recentSearches => _recentSearches;
  List<DownloadRecord> get downloads => _downloads;
  List<CatalogRowData> get homeRows => _homeRows;
  bool get isLoadingHome => _isLoadingHome;
  bool get initialized => _initialized;
  int get vaultSizeBytes => _vaultSizeBytes;
  int get scriptCacheSizeBytes => _scriptCacheSizeBytes;

  int get activeDownloadCount => _downloads
      .where((d) =>
          d.status == DownloadStatus.downloading ||
          d.status == DownloadStatus.queued)
      .length;

  Set<String> get completedDownloadMetaIds => _downloads
      .where((d) => d.status == DownloadStatus.completed)
      .map((d) => d.metaId)
      .toSet();

  Set<String> get watchlistIds => _watchlist.map((w) => w.id).toSet();

  Future<void> init() async {
    if (_initialized) return;
    _settings = await storage.loadSettings();
    _catalogAddons = await storage.loadCatalogAddons();
    _streamAddons = await storage.loadStreamAddons();
    _providerManifests = await storage.loadProviderManifests();
    _watchlist = await storage.loadWatchlist();
    _watchHistory = await storage.loadWatchHistory();
    _recentSearches = await storage.loadRecentSearches();
    _downloads = await storage.loadDownloads();
    _initialized = true;
    notifyListeners();

    _downloadSub = NativeDownloadBridge.events.listen(_handleDownloadEvent);
    await _syncNativeDownloads();
    await refreshCacheSizes();
    await _bootstrapAddonsAndProviders();
    await refreshHomeCatalogs();
  }

  Future<void> _syncNativeDownloads() async {
    final snapshots = await NativeDownloadBridge.syncAll();
    if (snapshots.isEmpty) return;
    for (final ev in snapshots) {
      _applyDownloadMap(ev, save: false);
    }
    await storage.saveDownloads(_downloads);
    notifyListeners();
  }

  void _handleDownloadEvent(Map<dynamic, dynamic> ev) {
    _applyDownloadMap(ev, save: true);
    notifyListeners();
  }

  void _applyDownloadMap(Map<dynamic, dynamic> ev, {required bool save}) {
    final eventType = ev['event']?.toString() ?? 'changed';
    final id = ev['downloadId']?.toString() ?? '';
    if (id.isEmpty) return;

    if (eventType == 'removed') {
      _downloads = _downloads.where((d) => d.downloadId != id).toList();
      if (save) {
        storage.saveDownloads(_downloads);
        refreshCacheSizes();
      }
      return;
    }

    if (eventType == 'subtitles') {
      final rawSubs = ev['localSubtitles'] as List? ?? const [];
      final subs = rawSubs
          .whereType<Map>()
          .map((e) => LocalSubtitleFile(
                label: e['label']?.toString() ?? 'Subtitle',
                lang: e['lang']?.toString() ?? 'English',
                filePath: e['filePath']?.toString() ?? '',
              ))
          .toList();
      _downloads = _downloads
          .map((d) => d.downloadId == id ? d.copyWith(localSubtitles: subs) : d)
          .toList();
      if (save) storage.saveDownloads(_downloads);
      return;
    }

    final idx = _downloads.indexWhere((d) => d.downloadId == id);
    if (idx < 0) return;

    final current = _downloads[idx];
    final status =
        DownloadStatus.fromString(ev['status']?.toString() ?? 'QUEUED');
    final downloadedBytes =
        (ev['downloadedBytes'] as num?)?.toInt() ?? current.downloadedBytes;
    final nativeTotal = (ev['totalBytes'] as num?)?.toInt() ?? 0;
    final totalBytes = nativeTotal > 0 ? nativeTotal : current.totalBytes;
    var pct = (ev['percent'] as num?)?.toDouble() ?? current.percent;
    if (pct <= 0 && totalBytes > 0) {
      pct = (downloadedBytes / totalBytes) * 100.0;
    }
    final speed =
        (ev['speedBytesPerSec'] as num?)?.toInt() ?? current.speedBytesPerSec;
    final error = ev['error']?.toString();

    List<LocalSubtitleFile>? updatedSubs;
    if (ev['localSubtitles'] is List) {
      updatedSubs = (ev['localSubtitles'] as List)
          .whereType<Map>()
          .map((e) => LocalSubtitleFile(
                label: e['label']?.toString() ?? 'Subtitle',
                lang: e['lang']?.toString() ?? 'English',
                filePath: e['filePath']?.toString() ?? '',
              ))
          .toList();
    }

    final updated = current.copyWith(
      status: status,
      downloadedBytes: downloadedBytes,
      totalBytes: totalBytes,
      percent: pct.clamp(0.0, 100.0),
      speedBytesPerSec: speed,
      error: error,
      localSubtitles: updatedSubs,
    );

    final copy = List<DownloadRecord>.from(_downloads);
    copy[idx] = updated;
    _downloads = copy;
    if (save) {
      storage.saveDownloads(_downloads);
      if (status == DownloadStatus.completed) {
        refreshCacheSizes();
      }
    }
  }

  Future<void> _bootstrapAddonsAndProviders() async {
    final updatedCats = await Future.wait(
      _catalogAddons.map((addon) async {
        if (addon.manifest != null) return addon;
        final m = await StremioClient.fetchManifest(addon.manifestUrl);
        if (m == null) return addon;
        return addon.copyWith(
          name: m.name.trim().isNotEmpty ? m.name : addon.name,
          manifest: m,
        );
      }),
    );

    final updatedStreams = await Future.wait(
      _streamAddons.map((addon) async {
        if (addon.manifest != null) return addon;
        final m = await StremioClient.fetchManifest(addon.manifestUrl);
        if (m == null) return addon;
        return addon.copyWith(
          name: m.name.trim().isNotEmpty ? m.name : addon.name,
          manifest: m,
        );
      }),
    );

    final updatedPacks = await Future.wait(
      _providerManifests.map((pack) async {
        if (pack.providers.isNotEmpty) return pack;
        return await StremioClient.fetchProviderManifest(
              pack.manifestUrl,
              existing: pack,
            ) ??
            pack;
      }),
    );

    _catalogAddons = updatedCats;
    _streamAddons = updatedStreams;
    _providerManifests = updatedPacks;
    await storage.saveCatalogAddons(_catalogAddons);
    await storage.saveStreamAddons(_streamAddons);
    await storage.saveProviderManifests(_providerManifests);
    notifyListeners();
  }

  Future<void> refreshHomeCatalogs() async {
    _isLoadingHome = true;
    notifyListeners();
    try {
      final refreshedAddons = await Future.wait(
        _catalogAddons.map((addon) async {
          if (!addon.enabled || addon.manifest != null) return addon;
          final m = await StremioClient.fetchManifest(addon.manifestUrl);
          if (m == null) return addon;
          return addon.copyWith(
            name: m.name.trim().isNotEmpty ? m.name : addon.name,
            manifest: m,
          );
        }),
      );
      _catalogAddons = refreshedAddons;
      await storage.saveCatalogAddons(_catalogAddons);

      final enabledAddons = _catalogAddons.where((a) => a.enabled).toList();
      final rowFutures = <Future<CatalogRowData?>>[];

      for (final addon in enabledAddons) {
        final catalogs = (addon.manifest?.catalogs ?? const <StremioCatalog>[])
            .where((c) => !c.requiresSearch())
            .take(12);
        for (final catalog in catalogs) {
          rowFutures.add(() async {
            final items = await StremioClient.fetchCatalog(
              manifestUrl: addon.manifestUrl,
              type: catalog.type,
              catalogId: catalog.id,
            );
            if (items.isEmpty) return null;
            return CatalogRowData(
              addonId: addon.id,
              addonName: addon.name,
              catalog: catalog,
              items: items,
            );
          }());
        }
      }

      final resolved = await Future.wait(rowFutures);
      _homeRows = resolved.whereType<CatalogRowData>().toList();
    } finally {
      _isLoadingHome = false;
      notifyListeners();
    }
  }

  ({CatalogAddonConfig addon, StremioCatalog catalog})? primaryCatalogAndAddon() {
    for (final addon in _catalogAddons.where((a) => a.enabled)) {
      final cats = addon.manifest?.catalogs ?? const <StremioCatalog>[];
      for (final c in cats) {
        if (c.allGenres().isNotEmpty) {
          return (addon: addon, catalog: c);
        }
      }
      if (cats.isNotEmpty) {
        return (addon: addon, catalog: cats.first);
      }
    }
    return null;
  }

  Future<List<CatalogItem>> fetchCatalogPage({
    required String addonId,
    required StremioCatalog catalog,
    String? genre,
    required int skip,
  }) async {
    final addon =
        _catalogAddons.where((a) => a.id == addonId).firstOrNull;
    if (addon == null) return const [];
    return StremioClient.fetchCatalog(
      manifestUrl: addon.manifestUrl,
      type: catalog.type,
      catalogId: catalog.id,
      genre: genre,
      skip: skip,
    );
  }

  Future<List<CatalogItem>> searchCatalogs(
    String query, {
    String? typeFilter,
  }) async {
    final clean = query.trim();
    if (clean.length < 2) return const [];

    final enabled = _catalogAddons.where((a) => a.enabled).toList();
    final futures = <Future<List<CatalogItem>>>[];
    for (final addon in enabled) {
      final cats = (addon.manifest?.catalogs ?? const <StremioCatalog>[])
          .where((c) => c.supportsSearch())
          .where((c) =>
              typeFilter == null ||
              c.type.toLowerCase() == typeFilter.toLowerCase());
      for (final cat in cats) {
        futures.add(
          StremioClient.fetchCatalog(
            manifestUrl: addon.manifestUrl,
            type: cat.type,
            catalogId: cat.id,
            search: clean,
          ),
        );
      }
    }

    final nested = await Future.wait(futures);
    final seen = <String, CatalogItem>{};
    for (final list in nested) {
      for (final item in list) {
        seen.putIfAbsent('${item.type}:${item.id}', () => item);
      }
    }
    return seen.values.toList();
  }

  Future<MetaDetail?> fetchMetaDetail(String type, String id) =>
      StremioClient.fetchMeta(_catalogAddons, type, id);

  Stream<StreamSearchState> searchStreams({
    required String metaId,
    required String type,
    int? season,
    int? episode,
    MetaDetail? meta,
  }) {
    return StreamManager.searchStreams(
      metaId: metaId,
      type: type,
      season: season,
      episode: episode,
      meta: meta,
      streamAddons: _streamAddons,
      providerManifests: _providerManifests,
      settings: _settings,
    );
  }

  // Settings
  Future<void> updateSettings(AppSettings Function(AppSettings) transform) async {
    _settings = transform(_settings);
    await storage.saveSettings(_settings);
    notifyListeners();
  }

  // Catalog Addons
  Future<bool> addCatalogAddon(String rawUrl) async {
    final normalized = StremioClient.normalizeManifestUrl(rawUrl);
    if (_catalogAddons.any((a) => a.manifestUrl == normalized)) return false;
    final manifest = await StremioClient.fetchManifest(normalized);
    if (manifest == null) return false;
    final config = CatalogAddonConfig(
      id: 'cat_${normalized.hashCode.abs()}',
      name: manifest.name.trim().isNotEmpty ? manifest.name : 'Custom Catalog',
      manifestUrl: normalized,
      enabled: true,
      isDefault: false,
      manifest: manifest,
    );
    _catalogAddons = [..._catalogAddons, config];
    await storage.saveCatalogAddons(_catalogAddons);
    notifyListeners();
    unawaited(refreshHomeCatalogs());
    return true;
  }

  Future<void> toggleCatalogAddon(String id, bool enabled) async {
    _catalogAddons = _catalogAddons
        .map((a) => a.id == id ? a.copyWith(enabled: enabled) : a)
        .toList();
    await storage.saveCatalogAddons(_catalogAddons);
    notifyListeners();
    unawaited(refreshHomeCatalogs());
  }

  Future<void> refreshCatalogAddon(String id) async {
    final updated = await Future.wait(
      _catalogAddons.map((addon) async {
        if (addon.id != id) return addon;
        final m = await StremioClient.fetchManifest(addon.manifestUrl);
        if (m == null) return addon;
        return addon.copyWith(
          name: m.name.trim().isNotEmpty ? m.name : addon.name,
          manifest: m,
        );
      }),
    );
    _catalogAddons = updated;
    await storage.saveCatalogAddons(_catalogAddons);
    notifyListeners();
    unawaited(refreshHomeCatalogs());
  }

  Future<void> removeCatalogAddon(String id) async {
    _catalogAddons =
        _catalogAddons.where((a) => a.isDefault || a.id != id).toList();
    await storage.saveCatalogAddons(_catalogAddons);
    notifyListeners();
    unawaited(refreshHomeCatalogs());
  }

  // Stream Addons
  Future<bool> addStreamAddon(String rawUrl) async {
    final normalized = StremioClient.normalizeManifestUrl(rawUrl);
    if (_streamAddons.any((a) => a.manifestUrl == normalized)) return false;
    final manifest = await StremioClient.fetchManifest(normalized);
    if (manifest == null) return false;
    final config = StreamAddonConfig(
      id: 'stream_${normalized.hashCode.abs()}',
      name: manifest.name.trim().isNotEmpty ? manifest.name : 'Stream Addon',
      manifestUrl: normalized,
      enabled: true,
      isDefault: false,
      manifest: manifest,
    );
    _streamAddons = [..._streamAddons, config];
    await storage.saveStreamAddons(_streamAddons);
    notifyListeners();
    return true;
  }

  Future<void> toggleStreamAddon(String id, bool enabled) async {
    _streamAddons = _streamAddons
        .map((a) => a.id == id ? a.copyWith(enabled: enabled) : a)
        .toList();
    await storage.saveStreamAddons(_streamAddons);
    notifyListeners();
  }

  Future<void> refreshStreamAddon(String id) async {
    final updated = await Future.wait(
      _streamAddons.map((addon) async {
        if (addon.id != id) return addon;
        final m = await StremioClient.fetchManifest(addon.manifestUrl);
        if (m == null) return addon;
        return addon.copyWith(
          name: m.name.trim().isNotEmpty ? m.name : addon.name,
          manifest: m,
        );
      }),
    );
    _streamAddons = updated;
    await storage.saveStreamAddons(_streamAddons);
    notifyListeners();
  }

  Future<void> removeStreamAddon(String id) async {
    _streamAddons =
        _streamAddons.where((a) => a.isDefault || a.id != id).toList();
    await storage.saveStreamAddons(_streamAddons);
    notifyListeners();
  }

  // JS Provider Packs
  Future<bool> addProviderPack(String rawUrl) async {
    final trimmed = rawUrl.trim();
    if (_providerManifests.any((p) => p.manifestUrl == trimmed)) return false;
    final pack = await StremioClient.fetchProviderManifest(trimmed);
    if (pack == null || pack.providers.isEmpty) return false;
    _providerManifests = [..._providerManifests, pack];
    await storage.saveProviderManifests(_providerManifests);
    notifyListeners();
    return true;
  }

  Future<void> toggleProviderPack(String packId, bool enabled) async {
    _providerManifests = _providerManifests
        .map((p) => p.id == packId ? p.copyWith(enabled: enabled) : p)
        .toList();
    await storage.saveProviderManifests(_providerManifests);
    notifyListeners();
  }

  Future<void> toggleProviderEntry(
      String packId, String providerId, bool enabled) async {
    _providerManifests = _providerManifests.map((pack) {
      if (pack.id != packId) return pack;
      final updatedEntries = pack.providers
          .map((e) => e.id == providerId ? e.copyWith(enabled: enabled) : e)
          .toList();
      return pack.copyWith(providers: updatedEntries);
    }).toList();
    await storage.saveProviderManifests(_providerManifests);
    notifyListeners();
  }

  Future<void> refreshAllProviderPacks() async {
    await NativeQuickJsBridge.clearScriptCache();
    final updated = await Future.wait(
      _providerManifests.map((pack) async {
        return await StremioClient.fetchProviderManifest(
              pack.manifestUrl,
              existing: pack,
            ) ??
            pack;
      }),
    );
    _providerManifests = updated;
    await storage.saveProviderManifests(_providerManifests);
    await refreshCacheSizes();
    notifyListeners();
  }

  Future<void> removeProviderPack(String packId) async {
    _providerManifests =
        _providerManifests.where((p) => p.isDefault || p.id != packId).toList();
    await storage.saveProviderManifests(_providerManifests);
    notifyListeners();
  }

  // Watchlist
  Future<void> toggleWatchlist(WatchlistItem item) async {
    final exists = _watchlist.any((w) => w.id == item.id);
    if (exists) {
      _watchlist = _watchlist.where((w) => w.id != item.id).toList();
    } else {
      _watchlist = [
        WatchlistItem(
          id: item.id,
          type: item.type,
          name: item.name,
          poster: item.poster,
          background: item.background,
          imdbRating: item.imdbRating,
          year: item.year,
          addedAtMs: DateTime.now().millisecondsSinceEpoch,
        ),
        ..._watchlist,
      ];
    }
    await storage.saveWatchlist(_watchlist);
    notifyListeners();
  }

  // Watch History
  static String makeContentKey(String metaId, int? season, int? episode) =>
      (season != null && episode != null)
          ? '${metaId}_s${season}e$episode'
          : metaId;

  Future<void> upsertHistory(WatchHistoryItem item) async {
    final filtered =
        _watchHistory.where((h) => h.contentKey != item.contentKey).toList();
    _watchHistory = [item, ...filtered].take(60).toList();
    await storage.saveWatchHistory(_watchHistory);
    notifyListeners();
  }

  Future<void> removeHistoryItem(String contentKey) async {
    _watchHistory =
        _watchHistory.where((h) => h.contentKey != contentKey).toList();
    await storage.saveWatchHistory(_watchHistory);
    notifyListeners();
  }

  Future<void> clearWatchHistory() async {
    _watchHistory = const [];
    await storage.saveWatchHistory(_watchHistory);
    notifyListeners();
  }

  // Recent Searches
  Future<void> addRecentSearch(String query) async {
    final clean = query.trim();
    if (clean.length < 2) return;
    final filtered = _recentSearches
        .where((q) => q.toLowerCase() != clean.toLowerCase())
        .toList();
    _recentSearches = [clean, ...filtered].take(12).toList();
    await storage.saveRecentSearches(_recentSearches);
    notifyListeners();
  }

  Future<void> clearRecentSearches() async {
    _recentSearches = const [];
    await storage.saveRecentSearches(_recentSearches);
    notifyListeners();
  }

  // Downloads
  static String makeDownloadId(String metaId, int? season, int? episode) =>
      (season != null && episode != null)
          ? '${metaId}_s${season}e$episode'
          : metaId;

  DownloadRecord? getDownloadRecord(
      String metaId, int? season, int? episode) {
    final id = makeDownloadId(metaId, season, episode);
    return _downloads.where((d) => d.downloadId == id).firstOrNull;
  }

  Future<bool> enqueueDownload({
    required String metaId,
    required String type,
    required String title,
    String? episodeTitle,
    int? season,
    int? episode,
    String? poster,
    String? thumbnail,
    required ResolvedStream stream,
  }) async {
    final url = stream.url;
    if (url == null || url.isEmpty || stream.isTorrent) return false;

    final downloadId = makeDownloadId(metaId, season, episode);
    final record = DownloadRecord(
      downloadId: downloadId,
      metaId: metaId,
      type: type,
      title: title,
      episodeTitle: episodeTitle,
      season: season,
      episode: episode,
      poster: poster,
      thumbnail: thumbnail,
      streamUrl: url,
      headers: stream.headers,
      providerName: stream.providerName,
      qualityLabel: stream.quality.shortLabel,
      formatLabel: stream.format.label,
      status: DownloadStatus.queued,
      totalBytes: stream.sizeBytes ?? 0,
    );

    _downloads = [
      record,
      ..._downloads.where((d) => d.downloadId != downloadId),
    ];
    await storage.saveDownloads(_downloads);
    notifyListeners();

    return NativeDownloadBridge.enqueueDownload(
      downloadId: downloadId,
      streamUrl: url,
      headers: stream.headers,
      subtitles: stream.subtitles,
    );
  }

  Future<void> pauseDownload(String downloadId) async {
    await NativeDownloadBridge.pause(downloadId);
    _downloads = _downloads
        .map((d) => d.downloadId == downloadId
            ? d.copyWith(status: DownloadStatus.paused, speedBytesPerSec: 0)
            : d)
        .toList();
    await storage.saveDownloads(_downloads);
    notifyListeners();
  }

  Future<void> resumeDownload(String downloadId) async {
    await NativeDownloadBridge.resume(downloadId);
    _downloads = _downloads
        .map((d) => d.downloadId == downloadId
            ? d.copyWith(status: DownloadStatus.queued)
            : d)
        .toList();
    await storage.saveDownloads(_downloads);
    notifyListeners();
  }

  Future<void> retryDownload(DownloadRecord record) async {
    await NativeDownloadBridge.retry(
        record.downloadId, record.streamUrl, record.headers);
    _downloads = _downloads
        .map((d) => d.downloadId == record.downloadId
            ? d.copyWith(status: DownloadStatus.queued, error: null)
            : d)
        .toList();
    await storage.saveDownloads(_downloads);
    notifyListeners();
  }

  Future<void> pauseAllDownloads() async {
    await NativeDownloadBridge.pauseAll();
    _downloads = _downloads
        .map((d) => (d.status == DownloadStatus.downloading ||
                d.status == DownloadStatus.queued)
            ? d.copyWith(status: DownloadStatus.paused, speedBytesPerSec: 0)
            : d)
        .toList();
    await storage.saveDownloads(_downloads);
    notifyListeners();
  }

  Future<void> resumeAllDownloads() async {
    await NativeDownloadBridge.resumeAll();
    _downloads = _downloads
        .map((d) => d.status == DownloadStatus.paused
            ? d.copyWith(status: DownloadStatus.queued)
            : d)
        .toList();
    await storage.saveDownloads(_downloads);
    notifyListeners();
  }

  Future<void> deleteDownload(String downloadId) async {
    await NativeDownloadBridge.delete(downloadId);
    _downloads = _downloads.where((d) => d.downloadId != downloadId).toList();
    await storage.saveDownloads(_downloads);
    await refreshCacheSizes();
    notifyListeners();
  }

  Future<void> deleteAllDownloads() async {
    await NativeDownloadBridge.deleteAll();
    _downloads = const [];
    await storage.saveDownloads(_downloads);
    await refreshCacheSizes();
    notifyListeners();
  }

  Future<void> refreshCacheSizes() async {
    _vaultSizeBytes = await NativeDownloadBridge.getVaultSizeBytes();
    _scriptCacheSizeBytes = await NativeQuickJsBridge.getScriptCacheSizeBytes();
    notifyListeners();
  }

  Future<void> clearScriptCache() async {
    await NativeQuickJsBridge.clearScriptCache();
    await refreshCacheSizes();
  }

  void clearImageCache() {
    PaintingBinding.instance.imageCache.clear();
    PaintingBinding.instance.imageCache.clearLiveImages();
    notifyListeners();
  }

  @override
  void dispose() {
    _downloadSub?.cancel();
    super.dispose();
  }
}
