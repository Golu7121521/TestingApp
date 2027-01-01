int? _asInt(dynamic value) {
  if (value == null) return null;
  if (value is int) return value;
  if (value is num) return value.toInt();
  return int.tryParse(value.toString());
}

String? _asNonBlankString(dynamic value) {
  if (value == null) return null;
  final s = value.toString().trim();
  return s.isEmpty ? null : s;
}

List<String> _asStringList(dynamic value) {
  if (value is! List) return const [];
  return value.map((e) => e?.toString().trim() ?? '').where((e) => e.isNotEmpty).toList();
}

class StremioResource {
  final String name;
  final List<String> types;
  final List<String> idPrefixes;

  const StremioResource({
    required this.name,
    this.types = const [],
    this.idPrefixes = const [],
  });

  factory StremioResource.fromDynamic(dynamic raw) {
    if (raw is String) {
      return StremioResource(name: raw);
    }
    if (raw is Map<String, dynamic>) {
      return StremioResource(
        name: raw['name']?.toString() ?? '',
        types: _asStringList(raw['types']),
        idPrefixes: _asStringList(raw['idPrefixes']),
      );
    }
    return const StremioResource(name: '');
  }

  dynamic toJson() {
    if (types.isEmpty && idPrefixes.isEmpty) return name;
    return {
      'name': name,
      if (types.isNotEmpty) 'types': types,
      if (idPrefixes.isNotEmpty) 'idPrefixes': idPrefixes,
    };
  }
}

class StremioExtra {
  final String name;
  final bool isRequired;
  final List<String> options;

  const StremioExtra({
    this.name = '',
    this.isRequired = false,
    this.options = const [],
  });

  factory StremioExtra.fromJson(Map<String, dynamic> json) {
    return StremioExtra(
      name: json['name']?.toString() ?? '',
      isRequired: json['isRequired'] == true,
      options: _asStringList(json['options']),
    );
  }

  Map<String, dynamic> toJson() => {
        'name': name,
        'isRequired': isRequired,
        'options': options,
      };
}

class StremioCatalog {
  final String type;
  final String id;
  final String name;
  final List<StremioExtra> extra;
  final List<String> genres;

  const StremioCatalog({
    this.type = 'movie',
    this.id = '',
    this.name = '',
    this.extra = const [],
    this.genres = const [],
  });

  List<String> allGenres() {
    final fromExtra = extra
        .where((e) => e.name.toLowerCase() == 'genre')
        .expand((e) => e.options)
        .toList();
    final combined = <String>{...fromExtra, ...genres};
    return combined.where((g) => g.trim().isNotEmpty).toList();
  }

  bool supportsSearch() => extra.any((e) => e.name.toLowerCase() == 'search');

  bool requiresSearch() =>
      extra.any((e) => e.name.toLowerCase() == 'search' && e.isRequired);

  factory StremioCatalog.fromJson(Map<String, dynamic> json) {
    final extraRaw = json['extra'] as List? ?? const [];
    return StremioCatalog(
      type: json['type']?.toString() ?? 'movie',
      id: json['id']?.toString() ?? '',
      name: json['name']?.toString() ?? '',
      extra: extraRaw
          .whereType<Map<String, dynamic>>()
          .map(StremioExtra.fromJson)
          .toList(),
      genres: _asStringList(json['genres']),
    );
  }

  Map<String, dynamic> toJson() => {
        'type': type,
        'id': id,
        'name': name,
        'extra': extra.map((e) => e.toJson()).toList(),
        'genres': genres,
      };
}

class StremioManifest {
  final String id;
  final String version;
  final String name;
  final String description;
  final String? logo;
  final List<String> types;
  final List<StremioResource> resources;
  final List<StremioCatalog> catalogs;
  final List<String> idPrefixes;

  const StremioManifest({
    this.id = '',
    this.version = '1.0.0',
    this.name = '',
    this.description = '',
    this.logo,
    this.types = const [],
    this.resources = const [],
    this.catalogs = const [],
    this.idPrefixes = const [],
  });

  bool supportsResource(String resourceName) {
    final target = resourceName.toLowerCase();
    return resources.any((r) => r.name.toLowerCase() == target);
  }

  factory StremioManifest.fromJson(Map<String, dynamic> json) {
    final resRaw = json['resources'] as List? ?? const [];
    final catRaw = json['catalogs'] as List? ?? const [];
    return StremioManifest(
      id: json['id']?.toString() ?? '',
      version: json['version']?.toString() ?? '1.0.0',
      name: json['name']?.toString() ?? '',
      description: json['description']?.toString() ?? '',
      logo: _asNonBlankString(json['logo']),
      types: _asStringList(json['types']),
      resources: resRaw.map(StremioResource.fromDynamic).toList(),
      catalogs: catRaw
          .whereType<Map<String, dynamic>>()
          .map(StremioCatalog.fromJson)
          .toList(),
      idPrefixes: _asStringList(json['idPrefixes']),
    );
  }

