import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/models.dart';
import 'storage_service.dart';

class GenreAliases {
  GenreAliases._();

  static const Map<String, List<String>> _aliasMap = {
    'action': ['action', 'action & adventure'],
    'sci-fi': ['sci-fi', 'science fiction', 'sci-fi & fantasy', 'scifi'],
    'thriller': ['thriller', 'mystery', 'suspense'],
    'comedy': ['comedy'],
    'drama': ['drama'],
    'horror': ['horror'],
    'animation': ['animation', 'anime'],
    'romance': ['romance'],
    'crime': ['crime'],
    'documentary': ['documentary'],
  };

  static String? resolveMatchingGenre(
    String requestedGenre,
    List<String> availableGenres,
  ) {
    if (availableGenres.isEmpty) return requestedGenre;
    final reqLower = requestedGenre.toLowerCase();
    for (final g in availableGenres) {
      if (g.toLowerCase() == reqLower) return g;
    }
    final candidates = _aliasMap[reqLower] ?? [reqLower];
    for (final candidate in candidates) {
      for (final g in availableGenres) {
        if (g.toLowerCase() == candidate) return g;
      }
    }
    for (final g in availableGenres) {
      final gl = g.toLowerCase();
      if (candidates.any((c) => gl.contains(c))) return g;
    }
    return null;
  }
}

class StremioClient {
  StremioClient._();

  static final http.Client _client = http.Client();

  static const String chromeUserAgent =
      'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36';

  static const List<String> defaultTrackers = [
    'udp://tracker.opentrackr.org:1337/announce',
    'udp://open.stealth.si:80/announce',
    'udp://tracker.torrent.eu.org:451/announce',
    'udp://tracker.bittor.pw:1337/announce',
    'udp://public.popcorn-tracker.org:6969/announce',
    'udp://exodus.desync.com:6969/announce',
  ];

  static String normalizeManifestUrl(String rawUrl) {
    final trimmed = rawUrl.trim();
    String httpUrl;
    if (trimmed.toLowerCase().startsWith('stremio://')) {
      httpUrl = 'https://${trimmed.substring('stremio://'.length)}';
    } else if (!trimmed.toLowerCase().startsWith('http://') &&
        !trimmed.toLowerCase().startsWith('https://')) {
      httpUrl = 'https://$trimmed';
    } else {
      httpUrl = trimmed;
    }
    if (httpUrl.toLowerCase().endsWith('/manifest.json')) {
      return httpUrl;
    }
    return '${httpUrl.replaceAll(RegExp(r'/+$'), '')}/manifest.json';
  }

  static String baseUrl(String manifestUrl) {
    final normalized = normalizeManifestUrl(manifestUrl);
    if (normalized.toLowerCase().endsWith('/manifest.json')) {
      return normalized
          .substring(0, normalized.length - '/manifest.json'.length)
          .replaceAll(RegExp(r'/+$'), '');
    }
    return normalized.replaceAll(RegExp(r'/+$'), '');
  }

  static Future<String?> fetchText(
    String url, {
    Map<String, String> headers = const {},
    Duration timeout = const Duration(seconds: 15),
  }) async {
    try {
      final mergedHeaders = <String, String>{
        'User-Agent': chromeUserAgent,
        'Accept': 'application/json, text/plain, */*',
        ...headers,
      };
      final resp =
          await _client.get(Uri.parse(url), headers: mergedHeaders).timeout(timeout);
      if (resp.statusCode >= 200 && resp.statusCode < 300) {
        return resp.body;
      }
    } catch (_) {}
    return null;
  }

  static Future<StremioManifest?> fetchManifest(String rawManifestUrl) async {
    final normalized = normalizeManifestUrl(rawManifestUrl);
    final body = await fetchText(normalized);
    if (body == null) return null;
    try {
      final decoded = jsonDecode(body);
      if (decoded is Map<String, dynamic>) {
        return StremioManifest.fromJson(decoded);
      }
    } catch (_) {}
    return null;
  }

