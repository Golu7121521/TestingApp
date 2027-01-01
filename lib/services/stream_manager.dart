import 'dart:async';
import 'dart:convert';
import '../models/models.dart';
import 'native_bridge.dart';
import 'stremio_client.dart';

class StreamManager {
  StreamManager._();

  static Stream<StreamSearchState> searchStreams({
    required String metaId,
    required String type,
    int? season,
    int? episode,
    MetaDetail? meta,
    required List<StreamAddonConfig> streamAddons,
    required List<ProviderManifestConfig> providerManifests,
    required AppSettings settings,
  }) async* {
    final enabledAddons = streamAddons.where((a) => a.enabled).toList();
    final jsType = type.toLowerCase() == 'series' ? 'tv' : 'movie';
    final enabledProviders = providerManifests
        .where((m) => m.enabled)
        .expand((m) => m.providers)
        .where((p) =>
            p.enabled &&
            (p.supportedTypes.isEmpty ||
                p.supportedTypes
                    .any((t) => t.toLowerCase() == jsType)))
        .toList();

    final totalSources = enabledAddons.length + enabledProviders.length;
    if (totalSources == 0) {
      yield const StreamSearchState(
        isSearching: false,
        completedSources: 0,
        totalSources: 0,
        streams: [],
      );
      return;
    }

    yield StreamSearchState(
      isSearching: true,
      completedSources: 0,
      totalSources: totalSources,
      streams: const [],
    );

    final baseId = metaId.split(':').first;
    final streamId = (type.toLowerCase() == 'series' &&
            season != null &&
            episode != null)
        ? '$baseId:$season:$episode'
        : baseId;

    final tmdbIdFuture = enabledProviders.isNotEmpty
        ? StremioClient.resolveTmdbId(metaId, type, meta)
        : Future<String?>.value(null);

    final extraArgsJson = jsonEncode({
      if (meta?.name != null && meta!.name.isNotEmpty) 'title': meta.name,
      if (meta?.name != null && meta!.name.isNotEmpty) 'name': meta.name,
      if (meta != null && meta.displayYear.isNotEmpty) 'year': meta.displayYear,
      if (meta != null && meta.displayYear.isNotEmpty)
        'releaseYear': meta.displayYear,
      if (baseId.toLowerCase().startsWith('tt')) 'imdbId': baseId,
    });

    final controller = StreamController<List<ResolvedStream>>();
    final accumulated = <ResolvedStream>[];
    var completed = 0;

    Future<void> runAddon(StreamAddonConfig addon) async {
      List<ResolvedStream> found = const [];
      try {
        found = await StremioClient.fetchStreams(addon, type, streamId);
      } catch (_) {}
      if (!controller.isClosed) controller.add(found);
    }

    // Semaphore pool of max 4 concurrent JS QuickJS runs
    Future<void> runProviders() async {
      final tmdbId = await tmdbIdFuture;
      if (tmdbId == null || tmdbId.trim().isEmpty) {
        for (var i = 0; i < enabledProviders.length; i++) {
          if (!controller.isClosed) controller.add(const []);
        }
        return;
      }

      var cursor = 0;
      Future<void> worker() async {
        while (true) {
          if (cursor >= enabledProviders.length) break;
          final provider = enabledProviders[cursor++];
          List<ResolvedStream> found = const [];
          try {
            final rawJson = await NativeQuickJsBridge.executeProvider(
              scriptUrl: provider.scriptUrl,
              tmdbId: tmdbId,
              mediaType: type,
              season: season,
              episode: episode,
              extraArgsJson: extraArgsJson,
            );
            found = StremioClient.parseJsStreamArray(provider.name, rawJson);
          } catch (_) {}
          if (!controller.isClosed) controller.add(found);
        }
      }

      final workerCount =
          enabledProviders.length < 4 ? enabledProviders.length : 4;
      await Future.wait(List.generate(workerCount, (_) => worker()));
    }

    final allFutures = <Future<void>>[
      ...enabledAddons.map(runAddon),
      if (enabledProviders.isNotEmpty) runProviders(),
    ];

    unawaited(Future.wait(allFutures).whenComplete(() {
      if (!controller.isClosed) controller.close();
    }));

    await for (final batch in controller.stream) {
      completed++;
      accumulated.addAll(batch);
      final ranked = rankAndDeduplicate(
        accumulated,
        settings,
        season: season,
        episode: episode,
      );
      yield StreamSearchState(
        isSearching: completed < totalSources,
        completedSources: completed,
        totalSources: totalSources,
        streams: ranked,
      );
    }
  }