  Map<String, dynamic> toJson() => {
        'id': id,
        'version': version,
        'name': name,
        'description': description,
        'logo': logo,
        'types': types,
        'resources': resources.map((r) => r.toJson()).toList(),
        'catalogs': catalogs.map((c) => c.toJson()).toList(),
        'idPrefixes': idPrefixes,
      };
}

class CatalogItem {
  final String id;
  final String type;
  final String name;
  final String? poster;
  final String? background;
  final String? logo;
  final String? description;
  final String? releaseInfo;
  final String? imdbRating;
  final List<String> genres;
  final String? runtime;
  final String? year;

  const CatalogItem({
    this.id = '',
    this.type = 'movie',
    this.name = '',
    this.poster,
    this.background,
    this.logo,
    this.description,
    this.releaseInfo,
    this.imdbRating,
    this.genres = const [],
    this.runtime,
    this.year,
  });

  String get displayYear {
    final rel = releaseInfo ?? '';
    if (rel.length >= 4 && RegExp(r'^\d{4}').hasMatch(rel)) {
      return rel.substring(0, 4);
    }
    final yr = year ?? '';
    if (yr.length >= 4 && RegExp(r'^\d{4}').hasMatch(yr)) {
      return yr.substring(0, 4);
    }
    return rel;
  }

  bool get isSeries => type.toLowerCase() == 'series';

  factory CatalogItem.fromJson(Map<String, dynamic> json) {
    return CatalogItem(
      id: json['id']?.toString() ?? '',
      type: json['type']?.toString() ?? 'movie',
      name: json['name']?.toString() ?? '',
      poster: _asNonBlankString(json['poster']),
      background: _asNonBlankString(json['background']),
      logo: _asNonBlankString(json['logo']),
      description: _asNonBlankString(json['description']),
      releaseInfo: _asNonBlankString(json['releaseInfo']),
      imdbRating: _asNonBlankString(json['imdbRating']),
      genres: _asStringList(json['genres']),
      runtime: _asNonBlankString(json['runtime']),
      year: _asNonBlankString(json['year']),
    );
  }
}

class CatalogRowData {
  final String addonId;
  final String addonName;
  final StremioCatalog catalog;
  final List<CatalogItem> items;

  const CatalogRowData({
    required this.addonId,
    required this.addonName,
    required this.catalog,
    required this.items,
  });
}

class TrailerItem {
  final String source;
  final String type;

  const TrailerItem({this.source = '', this.type = 'Trailer'});

  factory TrailerItem.fromJson(Map<String, dynamic> json) => TrailerItem(
        source: json['source']?.toString() ?? '',
        type: json['type']?.toString() ?? 'Trailer',
      );
}

class CastMember {
  final String name;
  final String? character;
  final String? photo;

  const CastMember({required this.name, this.character, this.photo});

  factory CastMember.fromJson(Map<String, dynamic> json) => CastMember(
        name: json['name']?.toString() ?? '',
        character: _asNonBlankString(json['character']),
        photo: _asNonBlankString(json['photo']),
      );
}

class MetaVideo {
  final String id;
  final String? title;
  final String? name;
  final int season;
  final int episode;
  final int? number;
  final String? overview;
  final String? description;
  final String? thumbnail;
  final String? released;

  const MetaVideo({
    this.id = '',
    this.title,
    this.name,
    this.season = 1,
    this.episode = 1,
    this.number,
    this.overview,
    this.description,
    this.thumbnail,
    this.released,
  });

  int get episodeNumber => episode > 0 ? episode : (number ?? 1);

  String get displayTitle =>
      _asNonBlankString(title) ??
      _asNonBlankString(name) ??
      'Episode $episodeNumber';

  String get displayOverview =>
      _asNonBlankString(overview) ?? _asNonBlankString(description) ?? '';

  factory MetaVideo.fromJson(Map<String, dynamic> json) {
    return MetaVideo(
      id: json['id']?.toString() ?? '',
      title: _asNonBlankString(json['title']),
      name: _asNonBlankString(json['name']),
      season: _asInt(json['season']) ?? 1,
      episode: _asInt(json['episode']) ?? 0,
      number: _asInt(json['number']),
      overview: _asNonBlankString(json['overview']),
      description: _asNonBlankString(json['description']),
      thumbnail: _asNonBlankString(json['thumbnail']),
      released: _asNonBlankString(json['released']),
    );
  }
}

class MetaDetail {
  final String id;
  final String type;
  final String name;
  final String? poster;
  final String? background;
  final String? logo;
  final String? description;
  final String? releaseInfo;
  final String? imdbRating;
  final String? runtime;
  final List<String> genres;
  final List<String> cast;
  final List<String> director;
  final List<String> writer;
  final String? country;
  final String? awards;
  final List<TrailerItem> trailers;
  final List<MetaVideo> videos;
  final List<CastMember> richCast;
  final int? moviedbId;