  static Future<List<CatalogItem>> fetchCatalog({
    required String manifestUrl,
    required String type,
    required String catalogId,
    String? genre,
    String? search,
    int skip = 0,
  }) async {
    final base = baseUrl(manifestUrl);
    final extras = <String>[];
    if (genre != null &&
        genre.trim().isNotEmpty &&
        genre.trim().toLowerCase() != 'all') {
      extras.add('genre=${Uri.encodeComponent(genre.trim())}');
    }
    if (search != null && search.trim().isNotEmpty) {
      extras.add('search=${Uri.encodeComponent(search.trim())}');
    }
    if (skip > 0) {
      extras.add('skip=$skip');
    }

    final typeSeg = Uri.encodeComponent(type);
    final catSeg = Uri.encodeComponent(catalogId);
    final path = extras.isEmpty
        ? '$base/catalog/$typeSeg/$catSeg.json'
        : '$base/catalog/$typeSeg/$catSeg/${extras.join('&')}.json';

    final body = await fetchText(path);
    if (body == null) return const [];
    try {
      final decoded = jsonDecode(body);
      if (decoded is Map<String, dynamic>) {
        final metas = decoded['metas'] as List? ?? const [];
        return metas
            .whereType<Map<String, dynamic>>()
            .map(CatalogItem.fromJson)
            .where((item) => item.id.isNotEmpty && item.name.isNotEmpty)
            .toList();
      }
    } catch (_) {}
    return const [];
  }

  static Future<MetaDetail?> fetchMeta(
    List<CatalogAddonConfig> addons,
    String type,
    String id,
  ) async {
    final encodedType = Uri.encodeComponent(type);
    final encodedId = Uri.encodeComponent(id);

    final candidateBases = <String>[];
    for (final addon in addons.where((a) => a.enabled)) {
      if (addon.manifest == null || addon.manifest!.supportsResource('meta')) {
        final b = baseUrl(addon.manifestUrl);
        if (!candidateBases.contains(b)) candidateBases.add(b);
      }
    }
    final fallbackBase = baseUrl(StorageService.cinemetaFallbackUrl);
    if (!candidateBases.contains(fallbackBase)) {
      candidateBases.add(fallbackBase);
    }

    for (final base in candidateBases) {
      final url = '$base/meta/$encodedType/$encodedId.json';
      final body = await fetchText(url);
      if (body == null) continue;
      try {
        final decoded = jsonDecode(body);
        if (decoded is Map<String, dynamic> &&
            decoded['meta'] is Map<String, dynamic>) {
          final meta = MetaDetail.fromJson(
              decoded['meta'] as Map<String, dynamic>);
          if (meta.name.trim().isNotEmpty) {
            return meta;
          }
        }
      } catch (_) {}
    }
    return null;
  }

  static Future<String?> resolveTmdbId(
    String metaId,
    String type,
    MetaDetail? meta,
  ) async {
    if (meta?.moviedbId != null && meta!.moviedbId! > 0) {
      return meta.moviedbId.toString();
    }
    if (metaId.toLowerCase().startsWith('tmdb:')) {
      return metaId.substring(5).split(':').first;
    }
    final imdbId = metaId.split(':').first;
    if (imdbId.toLowerCase().startsWith('tt')) {
      final dbType = type.toLowerCase() == 'series' ? 'tv' : 'movie';
      final lookupBody = await fetchText('https://db.wecollege.net/find/$imdbId');
      if (lookupBody != null) {
        try {
          final root = jsonDecode(lookupBody) as Map<String, dynamic>;
          final key = dbType == 'tv' ? 'tv_results' : 'movie_results';
          final arr = root[key] as List?;
          if (arr != null && arr.isNotEmpty) {
            final first = arr.first as Map<String, dynamic>?;
            final idVal = first?['id'];
            if (idVal != null) return idVal.toString();
          }
        } catch (_) {}
      }

      final cinemetaUrl =
          '${baseUrl(StorageService.cinemetaFallbackUrl)}/meta/$type/$imdbId.json';
      final body = await fetchText(cinemetaUrl);
      if (body != null) {
        try {
          final root = jsonDecode(body) as Map<String, dynamic>;
          final metaObj = root['meta'] as Map<String, dynamic>?;
          final tmdb = metaObj?['moviedb_id'] ?? metaObj?['moviedbId'];
          if (tmdb != null && int.tryParse(tmdb.toString()) != null) {
            final parsed = int.parse(tmdb.toString());
            if (parsed > 0) return parsed.toString();
          }
        } catch (_) {}
      }
    }
    return null;
  }

