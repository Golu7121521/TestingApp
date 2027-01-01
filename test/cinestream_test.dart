import 'dart:convert';
import 'package:flutter_test/flutter_test.dart';
import 'package:cinestream/models/models.dart';
import 'package:cinestream/services/storage_service.dart';
import 'package:cinestream/services/stremio_client.dart';
import 'package:cinestream/services/stream_manager.dart';

void main() {
  group('Default Addon & Provider Seed URLs', () {
    test('Seeds Nuvio catalog, HdHub, Pipe, and ARC Plugins manifest', () {
      final cats = StorageService.defaultCatalogAddons();
      expect(cats.length, 1);
      expect(cats.first.manifestUrl, 'https://catalog.nuvio.tv/manifest.json');

      final streams = StorageService.defaultStreamAddons();
      expect(
        streams.map((e) => e.manifestUrl),
        containsAll([
          'https://hdhub.thevolecitor.qzz.io/eyJ0b3Jib3giOiJ1bnNldCIsInF1YWxpdGllcyI6IjIxNjBwLDEwODBwLDcyMHAiLCJzb3J0IjoiZGVzYyJ9/manifest.json',
          'https://pipe.boringways.workers.dev/manifest.json',
        ]),
      );

      final packs = StorageService.defaultProviderManifests();
      expect(
        packs.first.manifestUrl,
        'https://raw.githubusercontent.com/TheARCreactorGUY/Plugins/main/manifest.json',
      );
    });
  });

  group('Stremio Manifest & Stream Parsing', () {
    test('Parses Nuvio mixed string/object resources and catalogs', () {
      const sampleJson = '''
      {
        "id": "com.nuvio.tmdb.catalogs",
        "version": "1.2.0",
        "name": "Nuvio Catalog Addon",
        "resources": [
          "catalog",
          {"name": "meta", "types": ["movie", "series"], "idPrefixes": ["tt", "tmdb:"]}
        ],
        "catalogs": [
          {
            "type": "movie",
            "id": "popular-movies",
            "name": "Popular Movies",
            "extra": [
              {"name": "search", "isRequired": false},
              {"name": "genre", "isRequired": false, "options": ["Action", "Science Fiction"]}
            ]
          }
        ]
      }
      ''';
      final manifest = StremioManifest.fromJson(
          jsonDecode(sampleJson) as Map<String, dynamic>);
      expect(manifest.supportsResource('catalog'), isTrue);
      expect(manifest.supportsResource('meta'), isTrue);
      expect(manifest.catalogs.first.supportsSearch(), isTrue);
      expect(manifest.catalogs.first.allGenres(),
          containsAll(['Action', 'Science Fiction']));
    });

    test('Filters donation/HTML wrapper streams and parses HdHub proxy headers', () {
      final donateRow = StremioClient.parseRawStremioStream('HdHub', {
        'name': 'Donate',
        'externalUrl': 'http://hdhub.thevolecitor.qzz.io/donation.html',
      });
      expect(donateRow, isNull);

      final hdhubStream = StremioClient.parseRawStremioStream('HdHub', {
        'name': 'Hdhub CJ 4K HEVC',
        'title': 'The Dark Knight 4K HEVC | en',
        'url': 'http://hdhub.thevolecitor.qzz.io/resolve/cj/tmdb/155/4khevc.m3u8',
        'behaviorHints': {
          'proxyHeaders': {
            'request': {'Referer': 'https://cinejoy.pk/'}
          }
        }
      });
      expect(hdhubStream, isNotNull);
      expect(hdhubStream!.quality, StreamQuality.uhd4k);
      expect(hdhubStream.format, StreamFormat.hls);
      expect(hdhubStream.headers['Referer'], 'https://cinejoy.pk/');
    });

    test('Parses Pipe infoHash P2P torrent streams with magnet URI', () {
      final pipeStream = StremioClient.parseRawStremioStream('Pipe', {
        'name': 'Pipe\n4K • BluRay',
        'title': 'Inception.mkv\n4K UHD\n6.64 GB',
        'infoHash': '43e3691dc6f4172841e32b25b349e2b7a980b9c5',
        'behaviorHints': {'videoSize': 7129645711},
      });
      expect(pipeStream, isNotNull);
      expect(pipeStream!.isTorrent, isTrue);
      expect(pipeStream.format, StreamFormat.torrent);
      expect(pipeStream.quality, StreamQuality.uhd4k);
      expect(pipeStream.magnetUri, startsWith('magnet:?xt=urn:btih:'));
    });
  });

  group('Genre Aliases & Stream Ranking', () {
    test('Resolves Sci-Fi and Action aliases cleanly', () {
      final genres = ['Action & Adventure', 'Science Fiction', 'Drama'];
      expect(GenreAliases.resolveMatchingGenre('Sci-Fi', genres),
          'Science Fiction');
      expect(GenreAliases.resolveMatchingGenre('Action', genres),
          'Action & Adventure');
    });

    test('Prefers HTTP 1080p over low-quality and verifies SxxExx match', () {
      const settings = AppSettings(
        preferredQuality: PreferredQuality.fhd1080p,
        preferredAudio: PreferredAudio.hindi,
      );
      final exactHttp = ResolvedStream(
        id: '1',
        providerName: 'Movy',
        title: 'Show S01E03 Hindi 1080p',
        url: 'https://cdn.example.com/s01e03.m3u8',
        quality: StreamQuality.fhd1080p,
        format: StreamFormat.hls,
      );
      final wrongEpTorrent = ResolvedStream(
        id: '2',
        providerName: 'Pipe',
        title: 'Show S01E09 4K',
        infoHash: '43e3691dc6f4172841e32b25b349e2b7a980b9c5',
        quality: StreamQuality.uhd4k,
        format: StreamFormat.torrent,
      );
      final ranked = StreamManager.rankAndDeduplicate(
        [wrongEpTorrent, exactHttp],
        settings,
        season: 1,
        episode: 3,
      );
      expect(ranked.first.id, '1');
    });
  });
}