  const MetaDetail({
    this.id = '',
    this.type = 'movie',
    this.name = '',
    this.poster,
    this.background,
    this.logo,
    this.description,
    this.releaseInfo,
    this.imdbRating,
    this.runtime,
    this.genres = const [],
    this.cast = const [],
    this.director = const [],
    this.writer = const [],
    this.country,
    this.awards,
    this.trailers = const [],
    this.videos = const [],
    this.richCast = const [],
    this.moviedbId,
  });

  String get displayYear {
    final rel = releaseInfo ?? '';
    if (rel.length >= 4 && RegExp(r'^\d{4}').hasMatch(rel)) {
      return rel.substring(0, 4);
    }
    return rel;
  }

  bool get isSeries => type.toLowerCase() == 'series';

  String? get trailerYoutubeId {
    for (final t in trailers) {
      if (t.source.trim().isNotEmpty) return t.source.trim();
    }
    return null;
  }

  List<CastMember> resolvedCast() {
    final rich = richCast.where((c) => c.name.trim().isNotEmpty).toList();
    if (rich.isNotEmpty) return rich;
    return cast
        .where((c) => c.trim().isNotEmpty)
        .map((c) => CastMember(name: c))
        .toList();
  }

  factory MetaDetail.fromJson(Map<String, dynamic> json) {
    final extras = json['app_extras'] as Map<String, dynamic>?;
    final richCastRaw = extras?['cast'] as List? ?? const [];
    final trailersRaw = json['trailers'] as List? ?? const [];
    final videosRaw = json['videos'] as List? ?? const [];

    return MetaDetail(
      id: json['id']?.toString() ?? '',
      type: json['type']?.toString() ?? 'movie',
      name: json['name']?.toString() ?? '',
      poster: _asNonBlankString(json['poster']),
      background: _asNonBlankString(json['background']),
      logo: _asNonBlankString(json['logo']),
      description: _asNonBlankString(json['description']),
      releaseInfo: _asNonBlankString(json['releaseInfo']),
      imdbRating: _asNonBlankString(json['imdbRating']),
      runtime: _asNonBlankString(json['runtime']),
      genres: _asStringList(json['genres']),
      cast: _asStringList(json['cast']),
      director: _asStringList(json['director']),
      writer: _asStringList(json['writer']),
      country: _asNonBlankString(json['country']),
      awards: _asNonBlankString(json['awards']),
      trailers: trailersRaw
          .whereType<Map<String, dynamic>>()
          .map(TrailerItem.fromJson)
          .toList(),
      videos: videosRaw
          .whereType<Map<String, dynamic>>()
          .map(MetaVideo.fromJson)
          .toList(),
      richCast: richCastRaw
          .whereType<Map<String, dynamic>>()
          .map(CastMember.fromJson)
          .toList(),
      moviedbId: _asInt(json['moviedb_id']) ?? _asInt(json['moviedbId']),
    );
  }
}

enum StreamQuality {
  uhd4k('4K UHD', '4K'),
  fhd1080p('1080p FHD', '1080p'),
  hd720p('720p HD', '720p'),
  sd480p('480p SD', '480p'),
  unknown('HD', 'AUTO');

  final String label;
  final String shortLabel;
  const StreamQuality(this.label, this.shortLabel);
}

enum StreamFormat {
  hls('HLS'),
  dash('DASH'),
  mkv('MKV'),
  mp4('MP4'),
  torrent('P2P'),
  direct('DIRECT');

  final String label;
  const StreamFormat(this.label);
}

class SubtitleTrack {
  final String id;
  final String url;
  final String lang;
  final String label;
  final bool isLocal;

  const SubtitleTrack({
    this.id = '',
    this.url = '',
    this.lang = 'English',
    this.label = '',
    this.isLocal = false,
  });

  String get displayLabel {
    if (label.trim().isNotEmpty) return label.trim();
    if (lang.trim().isNotEmpty) return lang.trim();
    return 'Subtitle';
  }

  factory SubtitleTrack.fromJson(Map<String, dynamic> json) => SubtitleTrack(
        id: json['id']?.toString() ?? '',
        url: json['url']?.toString() ?? '',
        lang: json['lang']?.toString() ?? 'English',
        label: json['label']?.toString() ?? '',
        isLocal: json['isLocal'] == true,
      );

  Map<String, dynamic> toJson() => {
        'id': id,
        'url': url,
        'lang': lang,
        'label': label,
        'isLocal': isLocal,
      };
}

class ResolvedStream {
  final String id;
  final String providerName;
  final String title;
  final String description;
  final String? url;
  final String? infoHash;
  final int? fileIdx;
  final List<String> trackers;
  final String? magnetUri;
  final Map<String, String> headers;
  final StreamQuality quality;
  final StreamFormat format;
  final int? sizeBytes;
  final String? sizeLabel;
  final String? languageTag;
  final List<SubtitleTrack> subtitles;
  final int score;