  static Future<List<ResolvedStream>> fetchStreams(
    StreamAddonConfig addon,
    String type,
    String streamId,
  ) async {
    final base = baseUrl(addon.manifestUrl);
    final url =
        '$base/stream/${Uri.encodeComponent(type)}/${Uri.encodeComponent(streamId)}.json';
    final body = await fetchText(url);
    if (body == null) return const [];
    try {
      final decoded = jsonDecode(body);
      if (decoded is Map<String, dynamic>) {
        final streamsRaw = decoded['streams'] as List? ?? const [];
        final out = <ResolvedStream>[];
        for (final raw in streamsRaw.whereType<Map<String, dynamic>>()) {
          final parsed = parseRawStremioStream(addon.name, raw);
          if (parsed != null) out.add(parsed);
        }
        return out;
      }
    } catch (_) {}
    return const [];
  }

  static ResolvedStream? parseRawStremioStream(
    String addonName,
    Map<String, dynamic> raw,
  ) {
    final directUrl = raw['url']?.toString().trim();
    final hasDirectUrl = directUrl != null && directUrl.isNotEmpty;
    final rawInfoHash = raw['infoHash']?.toString().trim().toLowerCase();
    final infoHash =
        rawInfoHash != null && rawInfoHash.length >= 32 ? rawInfoHash : null;

    if (!hasDirectUrl && infoHash == null) return null;
    if (hasDirectUrl && isHtmlOrWrapperLink(directUrl)) return null;

    final hints = raw['behaviorHints'] as Map<String, dynamic>?;
    final combinedForDonateCheck = [
      raw['name']?.toString(),
      raw['title']?.toString(),
      raw['description']?.toString(),
      hints?['filename']?.toString(),
    ].whereType<String>().join(' ');
    if (combinedForDonateCheck.toLowerCase().contains('donate') &&
        !hasDirectUrl) {
      return null;
    }

    final isTorrent = infoHash != null && !hasDirectUrl;
    final rawSources = (raw['sources'] as List? ?? const [])
        .map((e) => e.toString())
        .where((s) => s.toLowerCase().startsWith('tracker:'))
        .map((s) => s.substring('tracker:'.length).trim())
        .where((s) => s.isNotEmpty)
        .toList();
    final trackers = rawSources.isEmpty ? defaultTrackers : rawSources;

    final rawName = raw['name']?.toString().replaceAll('\n', ' ').trim();
    final titleLine =
        (rawName != null && rawName.isNotEmpty) ? rawName : addonName;

    final rawDescSource = raw['description']?.toString() ??
        raw['title']?.toString() ??
        hints?['filename']?.toString() ??
        '';
    final descLine = rawDescSource
        .replaceAll('\r', '')
        .split('\n')
        .map((s) => s.trim())
        .where((s) => s.isNotEmpty)
        .join(' • ');

    final quality = detectQuality('$titleLine $descLine ${directUrl ?? ''}');
    final format = detectFormat(directUrl, '$titleLine $descLine', isTorrent);

    int? sizeBytes;
    if (hints?['videoSize'] is num) {
      sizeBytes = (hints!['videoSize'] as num).toInt();
    } else {
      sizeBytes = parseSizeBytes(descLine);
    }
    final sizeLabel = sizeBytes != null ? formatBytes(sizeBytes) : null;
    final langTag = detectLanguageTag('$titleLine $descLine');

    final proxyHeaders = hints?['proxyHeaders'] as Map<String, dynamic>?;
    final reqHeadersRaw = proxyHeaders?['request'] as Map<String, dynamic>?;
    final headers = <String, String>{};
    reqHeadersRaw?.forEach((k, v) {
      if (v != null && v.toString().isNotEmpty) {
        headers[k] = v.toString();
      }
    });

    final fileIdx = (raw['fileIdx'] is num) ? (raw['fileIdx'] as num).toInt() : null;
    final magnet = isTorrent
        ? buildMagnetUri(infoHash, titleLine, trackers)
        : null;

    final subsRaw = raw['subtitles'] as List? ?? const [];
    final subtitles = subsRaw
        .whereType<Map<String, dynamic>>()
        .map(SubtitleTrack.fromJson)
        .where((s) => s.url.trim().isNotEmpty)
        .toList();

    final uniqueKey =
        hasDirectUrl ? directUrl : 'magnet:$infoHash:${fileIdx ?? 0}';
    final id = '${addonName}_${uniqueKey.hashCode.abs()}';

    return ResolvedStream(
      id: id,
      providerName: addonName,
      title: titleLine,
      description: descLine,
      url: hasDirectUrl ? directUrl : null,
      infoHash: infoHash,
      fileIdx: fileIdx,
      trackers: trackers,
      magnetUri: magnet,
      headers: headers,
      quality: quality,
      format: format,
      sizeBytes: sizeBytes,
      sizeLabel: sizeLabel,
      languageTag: langTag,
      subtitles: subtitles,
    );
  }

