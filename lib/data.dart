import 'dart:convert';
import 'package:http/http.dart' as http;

typedef J = Map<String, dynamic>;
const tmdb = 'https://tmdb.builtin';

Future<J> getJson(String url, [int seconds = 25]) async {
  final r = await http.get(Uri.parse(url)).timeout(Duration(seconds: seconds));
  if (r.statusCode != 200) throw Exception('HTTP ${r.statusCode}');
  return jsonDecode(utf8.decode(r.bodyBytes)) as J;
}

const _sealed = [71,66,70,25,28,72,28,30,73,22,30,23,20,70,29,26,72,26,21,72,72,28,17,71,69,29,79,26,31,25,31,29];
Future<J> _tmdb(String path) async {
  final key = String.fromCharCodes([for (var i = 0; i < _sealed.length; i++) _sealed[i] ^ (37 + i % 11)]);
  final q = '${path.contains('?') ? '&' : '?'}api_key=$key';
  try {
    return await getJson('https://api.tmdb.org/3/$path$q', 10);
  } catch (_) {
    return getJson('https://api.themoviedb.org/3/$path$q', 10);
  }
}

String? _img(dynamic p, [String size = 'w500']) =>
    p == null || p == '' ? null : 'https://wsrv.nl/?url=image.tmdb.org/t/p/$size$p';

J _meta(dynamic m, String type) {
  final date = '${m['release_date'] ?? m['first_air_date'] ?? ''}';
  return {
    'id': 'tmdb:${m['id']}', 'type': type, 'name': m['title'] ?? m['name'] ?? '',
    'poster': _img(m['poster_path']), 'background': _img(m['backdrop_path'], 'w1280'),
    'description': m['overview'], 'releaseInfo': date.length >= 4 ? date.substring(0, 4) : '',
    'imdbRating': ((m['vote_average'] ?? 0) as num).toStringAsFixed(1),
  };
}

Future<List<J>> catalog(String type, String id, [String? query]) async {
  final kind = type == 'series' ? 'tv' : 'movie';
  final discover = 'discover/$kind?sort_by=popularity.desc';
  final path = query != null
      ? 'search/$kind?query=${Uri.encodeQueryComponent(query)}'
      : switch (id) {
          'trending' => 'trending/$kind/week',
          'hindi' => '$discover&with_original_language=hi',
          'south' => '$discover&with_original_language=ta%7Cte%7Cml%7Ckn',
          _ => '$kind/$id',
        };
  return [for (final m in (await _tmdb(path))['results']) _meta(m, type)];
}

Future<J> details(J item) async {
  final type = item['type'] as String;
  final id = item['id'] as String;
  if (!id.startsWith('tmdb:') && !id.startsWith('tt')) {
    final meta = (await getJson('${item['base']}/meta/$type/${Uri.encodeComponent(id)}.json'))['meta'] as J;
    final videos = meta['videos'] as List? ?? [];
    return {
      ...item, ...meta, 'streamId': id, 'genres': meta['genres'] ?? [], 'cast': meta['cast'] ?? [],
      'releaseInfo': meta['releaseInfo'] ?? '', 'imdbRating': meta['imdbRating'] ?? '-', 'videos': videos,
      'seasons': {for (final v in videos) v['season'] ?? 1}.toList()..sort(),
    };
  }
  final kind = type == 'series' ? 'tv' : 'movie';
  final String n;
  if (id.startsWith('tt')) {
    final found = (await _tmdb('find/$id?external_source=imdb_id'))['${kind}_results'] as List;
    if (found.isEmpty) throw Exception('Not found');
    n = '${found.first['id']}';
  } else {
    n = id.split(':')[1];
  }
  final d = await _tmdb('$kind/$n?append_to_response=credits,external_ids');
  final imdb = d['external_ids']?['imdb_id'];
  final base = imdb ?? 'tmdb:$n';
  return {
    ..._meta(d, type),
    'id': item['id'], 'streamId': base,
    'genres': [for (final g in d['genres'] ?? []) g['name']],
    'cast': [for (final c in (d['credits']?['cast'] ?? []).take(8)) c['name']],
    'seasons': [for (final s in d['seasons'] ?? []) if (s['season_number'] > 0) s['season_number']],
    'tv': n,
  };
}

Future<List<J>> episodes(J d, int season) async {
  if (d['videos'] != null) {
    return [
      for (final v in d['videos'])
        if ((v['season'] ?? 1) == season)
          {'id': v['id'], 'n': v['episode'] ?? '', 'title': v['title'] ?? v['name'] ?? 'Episode', 'thumb': v['thumbnail']}
    ];
  }
  final r = await _tmdb('tv/${d['tv']}/season/$season');
  return [
    for (final e in r['episodes'])
      {'id': '${d['streamId']}:$season:${e['episode_number']}', 'n': e['episode_number'], 'title': e['name'], 'thumb': _img(e['still_path'], 'w300')}
  ];
}

String addonBase(String raw) {
  var u = raw.trim().replaceFirst('stremio://', 'https://');
  if (!u.startsWith('http')) u = 'https://$u';
  return u.split('/manifest.json').first.replaceAll(RegExp(r'/+$'), '');
}

Future<List<J>> streams(List<String> addons, String type, String id) async {
  final safe = Uri.encodeComponent(id).replaceAll('%3A', ':');
  final lists = await Future.wait(addons.map((a) async {
    try {
      final r = await getJson('$a/stream/$type/$safe.json', 60);
      return [for (final s in r['streams'] ?? []) {...(s as J), 'addon': Uri.parse(a).host}];
    } catch (_) {
      return <J>[];
    }
  }));
  return lists.expand((x) => x).toList();
}

Future<List<J>> addonRows(List<String> addons) async {
  final rows = await Future.wait(addons.map((base) async {
    try {
      final m = await getJson('$base/manifest.json');
      return [for (final c in m['catalogs'] ?? []) {...(c as J), 'base': base, 'addon': m['name']}];
    } catch (_) {
      return <J>[];
    }
  }));
  return rows.expand((x) => x).toList();
}

bool _searchable(J c) =>
    (c['extra'] as List? ?? []).any((e) => e['name'] == 'search') || (c['extraSupported'] as List? ?? []).contains('search');

Future<List<J>> addonCatalog(J c, [String? query]) async {
  var extra = '';
  if (query != null) {
    extra = '/search=${Uri.encodeComponent(query)}';
  } else {
    for (final e in c['extra'] as List? ?? []) {
      if (e['isRequired'] == true && (e['options'] as List? ?? []).isNotEmpty) {
        extra = '/${e['name']}=${Uri.encodeComponent('${e['options'][0]}')}';
      }
    }
  }
  final r = await getJson('${c['base']}/catalog/${c['type']}/${Uri.encodeComponent(c['id'])}$extra.json');
  return [for (final x in r['metas'] ?? []) {...(x as J), 'base': c['base']}];
}

Future<List<J>> searchAll(List<String> addons, String q) async {
  final rows = await addonRows(addons);
  final lists = await Future.wait([
    catalog('movie', '', q),
    catalog('series', '', q),
    for (final c in rows.where(_searchable)) addonCatalog(c, q),
  ].map((f) => f.catchError((_) => <J>[])));
  return lists.expand((x) => x).toList();
}