  const ResolvedStream({
    required this.id,
    required this.providerName,
    required this.title,
    this.description = '',
    this.url,
    this.infoHash,
    this.fileIdx,
    this.trackers = const [],
    this.magnetUri,
    this.headers = const {},
    this.quality = StreamQuality.unknown,
    this.format = StreamFormat.direct,
    this.sizeBytes,
    this.sizeLabel,
    this.languageTag,
    this.subtitles = const [],
    this.score = 0,
  });

  bool get isTorrent => infoHash != null && (url == null || url!.trim().isEmpty);

  ResolvedStream copyWith({int? score}) => ResolvedStream(
        id: id,
        providerName: providerName,
        title: title,
        description: description,
        url: url,
        infoHash: infoHash,
        fileIdx: fileIdx,
        trackers: trackers,
        magnetUri: magnetUri,
        headers: headers,
        quality: quality,
        format: format,
        sizeBytes: sizeBytes,
        sizeLabel: sizeLabel,
        languageTag: languageTag,
        subtitles: subtitles,
        score: score ?? this.score,
      );
}

class StreamSearchState {
  final bool isSearching;
  final int completedSources;
  final int totalSources;
  final List<ResolvedStream> streams;

  const StreamSearchState({
    this.isSearching = false,
    this.completedSources = 0,
    this.totalSources = 0,
    this.streams = const [],
  });
}

class CatalogAddonConfig {
  final String id;
  final String name;
  final String manifestUrl;
  final bool enabled;
  final bool isDefault;
  final bool isOfficial;
  final StremioManifest? manifest;

  const CatalogAddonConfig({
    required this.id,
    required this.name,
    required this.manifestUrl,
    this.enabled = true,
    this.isDefault = false,
    this.isOfficial = false,
    this.manifest,
  });

  CatalogAddonConfig copyWith({
    String? name,
    bool? enabled,
    StremioManifest? manifest,
  }) =>
      CatalogAddonConfig(
        id: id,
        name: name ?? this.name,
        manifestUrl: manifestUrl,
        enabled: enabled ?? this.enabled,
        isDefault: isDefault,
        isOfficial: isOfficial,
        manifest: manifest ?? this.manifest,
      );

  factory CatalogAddonConfig.fromJson(Map<String, dynamic> json) =>
      CatalogAddonConfig(
        id: json['id']?.toString() ?? '',
        name: json['name']?.toString() ?? '',
        manifestUrl: json['manifestUrl']?.toString() ?? '',
        enabled: json['enabled'] != false,
        isDefault: json['isDefault'] == true,
        isOfficial: json['isOfficial'] == true,
        manifest: json['manifest'] is Map<String, dynamic>
            ? StremioManifest.fromJson(json['manifest'] as Map<String, dynamic>)
            : null,
      );

  Map<String, dynamic> toJson() => {
        'id': id,
        'name': name,
        'manifestUrl': manifestUrl,
        'enabled': enabled,
        'isDefault': isDefault,
        'isOfficial': isOfficial,
        'manifest': manifest?.toJson(),
      };
}

class StreamAddonConfig {
  final String id;
  final String name;
  final String manifestUrl;
  final bool enabled;
  final bool isDefault;
  final StremioManifest? manifest;

  const StreamAddonConfig({
    required this.id,
    required this.name,
    required this.manifestUrl,
    this.enabled = true,
    this.isDefault = false,
    this.manifest,
  });

  StreamAddonConfig copyWith({
    String? name,
    bool? enabled,
    StremioManifest? manifest,
  }) =>
      StreamAddonConfig(
        id: id,
        name: name ?? this.name,
        manifestUrl: manifestUrl,
        enabled: enabled ?? this.enabled,
        isDefault: isDefault,
        manifest: manifest ?? this.manifest,
      );

  factory StreamAddonConfig.fromJson(Map<String, dynamic> json) =>
      StreamAddonConfig(
        id: json['id']?.toString() ?? '',
        name: json['name']?.toString() ?? '',
        manifestUrl: json['manifestUrl']?.toString() ?? '',
        enabled: json['enabled'] != false,
        isDefault: json['isDefault'] == true,
        manifest: json['manifest'] is Map<String, dynamic>
            ? StremioManifest.fromJson(json['manifest'] as Map<String, dynamic>)
            : null,
      );

  Map<String, dynamic> toJson() => {
        'id': id,
        'name': name,
        'manifestUrl': manifestUrl,
        'enabled': enabled,
        'isDefault': isDefault,
        'manifest': manifest?.toJson(),
      };
}

class ProviderEntry {
  final String id;
  final String name;
  final String filename;
  final String scriptUrl;
  final bool enabled;
  final List<String> supportedTypes;
  final List<String> formats;
  final String version;

  const ProviderEntry({
    required this.id,
    required this.name,
    required this.filename,
    required this.scriptUrl,
    this.enabled = true,
    this.supportedTypes = const ['movie', 'tv'],
    this.formats = const [],
    this.version = '1.0.0',
  });