  static List<ResolvedStream> parseJsStreamArray(
    String providerName,
    String rawJson,
  ) {
    try {
      final decoded = jsonDecode(rawJson);
      if (decoded is! List) return const [];
      final out = <ResolvedStream>[];
      for (final elem in decoded.whereType<Map<String, dynamic>>()) {
        final rawUrl = (elem['url'] ?? elem['streamUrl'])?.toString().trim();
        if (rawUrl == null || rawUrl.isEmpty || isHtmlOrWrapperLink(rawUrl)) {
          continue;
        }
        final title = (elem['name'] ?? elem['title'])?.toString().trim();
        final safeTitle =
            (title != null && title.isNotEmpty) ? title : providerName;
        final desc = (elem['description'] ?? elem['quality'])?.toString().trim() ?? '';
        final qualityText = [
          elem['quality']?.toString(),
          safeTitle,
          desc,
          rawUrl,
        ].whereType<String>().join(' ');

        final headers = <String, String>{};
        if (elem['headers'] is Map) {
          (elem['headers'] as Map).forEach((k, v) {
            if (v != null && v.toString().isNotEmpty) {
              headers[k.toString()] = v.toString();
            }
          });
        }

        final subsRaw = elem['subtitles'] as List? ?? const [];
        final subtitles = subsRaw
            .whereType<Map<String, dynamic>>()
            .map(SubtitleTrack.fromJson)
            .where((s) => s.url.trim().isNotEmpty)
            .toList();

        final sizeSource = elem['size']?.toString() ?? desc;
        final sizeBytes = parseSizeBytes(sizeSource);

        out.add(
          ResolvedStream(
            id: '${providerName}_${rawUrl.hashCode.abs()}',
            providerName: providerName,
            title: safeTitle,
            description: desc,
            url: rawUrl,
            headers: headers,
            quality: detectQuality(qualityText),
            format: detectFormat(rawUrl, qualityText, false),
            sizeBytes: sizeBytes,
            sizeLabel: sizeBytes != null ? formatBytes(sizeBytes) : null,
            languageTag: detectLanguageTag('$safeTitle $desc'),
            subtitles: subtitles,
          ),
        );
      }
      return out;
    } catch (_) {
      return const [];
    }
  }

