import '../models/media_item.dart';

abstract class MediaProvider {
  Future<List<MediaItem>> fetchAll();
}

class CuratedMediaProvider implements MediaProvider {
  static const _wm = 'https://upload.wikimedia.org/wikipedia/commons';

  @override
  Future<List<MediaItem>> fetchAll() async => const [
        MediaItem(
          id: 'big-buck-bunny-1080p',
          title: 'Big Buck Bunny',
          year: 2008,
          runtimeMin: 10,
          rating: 'PG',
          genres: ['Animation', 'Comedy', 'Adventure'],
          overview:
              'A gentle giant rabbit with a heart bigger than himself stands up to three relentless forest bullies in this landmark Blender Foundation feature.',
          posterUrl: '$_wm/c/c5/Big_buck_bunny_poster_big.jpg',
          backdropUrl: '$_wm/c/c5/Big_buck_bunny_poster_big.jpg',
          downloadUrl:
              'https://download.blender.org/demo/movies/BBB/bbb_sunflower_1080p_30fps_normal.mp4',
          fileSizeBytes: 355856562,
          license: 'CC BY 3.0',
          source: 'Blender Foundation',
          quality: '1080p Full HD',
          language: 'English',
        ),
        MediaItem(
          id: 'sintel-720p',
          title: 'Sintel',
          year: 2010,
          runtimeMin: 15,
          rating: 'PG-13',
          genres: ['Fantasy', 'Drama', 'Adventure'],
          overview:
              'A young woman embarks on a perilous journey across desolate lands in search of a baby dragon she rescued and befriended.',
          posterUrl: '$_wm/8/8f/Sintel_poster.jpg',
          backdropUrl: '$_wm/8/8f/Sintel_poster.jpg',
          downloadUrl:
              'https://download.blender.org/durian/movies/Sintel.2010.720p.mkv',
          fileSizeBytes: 215000000,
          license: 'CC BY 3.0',
          source: 'Blender Foundation',
          quality: '720p HD',
          language: 'English',
        ),
        MediaItem(
          id: 'tears-of-steel-720p',
          title: 'Tears of Steel',
          year: 2012,
          runtimeMin: 12,
          rating: 'PG-13',
          genres: ['Sci-Fi', 'Action', 'Drama'],
          overview:
              'In a futuristic dystopian Amsterdam, a small team of scientists and warriors fight to save humanity from destructive robots.',
          posterUrl: '$_wm/7/70/Tears_of_Steel_poster.jpg',
          backdropUrl: '$_wm/7/70/Tears_of_Steel_poster.jpg',
          downloadUrl:
              'https://download.blender.org/demo/movies/ToS/tears_of_steel_720p.mov',
          fileSizeBytes: 260000000,
          license: 'CC BY 3.0',
          source: 'Blender Foundation',
          quality: '720p HD',
          language: 'English',
        ),
        MediaItem(
          id: 'night-of-the-living-dead',
          title: 'Night of the Living Dead',
          year: 1968,
          runtimeMin: 96,
          rating: 'R',
          genres: ['Horror', 'Classic', 'Thriller'],
          overview:
              'Seven strangers are trapped inside a rural Pennsylvania farmhouse while a mysterious radiation causes the dead to return to life.',
          posterUrl: '$_wm/2/26/Night_of_the_Living_Dead_%281968%29_theatrical_poster.jpg',
          backdropUrl: '$_wm/2/26/Night_of_the_Living_Dead_%281968%29_theatrical_poster.jpg',
          downloadUrl:
              'https://archive.org/download/night_of_the_living_dead/night_of_the_living_dead_512kb.mp4',
          fileSizeBytes: 382000000,
          license: 'Public Domain',
          source: 'Internet Archive',
          quality: '480p Classic',
          language: 'English',
        ),
        MediaItem(
          id: 'charade-1963',
          title: 'Charade',
          year: 1963,
          runtimeMin: 113,
          rating: 'PG',
          genres: ['Thriller', 'Mystery', 'Classic'],
          overview:
              'Romance and suspense ensue in Paris as a woman is pursued by several men who want a fortune her murdered husband had stolen.',
          posterUrl: '$_wm/3/3c/Charade_%281963_film_poster%29.jpg',
          backdropUrl: '$_wm/3/3c/Charade_%281963_film_poster%29.jpg',
          downloadUrl:
              'https://archive.org/download/Charade1963/Charade1963_512kb.mp4',
          fileSizeBytes: 495000000,
          license: 'Public Domain',
          source: 'Internet Archive',
          quality: '480p Classic',
          language: 'English',
        ),
        MediaItem(
          id: 'his-girl-friday',
          title: 'His Girl Friday',
          year: 1940,
          runtimeMin: 92,
          rating: 'PG',
          genres: ['Comedy', 'Drama', 'Classic'],
          overview:
              'A newspaper editor uses every trick in the book to keep his ace reporter ex-wife from remarrying and leaving the newsroom.',
          posterUrl: '$_wm/b/b7/His_Girl_Friday_poster.jpg',
          backdropUrl: '$_wm/b/b7/His_Girl_Friday_poster.jpg',
          downloadUrl:
              'https://archive.org/download/His_Girl_Friday_1940/His_Girl_Friday_1940_512kb.mp4',
          fileSizeBytes: 410000000,
          license: 'Public Domain',
          source: 'Internet Archive',
          quality: '480p Classic',
          language: 'English',
        ),
      ];
}

class MediaService {
  MediaService._(this._provider);
  static MediaService instance = MediaService._(CuratedMediaProvider());

  static void useProvider(MediaProvider p) => instance = MediaService._(p);

  final MediaProvider _provider;
  List<MediaItem>? _cache;

  static const genres = [
    'Action',
    'Animation',
    'Comedy',
    'Drama',
    'Sci-Fi',
    'Horror',
    'Fantasy',
    'Thriller',
    'Classic',
  ];

  Future<List<MediaItem>> all() async => _cache ??= await _provider.fetchAll();

  Future<MediaItem?> byId(String id) async {
    final list = await all();
    for (final m in list) {
      if (m.id == id) return m;
    }
    return null;
  }

  Future<Map<String, List<MediaItem>>> home() async {
    final list = await all();
    return {
      'Trending Movies': list,
      'Popular Downloads': list.reversed.toList(),
      'Blender Open Cinema': list.where((m) => m.source == 'Blender Foundation').toList(),
      'Classic Cinema Archive': list.where((m) => m.license == 'Public Domain').toList(),
    };
  }

  Future<List<MediaItem>> featured() async => (await all()).take(3).toList();

  Future<List<MediaItem>> topSearches() async => (await all()).take(6).toList();

  Future<List<MediaItem>> search(String q, {String? genre}) async {
    final query = q.trim().toLowerCase();
    return (await all()).where((m) {
      final okQ = query.isEmpty ||
          m.title.toLowerCase().contains(query) ||
          m.genres.any((g) => g.toLowerCase().contains(query));
      final okG = genre == null || m.genres.contains(genre);
      return okQ && okG;
    }).toList();
  }
}