  ProviderEntry copyWith({bool? enabled}) => ProviderEntry(
        id: id,
        name: name,
        filename: filename,
        scriptUrl: scriptUrl,
        enabled: enabled ?? this.enabled,
        supportedTypes: supportedTypes,
        formats: formats,
        version: version,
      );

  factory ProviderEntry.fromJson(Map<String, dynamic> json) => ProviderEntry(
        id: json['id']?.toString() ?? '',
        name: json['name']?.toString() ?? '',
        filename: json['filename']?.toString() ?? '',
        scriptUrl: json['scriptUrl']?.toString() ?? '',
        enabled: json['enabled'] != false,
        supportedTypes: _asStringList(json['supportedTypes']),
        formats: _asStringList(json['formats']),
        version: json['version']?.toString() ?? '1.0.0',
      );

  Map<String, dynamic> toJson() => {
        'id': id,
        'name': name,
        'filename': filename,
        'scriptUrl': scriptUrl,
        'enabled': enabled,
        'supportedTypes': supportedTypes,
        'formats': formats,
        'version': version,
      };
}

class ProviderManifestConfig {
  final String id;
  final String name;
  final String manifestUrl;
  final bool enabled;
  final bool isDefault;
  final bool isSingleScript;
  final List<ProviderEntry> providers;

  const ProviderManifestConfig({
    required this.id,
    required this.name,
    required this.manifestUrl,
    this.enabled = true,
    this.isDefault = false,
    this.isSingleScript = false,
    this.providers = const [],
  });

  ProviderManifestConfig copyWith({
    String? name,
    bool? enabled,
    List<ProviderEntry>? providers,
  }) =>
      ProviderManifestConfig(
        id: id,
        name: name ?? this.name,
        manifestUrl: manifestUrl,
        enabled: enabled ?? this.enabled,
        isDefault: isDefault,
        isSingleScript: isSingleScript,
        providers: providers ?? this.providers,
      );

  factory ProviderManifestConfig.fromJson(Map<String, dynamic> json) {
    final pRaw = json['providers'] as List? ?? const [];
    return ProviderManifestConfig(
      id: json['id']?.toString() ?? '',
      name: json['name']?.toString() ?? '',
      manifestUrl: json['manifestUrl']?.toString() ?? '',
      enabled: json['enabled'] != false,
      isDefault: json['isDefault'] == true,
      isSingleScript: json['isSingleScript'] == true,
      providers: pRaw
          .whereType<Map<String, dynamic>>()
          .map(ProviderEntry.fromJson)
          .toList(),
    );
  }

  Map<String, dynamic> toJson() => {
        'id': id,
        'name': name,
        'manifestUrl': manifestUrl,
        'enabled': enabled,
        'isDefault': isDefault,
        'isSingleScript': isSingleScript,
        'providers': providers.map((p) => p.toJson()).toList(),
      };
}

class WatchlistItem {
  final String id;
  final String type;
  final String name;
  final String? poster;
  final String? background;
  final String? imdbRating;
  final String? year;
  final int addedAtMs;

  const WatchlistItem({
    required this.id,
    required this.type,
    required this.name,
    this.poster,
    this.background,
    this.imdbRating,
    this.year,
    this.addedAtMs = 0,
  });

  factory WatchlistItem.fromJson(Map<String, dynamic> json) => WatchlistItem(
        id: json['id']?.toString() ?? '',
        type: json['type']?.toString() ?? 'movie',
        name: json['name']?.toString() ?? '',
        poster: _asNonBlankString(json['poster']),
        background: _asNonBlankString(json['background']),
        imdbRating: _asNonBlankString(json['imdbRating']),
        year: _asNonBlankString(json['year']),
        addedAtMs: _asInt(json['addedAtMs']) ?? 0,
      );

  Map<String, dynamic> toJson() => {
        'id': id,
        'type': type,
        'name': name,
        'poster': poster,
        'background': background,
        'imdbRating': imdbRating,
        'year': year,
        'addedAtMs': addedAtMs,
      };
}

class WatchHistoryItem {
  final String contentKey;
  final String metaId;
  final String type;
  final String title;
  final String? poster;
  final String? backdrop;
  final int? season;
  final int? episode;
  final String? episodeTitle;
  final int positionMs;
  final int durationMs;
  final bool completed;
  final int updatedAtMs;

  const WatchHistoryItem({
    required this.contentKey,
    required this.metaId,
    required this.type,
    required this.title,
    this.poster,
    this.backdrop,
    this.season,
    this.episode,
    this.episodeTitle,
    this.positionMs = 0,
    this.durationMs = 0,
    this.completed = false,
    this.updatedAtMs = 0,
  });

  double get progressFraction {
    if (durationMs <= 0) return 0.0;
    return (positionMs / durationMs).clamp(0.0, 1.0);
  }