  static Future<ProviderManifestConfig?> fetchProviderManifest(
    String manifestUrl, {
    ProviderManifestConfig? existing,
  }) async {
    final trimmed = manifestUrl.trim();
    if (trimmed.toLowerCase().endsWith('.js')) {
      final rawName = trimmed.split('/').last;
      final scriptName = rawName.toLowerCase().endsWith('.js')
          ? rawName.substring(0, rawName.length - 3)
          : 'Custom Script';
      final entry = ProviderEntry(
        id: 'script_${trimmed.hashCode.abs()}',
        name: scriptName.isEmpty ? 'Custom Script' : scriptName,
        filename: rawName,
        scriptUrl: trimmed,
        enabled: true,
        supportedTypes: const ['movie', 'tv'],
        formats: const ['HLS', 'MP4'],
      );
      return ProviderManifestConfig(
        id: existing?.id ?? 'pack_${trimmed.hashCode.abs()}',
        name: existing?.name ?? entry.name,
        manifestUrl: trimmed,
        enabled: existing?.enabled ?? true,
        isDefault: existing?.isDefault ?? false,
        isSingleScript: true,
        providers: [entry],
      );
    }

    final body = await fetchText(trimmed);
    if (body == null) return null;
    final slashIdx = trimmed.lastIndexOf('/');
    final baseDir = slashIdx > 0 ? trimmed.substring(0, slashIdx) : trimmed;
    final existingById = {
      for (final p in existing?.providers ?? const <ProviderEntry>[]) p.id: p,
    };

    try {
      final root = jsonDecode(body);
      String packName = existing?.name ?? 'Community-Providers';
      List<dynamic> arr = const [];
      if (root is List) {
        packName = existing?.name ?? 'JS Provider Pack';
        arr = root;
      } else if (root is Map<String, dynamic>) {
        packName = root['name']?.toString().trim().isNotEmpty == true
            ? root['name'].toString().trim()
            : packName;
        arr = (root['scrapers'] ?? root['providers'] ?? root['plugins'])
                as List? ??
            const [];
      } else {
        return null;
      }

      final entries = <ProviderEntry>[];
      for (final elem in arr.whereType<Map<String, dynamic>>()) {
        final id = elem['id']?.toString() ?? elem['name']?.toString();
        if (id == null || id.isEmpty) continue;
        final name = elem['name']?.toString() ?? id;
        final filename =
            (elem['filename'] ?? elem['file'])?.toString() ?? '';
        final rawUrl = (elem['url'] ?? elem['scriptUrl'])?.toString() ??
            (filename.isNotEmpty ? '$baseDir/$filename' : '');
        if (rawUrl.isEmpty) continue;
        final resolvedUrl = rawUrl.startsWith('http')
            ? rawUrl
            : '$baseDir/${rawUrl.replaceAll(RegExp(r'^/+'), '')}';
        final rawTypes = (elem['supportedTypes'] as List? ?? const [])
            .map((e) => e.toString())
            .where((e) => e.isNotEmpty)
            .toList();
        final types = rawTypes.isNotEmpty ? rawTypes : const ['movie', 'tv'];
        final formats = (elem['formats'] as List? ?? const [])
            .map((e) => e.toString())
            .where((e) => e.isNotEmpty)
            .toList();
        final defaultEnabled = elem['enabled'] != false;
        final version = elem['version']?.toString() ?? '1.0.0';

        entries.add(
          ProviderEntry(
            id: id,
            name: name,
            filename: filename,
            scriptUrl: resolvedUrl,
            enabled: existingById[id]?.enabled ?? defaultEnabled,
            supportedTypes: types,
            formats: formats,
            version: version,
          ),
        );
      }

      return ProviderManifestConfig(
        id: existing?.id ?? 'pack_${trimmed.hashCode.abs()}',
        name: packName,
        manifestUrl: trimmed,
        enabled: existing?.enabled ?? true,
        isDefault: existing?.isDefault ?? false,
        isSingleScript: false,
        providers: entries,
      );
    } catch (_) {
      return null;
    }
  }

