class MediaItem {
  const MediaItem({
    required this.id,
    required this.title,
    required this.year,
    required this.runtimeMin,
    required this.rating,
    required this.genres,
    required this.overview,
    required this.posterUrl,
    required this.backdropUrl,
    required this.downloadUrl,
    required this.fileSizeBytes,
    required this.license,
    required this.source,
    this.quality = '1080p HD',
    this.language = 'English',
  });

  final String id;
  final String title;
  final int year;
  final int runtimeMin;
  final String rating;
  final List<String> genres;
  final String overview;
  final String posterUrl;
  final String backdropUrl;
  final String downloadUrl;
  final int fileSizeBytes;
  final String license;
  final String source;
  final String quality;
  final String language;

  String get ext {
    final uri = Uri.tryParse(downloadUrl);
    final path = uri?.path ?? downloadUrl;
    final dot = path.lastIndexOf('.');
    if (dot != -1 && dot < path.length - 1) {
      final candidate = path.substring(dot + 1).toLowerCase();
      if (['mp4', 'mkv', 'mov', 'webm', 'avi'].contains(candidate)) {
        return candidate;
      }
    }
    return 'mp4';
  }

  Map<String, dynamic> toJson() => {
        'id': id,
        'title': title,
        'year': year,
        'runtimeMin': runtimeMin,
        'rating': rating,
        'genres': genres,
        'overview': overview,
        'posterUrl': posterUrl,
        'backdropUrl': backdropUrl,
        'downloadUrl': downloadUrl,
        'fileSizeBytes': fileSizeBytes,
        'license': license,
        'source': source,
        'quality': quality,
        'language': language,
      };

  factory MediaItem.fromJson(Map<String, dynamic> j) => MediaItem(
        id: j['id'] as String? ?? '',
        title: j['title'] as String? ?? 'Untitled Movie',
        year: (j['year'] as num?)?.toInt() ?? 2024,
        runtimeMin: (j['runtimeMin'] as num?)?.toInt() ?? 90,
        rating: j['rating'] as String? ?? 'PG-13',
        genres: List<String>.from(j['genres'] as List? ?? ['Movie']),
        overview: j['overview'] as String? ?? '',
        posterUrl: j['posterUrl'] as String? ?? '',
        backdropUrl: j['backdropUrl'] as String? ?? '',
        downloadUrl: j['downloadUrl'] as String? ?? '',
        fileSizeBytes: (j['fileSizeBytes'] as num?)?.toInt() ?? 0,
        license: j['license'] as String? ?? 'Open License',
        source: j['source'] as String? ?? 'Archive',
        quality: j['quality'] as String? ?? '1080p HD',
        language: j['language'] as String? ?? 'English',
      );
}