  factory WatchHistoryItem.fromJson(Map<String, dynamic> json) =>
      WatchHistoryItem(
        contentKey: json['contentKey']?.toString() ?? '',
        metaId: json['metaId']?.toString() ?? '',
        type: json['type']?.toString() ?? 'movie',
        title: json['title']?.toString() ?? '',
        poster: _asNonBlankString(json['poster']),
        backdrop: _asNonBlankString(json['backdrop']),
        season: _asInt(json['season']),
        episode: _asInt(json['episode']),
        episodeTitle: _asNonBlankString(json['episodeTitle']),
        positionMs: _asInt(json['positionMs']) ?? 0,
        durationMs: _asInt(json['durationMs']) ?? 0,
        completed: json['completed'] == true,
        updatedAtMs: _asInt(json['updatedAtMs']) ?? 0,
      );

  Map<String, dynamic> toJson() => {
        'contentKey': contentKey,
        'metaId': metaId,
        'type': type,
        'title': title,
        'poster': poster,
        'backdrop': backdrop,
        'season': season,
        'episode': episode,
        'episodeTitle': episodeTitle,
        'positionMs': positionMs,
        'durationMs': durationMs,
        'completed': completed,
        'updatedAtMs': updatedAtMs,
      };
}

enum DownloadStatus {
  queued,
  downloading,
  paused,
  completed,
  failed;

  static DownloadStatus fromString(String raw) {
    switch (raw.toUpperCase()) {
      case 'DOWNLOADING':
        return DownloadStatus.downloading;
      case 'PAUSED':
        return DownloadStatus.paused;
      case 'COMPLETED':
        return DownloadStatus.completed;
      case 'FAILED':
        return DownloadStatus.failed;
      default:
        return DownloadStatus.queued;
    }
  }
}

class LocalSubtitleFile {
  final String label;
  final String lang;
  final String filePath;

  const LocalSubtitleFile({
    required this.label,
    required this.lang,
    required this.filePath,
  });

  factory LocalSubtitleFile.fromJson(Map<String, dynamic> json) =>
      LocalSubtitleFile(
        label: json['label']?.toString() ?? 'Subtitle',
        lang: json['lang']?.toString() ?? 'English',
        filePath: json['filePath']?.toString() ?? '',
      );

  Map<String, dynamic> toJson() => {
        'label': label,
        'lang': lang,
        'filePath': filePath,
      };
}

class DownloadRecord {
  final String downloadId;
  final String metaId;
  final String type;
  final String title;
  final String? episodeTitle;
  final int? season;
  final int? episode;
  final String? poster;
  final String? thumbnail;
  final String streamUrl;
  final Map<String, String> headers;
  final String providerName;
  final String qualityLabel;
  final String formatLabel;
  final DownloadStatus status;
  final int downloadedBytes;
  final int totalBytes;
  final double percent;
  final int speedBytesPerSec;
  final String? error;
  final List<LocalSubtitleFile> localSubtitles;

  const DownloadRecord({
    required this.downloadId,
    required this.metaId,
    required this.type,
    required this.title,
    this.episodeTitle,
    this.season,
    this.episode,
    this.poster,
    this.thumbnail,
    required this.streamUrl,
    this.headers = const {},
    this.providerName = '',
    this.qualityLabel = 'HD',
    this.formatLabel = 'MP4',
    this.status = DownloadStatus.queued,
    this.downloadedBytes = 0,
    this.totalBytes = 0,
    this.percent = 0.0,
    this.speedBytesPerSec = 0,
    this.error,
    this.localSubtitles = const [],
  });

  DownloadRecord copyWith({
    DownloadStatus? status,
    int? downloadedBytes,
    int? totalBytes,
    double? percent,
    int? speedBytesPerSec,
    String? error,
    List<LocalSubtitleFile>? localSubtitles,
  }) =>
      DownloadRecord(
        downloadId: downloadId,
        metaId: metaId,
        type: type,
        title: title,
        episodeTitle: episodeTitle,
        season: season,
        episode: episode,
        poster: poster,
        thumbnail: thumbnail,
        streamUrl: streamUrl,
        headers: headers,
        providerName: providerName,
        qualityLabel: qualityLabel,
        formatLabel: formatLabel,
        status: status ?? this.status,
        downloadedBytes: downloadedBytes ?? this.downloadedBytes,
        totalBytes: totalBytes ?? this.totalBytes,
        percent: percent ?? this.percent,
        speedBytesPerSec: speedBytesPerSec ?? this.speedBytesPerSec,
        error: error,
        localSubtitles: localSubtitles ?? this.localSubtitles,
      );