  static List<ResolvedStream> rankAndDeduplicate(
    List<ResolvedStream> rawStreams,
    AppSettings settings, {
    int? season,
    int? episode,
  }) {
    final scored = rawStreams
        .map((s) => s.copyWith(
              score: scoreStream(
                s,
                settings,
                season: season,
                episode: episode,
              ),
            ))
        .toList()
      ..sort((a, b) => b.score.compareTo(a.score));

    final seen = <String, ResolvedStream>{};
    for (final stream in scored) {
      final url = stream.url?.trim() ?? '';
      final infoHash = stream.infoHash?.trim() ?? '';
      final dedupKey = url.isNotEmpty
          ? url.split('#').first.toLowerCase()
          : (infoHash.isNotEmpty
              ? 'bt:${infoHash.toLowerCase()}:${stream.fileIdx ?? 0}'
              : stream.id);
      seen.putIfAbsent(dedupKey, () => stream);
    }
    return seen.values.toList()..sort((a, b) => b.score.compareTo(a.score));
  }

  static int scoreStream(
    ResolvedStream stream,
    AppSettings settings, {
    int? season,
    int? episode,
  }) {
    var score = 0;

    switch (stream.quality) {
      case StreamQuality.uhd4k:
        score += 400;
      case StreamQuality.fhd1080p:
        score += 320;
      case StreamQuality.hd720p:
        score += 220;
      case StreamQuality.sd480p:
        score += 120;
      case StreamQuality.unknown:
        score += 100;
    }

    final matchesPreferredQuality = switch (settings.preferredQuality) {
      PreferredQuality.auto => false,
      PreferredQuality.uhd4k => stream.quality == StreamQuality.uhd4k,
      PreferredQuality.fhd1080p => stream.quality == StreamQuality.fhd1080p,
      PreferredQuality.hd720p => stream.quality == StreamQuality.hd720p,
      PreferredQuality.sd480p => stream.quality == StreamQuality.sd480p,
    };
    if (matchesPreferredQuality) score += 180;

    final combinedText =
        '${stream.title} ${stream.description} ${stream.languageTag ?? ''}'
            .toLowerCase();
    if (settings.preferredAudio != PreferredAudio.auto) {
      if (settings.preferredAudio.tagHints
          .any((h) => combinedText.contains(h))) {
        score += 140;
      }
    }

    if (!stream.isTorrent) score += 160;
    if (stream.format == StreamFormat.hls) score += 40;
    if (stream.subtitles.isNotEmpty) score += 25;

    final sizeBytes = stream.sizeBytes;
    if (sizeBytes != null && sizeBytes > 0) {
      final mb = sizeBytes / (1024.0 * 1024.0);
      if (mb < 40.0) {
        score -= 120;
      } else if (mb >= 250.0 && mb <= 18000.0) {
        score += 30;
      } else if (mb > 45000.0) {
        score -= 40;
      }
    }

    if (season != null && episode != null) {
      final sPad = season.toString().padLeft(2, '0');
      final ePad = episode.toString().padLeft(2, '0');
      final expectedToken = 's${sPad}e$ePad';
      final matches =
          RegExp(r's(\d{1,2})e(\d{1,2})', caseSensitive: false)
              .allMatches(combinedText)
              .toList();
      if (matches.isNotEmpty) {
        final hasExact = matches.any((m) {
          final s = int.tryParse(m.group(1) ?? '');
          final e = int.tryParse(m.group(2) ?? '');
          return s == season && e == episode;
        });
        score +=
            (hasExact || combinedText.contains(expectedToken)) ? 150 : -350;
      }
    }

    return score;
  }
}