  static bool isHtmlOrWrapperLink(String url) {
    final lower = url.toLowerCase().split('?').first;
    return lower.endsWith('.html') ||
        lower.endsWith('.htm') ||
        lower.endsWith('.php');
  }

  static StreamQuality detectQuality(String text) {
    final upper = text.toUpperCase();
    if (upper.contains('2160') || upper.contains('4K') || upper.contains('UHD')) {
      return StreamQuality.uhd4k;
    }
    if (upper.contains('1080') || upper.contains('FHD')) {
      return StreamQuality.fhd1080p;
    }
    if (upper.contains('720')) return StreamQuality.hd720p;
    if (upper.contains('480') || upper.contains('360')) {
      return StreamQuality.sd480p;
    }
    return StreamQuality.unknown;
  }

  static StreamFormat detectFormat(
      String? url, String text, bool isTorrent) {
    if (isTorrent) return StreamFormat.torrent;
    final combined = '${url ?? ''} $text'.toLowerCase();
    if (combined.contains('.m3u8') || combined.contains('hls')) {
      return StreamFormat.hls;
    }
    if (combined.contains('.mpd') || combined.contains('dash')) {
      return StreamFormat.dash;
    }
    if (combined.contains('.mkv') || combined.contains('matroska')) {
      return StreamFormat.mkv;
    }
    if (combined.contains('.mp4')) return StreamFormat.mp4;
    return StreamFormat.direct;
  }

  static String? detectLanguageTag(String text) {
    final lower = text.toLowerCase();
    if (lower.contains('multi') ||
        lower.contains('dual audio') ||
        lower.contains('dual')) {
      return 'MULTI';
    }
    if (lower.contains('hindi') || RegExp(r'\bhin\b').hasMatch(lower)) {
      return 'HIN';
    }
    if (lower.contains('english') || RegExp(r'\beng\b').hasMatch(lower)) {
      return 'ENG';
    }
    if (lower.contains('japanese') || RegExp(r'\bjpn\b').hasMatch(lower)) {
      return 'JPN';
    }
    if (lower.contains('spanish') ||
        lower.contains('latino') ||
        RegExp(r'\bspa\b').hasMatch(lower)) {
      return 'SPA';
    }
    return null;
  }

  static int? parseSizeBytes(String text) {
    final match =
        RegExp(r'(\d+(?:\.\d+)?)\s*(GB|MB|GiB|MiB)', caseSensitive: false)
            .firstMatch(text);
    if (match == null) return null;
    final value = double.tryParse(match.group(1) ?? '');
    if (value == null) return null;
    final unit = (match.group(2) ?? '').toUpperCase();
    if (unit.startsWith('G')) {
      return (value * 1024 * 1024 * 1024).round();
    }
    if (unit.startsWith('M')) {
      return (value * 1024 * 1024).round();
    }
    return null;
  }

  static String formatBytes(int bytes) {
    if (bytes <= 0) return '0 MB';
    final gb = bytes / (1024 * 1024 * 1024);
    if (gb >= 1.0) return '${gb.toStringAsFixed(2)} GB';
    final mb = bytes / (1024 * 1024);
    if (mb >= 1.0) return '${mb.toStringAsFixed(0)} MB';
    final kb = bytes / 1024;
    return '${kb.toStringAsFixed(0)} KB';
  }

  static String buildMagnetUri(
    String infoHash,
    String displayName,
    List<String> trackers,
  ) {
    final dn = Uri.encodeComponent(displayName);
    final uniqueTrackers = trackers.toSet();
    final trParams =
        uniqueTrackers.map((t) => '&tr=${Uri.encodeComponent(t)}').join();
    return 'magnet:?xt=urn:btih:$infoHash&dn=$dn$trParams';
  }
}