  factory DownloadRecord.fromJson(Map<String, dynamic> json) {
    final hdrRaw = json['headers'] as Map? ?? const {};
    final subsRaw = json['localSubtitles'] as List? ?? const [];
    return DownloadRecord(
      downloadId: json['downloadId']?.toString() ?? '',
      metaId: json['metaId']?.toString() ?? '',
      type: json['type']?.toString() ?? 'movie',
      title: json['title']?.toString() ?? '',
      episodeTitle: _asNonBlankString(json['episodeTitle']),
      season: _asInt(json['season']),
      episode: _asInt(json['episode']),
      poster: _asNonBlankString(json['poster']),
      thumbnail: _asNonBlankString(json['thumbnail']),
      streamUrl: json['streamUrl']?.toString() ?? '',
      headers: hdrRaw.map((k, v) => MapEntry(k.toString(), v.toString())),
      providerName: json['providerName']?.toString() ?? '',
      qualityLabel: json['qualityLabel']?.toString() ?? 'HD',
      formatLabel: json['formatLabel']?.toString() ?? 'MP4',
      status: DownloadStatus.fromString(json['status']?.toString() ?? 'QUEUED'),
      downloadedBytes: _asInt(json['downloadedBytes']) ?? 0,
      totalBytes: _asInt(json['totalBytes']) ?? 0,
      percent: (json['percent'] is num) ? (json['percent'] as num).toDouble() : 0.0,
      speedBytesPerSec: _asInt(json['speedBytesPerSec']) ?? 0,
      error: _asNonBlankString(json['error']),
      localSubtitles: subsRaw
          .whereType<Map<String, dynamic>>()
          .map(LocalSubtitleFile.fromJson)
          .toList(),
    );
  }

  Map<String, dynamic> toJson() => {
        'downloadId': downloadId,
        'metaId': metaId,
        'type': type,
        'title': title,
        'episodeTitle': episodeTitle,
        'season': season,
        'episode': episode,
        'poster': poster,
        'thumbnail': thumbnail,
        'streamUrl': streamUrl,
        'headers': headers,
        'providerName': providerName,
        'qualityLabel': qualityLabel,
        'formatLabel': formatLabel,
        'status': status.name.toUpperCase(),
        'downloadedBytes': downloadedBytes,
        'totalBytes': totalBytes,
        'percent': percent,
        'speedBytesPerSec': speedBytesPerSec,
        'error': error,
        'localSubtitles': localSubtitles.map((e) => e.toJson()).toList(),
      };
}

enum PreferredQuality {
  auto('Auto (Best Available)'),
  uhd4k('4K UHD (2160p)'),
  fhd1080p('Full HD (1080p)'),
  hd720p('HD (720p)'),
  sd480p('SD (480p)');

  final String label;
  const PreferredQuality(this.label);
}

enum PreferredAudio {
  auto('Auto', []),
  multi('Multi / Dual Audio', ['multi', 'dual']),
  hindi('Hindi', ['hindi', 'hin']),
  english('English', ['english', 'eng']),
  japanese('Japanese', ['japanese', 'jpn']),
  spanish('Spanish', ['spanish', 'spa', 'latino']);

  final String label;
  final List<String> tagHints;
  const PreferredAudio(this.label, this.tagHints);
}

enum AspectRatioMode {
  fit('Fit', 'FIT'),
  fill('Fill', 'FILL'),
  zoom('Zoom', 'ZOOM'),
  ratio16x9('16:9', 'RATIO_16_9');

  final String label;
  final String nativeKey;
  const AspectRatioMode(this.label, this.nativeKey);
}

class AppSettings {
  final PreferredQuality preferredQuality;
  final PreferredAudio preferredAudio;
  final AspectRatioMode defaultAspectRatio;
  final bool autoLandscapeFullscreen;
  final bool autoPlayNextEpisode;

  const AppSettings({
    this.preferredQuality = PreferredQuality.auto,
    this.preferredAudio = PreferredAudio.auto,
    this.defaultAspectRatio = AspectRatioMode.fit,
    this.autoLandscapeFullscreen = true,
    this.autoPlayNextEpisode = true,
  });

  AppSettings copyWith({
    PreferredQuality? preferredQuality,
    PreferredAudio? preferredAudio,
    AspectRatioMode? defaultAspectRatio,
    bool? autoLandscapeFullscreen,
    bool? autoPlayNextEpisode,
  }) =>
      AppSettings(
        preferredQuality: preferredQuality ?? this.preferredQuality,
        preferredAudio: preferredAudio ?? this.preferredAudio,
        defaultAspectRatio: defaultAspectRatio ?? this.defaultAspectRatio,
        autoLandscapeFullscreen:
            autoLandscapeFullscreen ?? this.autoLandscapeFullscreen,
        autoPlayNextEpisode: autoPlayNextEpisode ?? this.autoPlayNextEpisode,
      );

  factory AppSettings.fromJson(Map<String, dynamic> json) => AppSettings(
        preferredQuality: PreferredQuality.values.firstWhere(
          (e) => e.name == json['preferredQuality'],
          orElse: () => PreferredQuality.auto,
        ),
        preferredAudio: PreferredAudio.values.firstWhere(
          (e) => e.name == json['preferredAudio'],
          orElse: () => PreferredAudio.auto,
        ),
        defaultAspectRatio: AspectRatioMode.values.firstWhere(
          (e) => e.name == json['defaultAspectRatio'],
          orElse: () => AspectRatioMode.fit,
        ),
        autoLandscapeFullscreen: json['autoLandscapeFullscreen'] != false,
        autoPlayNextEpisode: json['autoPlayNextEpisode'] != false,
      );

  Map<String, dynamic> toJson() => {
        'preferredQuality': preferredQuality.name,
        'preferredAudio': preferredAudio.name,
        'defaultAspectRatio': defaultAspectRatio.name,
        'autoLandscapeFullscreen': autoLandscapeFullscreen,
        'autoPlayNextEpisode': autoPlayNextEpisode,
      };
}

class TorrentHudState {
  final bool active;
  final bool ready;
  final int progressPercent;
  final int downloadRateKbps;
  final int seeds;
  final String statusText;
  final String? localStreamUrl;
  final String? error;

  const TorrentHudState({
    this.active = false,
    this.ready = false,
    this.progressPercent = 0,
    this.downloadRateKbps = 0,
    this.seeds = 0,
    this.statusText = 'Preparing P2P Stream',
    this.localStreamUrl,
    this.error,
  });

  factory TorrentHudState.fromMap(Map<dynamic, dynamic> map) => TorrentHudState(
        active: map['active'] == true,
        ready: map['ready'] == true,
        progressPercent: _asInt(map['progressPercent']) ?? 0,
        downloadRateKbps: _asInt(map['downloadRateKbps']) ?? 0,
        seeds: _asInt(map['seeds']) ?? 0,
        statusText: map['statusText']?.toString() ?? 'Preparing P2P Stream',
        localStreamUrl: _asNonBlankString(map['localStreamUrl']),
        error: _asNonBlankString(map['error']),
      );
}

class TrackInfo {
  final int groupIndex;
  final int trackIndex;
  final String label;
  final String language;
  final bool selected;

  const TrackInfo({
    required this.groupIndex,
    required this.trackIndex,
    required this.label,
    required this.language,
    required this.selected,
  });

  factory TrackInfo.fromMap(Map<dynamic, dynamic> map) => TrackInfo(
        groupIndex: _asInt(map['groupIndex']) ?? 0,
        trackIndex: _asInt(map['trackIndex']) ?? 0,
        label: map['label']?.toString() ?? 'Track',
        language: map['language']?.toString() ?? '',
        selected: map['selected'] == true,
      );
}

class PlayerEventState {
  final int positionMs;
  final int durationMs;
  final int bufferedPositionMs;
  final bool isPlaying;
  final bool isBuffering;
  final String playbackState;
  final double speed;
  final String? error;
  final List<TrackInfo> audioTracks;
  final List<TrackInfo> subtitleTracks;
  final bool subtitlesDisabled;

  const PlayerEventState({
    this.positionMs = 0,
    this.durationMs = 0,
    this.bufferedPositionMs = 0,
    this.isPlaying = false,
    this.isBuffering = false,
    this.playbackState = 'idle',
    this.speed = 1.0,
    this.error,
    this.audioTracks = const [],
    this.subtitleTracks = const [],
    this.subtitlesDisabled = false,
  });

  factory PlayerEventState.fromMap(Map<dynamic, dynamic> map) {
    final audioRaw = map['audioTracks'] as List? ?? const [];
    final subRaw = map['subtitleTracks'] as List? ?? const [];
    return PlayerEventState(
      positionMs: _asInt(map['positionMs']) ?? 0,
      durationMs: _asInt(map['durationMs']) ?? 0,
      bufferedPositionMs: _asInt(map['bufferedPositionMs']) ?? 0,
      isPlaying: map['isPlaying'] == true,
      isBuffering: map['isBuffering'] == true,
      playbackState: map['playbackState']?.toString() ?? 'idle',
      speed: (map['speed'] is num) ? (map['speed'] as num).toDouble() : 1.0,
      error: _asNonBlankString(map['error']),
      audioTracks: audioRaw
          .whereType<Map>()
          .map((e) => TrackInfo.fromMap(e))
          .toList(),
      subtitleTracks: subRaw
          .whereType<Map>()
          .map((e) => TrackInfo.fromMap(e))
          .toList(),
      subtitlesDisabled: map['subtitlesDisabled'] == true,
    );
  }
}

class PlayerLaunchArgs {
  final String metaId;
  final String type;
  final String title;
  final String? poster;
  final String? backdrop;
  final int? season;
  final int? episode;
  final String? episodeTitle;
  final int startPositionMs;
  final bool isOffline;
  final ResolvedStream? selectedStream;
  final List<ResolvedStream> allStreams;
  final List<MetaVideo> episodes;
  final DownloadRecord? offlineRecord;

  const PlayerLaunchArgs({
    required this.metaId,
    required this.type,
    required this.title,
    this.poster,
    this.backdrop,
    this.season,
    this.episode,
    this.episodeTitle,
    this.startPositionMs = 0,
    this.isOffline = false,
    this.selectedStream,
    this.allStreams = const [],
    this.episodes = const [],
    this.offlineRecord,
  });
}
