import 'dart:convert';
import 'dart:ui';
import 'package:flutter/material.dart';
import 'package:google_fonts/google_fonts.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:url_launcher/url_launcher.dart';
import 'data.dart';
import 'player.dart';
import 'downloads.dart';
import 'native.dart';

const ink = Color(0xFF08080A), card = Color(0xFF17171C), gold = Color(0xFFE6C27A);
late SharedPreferences prefs;
final library = ValueNotifier<List<J>>([]);
final addons = ValueNotifier<List<String>>([]);

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  prefs = await SharedPreferences.getInstance();
  library.value = [for (final s in prefs.getStringList('library') ?? []) jsonDecode(s) as J];
  addons.value = prefs.getStringList('addons') ?? [];
  runApp(MaterialApp(
    title: 'Stremio Client',
    debugShowCheckedModeBanner: false,
    theme: ThemeData(
      brightness: Brightness.dark,
      scaffoldBackgroundColor: ink,
      textTheme: GoogleFonts.manropeTextTheme(ThemeData.dark().textTheme),
      appBarTheme: const AppBarTheme(backgroundColor: Colors.transparent, scrolledUnderElevation: 0),
      filledButtonTheme: FilledButtonThemeData(style: FilledButton.styleFrom(
          minimumSize: const Size.fromHeight(54), shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)))),
      colorScheme: const ColorScheme.dark(primary: gold, onPrimary: ink, surface: ink),
    ),
    home: const Shell(),
  ));
}

void open(BuildContext c, Widget page) => Navigator.push(c, MaterialPageRoute(builder: (_) => page));

Widget art(String? url, {double? w, double? h}) {
  final empty = Container(width: w, height: h,
      decoration: const BoxDecoration(gradient: LinearGradient(colors: [card, Color(0xFF222229)])),
      child: const Icon(Icons.movie_outlined, color: Colors.white24));
  if (url == null) return empty;
  return Image.network(url, width: w, height: h, fit: BoxFit.cover,
      frameBuilder: (_, child, frame, sync) => sync ? child : AnimatedSwitcher(
          duration: const Duration(milliseconds: 450), child: frame == null ? empty : child),
      errorBuilder: (_, __, ___) => empty);
}

Widget heading(String t) => Padding(
    padding: const EdgeInsets.fromLTRB(20, 30, 20, 14),
    child: Row(children: [
      Container(width: 3, height: 20, margin: const EdgeInsets.only(right: 10), color: gold),
      Expanded(child: Text(t, style: const TextStyle(fontSize: 19, fontWeight: FontWeight.w800, letterSpacing: -0.4))),
    ]));

class Load<T> extends StatefulWidget {
  const Load(this.task, this.builder, {super.key});
  final Future<T> Function() task;
  final Widget Function(T) builder;
  @override
  State<Load<T>> createState() => _LoadState<T>();
}

class _LoadState<T> extends State<Load<T>> {
  late Future<T> f = widget.task();
  @override
  Widget build(BuildContext context) => FutureBuilder<T>(
      future: f,
      builder: (_, s) {
        if (s.connectionState != ConnectionState.done) {
          return const Center(child: Padding(padding: EdgeInsets.all(32), child: CircularProgressIndicator()));
        }
        if (s.hasError) {
          return Center(child: TextButton.icon(
              onPressed: () => setState(() { f = widget.task(); }),
              icon: const Icon(Icons.refresh), label: const Text('Load nahi hua, retry karein')));
        }
        return widget.builder(s.data as T);
      });
}

class Shell extends StatefulWidget {
  const Shell({super.key});
  @override
  State<Shell> createState() => _ShellState();
}

class _ShellState extends State<Shell> {
  int tab = 0;
  static const icons = [Icons.home_rounded, Icons.search_rounded, Icons.bookmark_rounded, Icons.extension_rounded];
  @override
  Widget build(BuildContext context) => Scaffold(
        extendBody: true,
        body: SafeArea(bottom: false, child: IndexedStack(index: tab, children: const [Home(), Search(), Library(), Addons()])),
        bottomNavigationBar: SafeArea(
          child: Padding(
            padding: const EdgeInsets.fromLTRB(16, 0, 16, 10),
            child: ClipRRect(
              borderRadius: BorderRadius.circular(28),
              child: BackdropFilter(
                filter: ImageFilter.blur(sigmaX: 24, sigmaY: 24),
                child: NavigationBar(
                  height: 68,
                  backgroundColor: card.withValues(alpha: 0.72),
                  indicatorColor: gold.withValues(alpha: 0.18),
                  selectedIndex: tab,
                  onDestinationSelected: (i) => setState(() => tab = i),
                  destinations: [
                    for (var i = 0; i < icons.length; i++)
                      NavigationDestination(icon: Icon(icons[i], color: tab == i ? gold : Colors.white54),
                          label: const ['Home', 'Search', 'Library', 'Addons'][i]),
                  ],
                ),
              ),
            ),
          ),
        ),
      );
}

class Home extends StatelessWidget {
  const Home({super.key});
  static const rows = [
    ('movie', 'hindi', 'Hindi Movies'), ('series', 'hindi', 'Hindi Series'), ('movie', 'south', 'South Indian'),
    ('series', 'trending', 'Trending Series'), ('movie', 'popular', 'Popular Movies'), ('movie', 'top_rated', 'Top Rated'),
  ];
  @override
  Widget build(BuildContext context) => ValueListenableBuilder<List<String>>(
      valueListenable: addons,
      builder: (context, installed, _) => ListView(children: [
        Padding(padding: const EdgeInsets.fromLTRB(20, 14, 20, 16), child: Text('STREMIO',
            style: GoogleFonts.playfairDisplay(fontSize: 26, color: gold, letterSpacing: 6, fontWeight: FontWeight.w700))),
        SizedBox(height: 500, child: Load<List<J>>(() => catalog('movie', 'trending'), (items) => Carousel(items.take(8).toList()))),
        for (final r in rows) ...[
          heading(r.$3),
          SizedBox(height: 232, child: Load<List<J>>(() => catalog(r.$1, r.$2), (items) => ListView.separated(
                scrollDirection: Axis.horizontal,
                padding: const EdgeInsets.symmetric(horizontal: 20),
                itemCount: items.length,
                separatorBuilder: (_, __) => const SizedBox(width: 12),
                itemBuilder: (c, i) => SizedBox(width: 132, child: Poster(items[i]))))),
        ],
        Load<List<J>>(key: ValueKey(installed.join()), () => addonRows(installed), (cats) => Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              for (final cat in cats) ...[
                heading('${cat['name'] ?? cat['id']} · ${cat['addon']}'),
                SizedBox(height: 232, child: Load<List<J>>(() => addonCatalog(cat), (items) => ListView.builder(
                    scrollDirection: Axis.horizontal,
                    padding: const EdgeInsets.symmetric(horizontal: 20),
                    itemCount: items.length,
                    itemBuilder: (c, i) => Container(width: 132, margin: const EdgeInsets.only(right: 12), child: Poster(items[i]))))),
              ]
            ])),
      ]));
}

class Carousel extends StatefulWidget {
  const Carousel(this.items, {super.key});
  final List<J> items;
  @override
  State<Carousel> createState() => _CarouselState();
}

class _CarouselState extends State<Carousel> {
  final pages = PageController(viewportFraction: 0.84);
  int now = 0;
  @override
  Widget build(BuildContext context) => Column(children: [
        Expanded(child: PageView.builder(
          controller: pages,
          onPageChanged: (i) => setState(() => now = i),
          itemCount: widget.items.length,
          itemBuilder: (c, i) {
            final item = widget.items[i];
            return AnimatedScale(
              scale: i == now ? 1 : 0.92,
              duration: const Duration(milliseconds: 300),
              child: GestureDetector(
                onTap: () => open(c, Detail(item)),
                child: Container(
                  margin: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
                  clipBehavior: Clip.antiAlias,
                  decoration: BoxDecoration(
                      borderRadius: BorderRadius.circular(28),
                      border: Border.all(color: Colors.white12),
                      boxShadow: const [BoxShadow(color: Colors.black87, blurRadius: 24, offset: Offset(0, 12))]),
                  child: Stack(fit: StackFit.expand, children: [
                    art(item['poster']),
                    const DecoratedBox(decoration: BoxDecoration(gradient: LinearGradient(
                        begin: Alignment.center, end: Alignment.bottomCenter, colors: [Colors.transparent, Color(0xF2000000)]))),
                    Positioned(left: 22, right: 22, bottom: 22, child: Column(children: [
                      Text(item['name'], maxLines: 2, textAlign: TextAlign.center,
                          style: GoogleFonts.playfairDisplay(fontSize: 30, fontWeight: FontWeight.w700, height: 1.1)),
                      const SizedBox(height: 8),
                      Text('★ ${item['imdbRating']}   •   ${item['releaseInfo']}', style: const TextStyle(color: gold, fontWeight: FontWeight.w700)),
                    ])),
                  ]),
                ),
              ),
            );
          },
        )),
        const SizedBox(height: 10),
        Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          for (var i = 0; i < widget.items.length; i++)
            AnimatedContainer(duration: const Duration(milliseconds: 250), width: i == now ? 22 : 6, height: 6,
                margin: const EdgeInsets.symmetric(horizontal: 3),
                decoration: BoxDecoration(color: i == now ? gold : Colors.white24, borderRadius: BorderRadius.circular(3))),
        ]),
      ]);
}

class Poster extends StatelessWidget {
  const Poster(this.item, {super.key});
  final J item;
  @override
  Widget build(BuildContext context) => GestureDetector(
        onTap: () => open(context, Detail(item)),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Expanded(child: ClipRRect(borderRadius: BorderRadius.circular(16), child: art(item['poster'], w: double.infinity, h: double.infinity))),
          const SizedBox(height: 8),
          Text('${item['name']}', maxLines: 1, overflow: TextOverflow.ellipsis, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w700)),
          Text('★ ${item['imdbRating'] ?? '-'}', style: const TextStyle(fontSize: 11, color: gold)),
        ]),
      );
}

Widget grid(List<J> items) => GridView.builder(
    padding: const EdgeInsets.fromLTRB(20, 20, 20, 110),
    gridDelegate: const SliverGridDelegateWithMaxCrossAxisExtent(
        maxCrossAxisExtent: 180, childAspectRatio: 0.57, crossAxisSpacing: 12, mainAxisSpacing: 12),
    itemCount: items.length,
    itemBuilder: (_, i) => Poster(items[i]));

class Search extends StatefulWidget {
  const Search({super.key});
  @override
  State<Search> createState() => _SearchState();
}

class _SearchState extends State<Search> {
  String q = '';
  @override
  Widget build(BuildContext context) => Column(children: [
        Padding(padding: const EdgeInsets.all(20), child: TextField(
          textInputAction: TextInputAction.search,
          onSubmitted: (v) => setState(() => q = v.trim()),
          decoration: InputDecoration(hintText: 'Movie ya series…', prefixIcon: const Icon(Icons.search), filled: true,
              fillColor: card, border: OutlineInputBorder(borderRadius: BorderRadius.circular(30), borderSide: BorderSide.none)),
        )),
        Expanded(child: q.isEmpty
            ? const Center(child: Text('Naam likhkar search dabayein'))
            : Load<List<J>>(key: ValueKey(q), () => searchAll(addons.value, q), grid)),
      ]);
}

class Library extends StatelessWidget {
  const Library({super.key});
  @override
  Widget build(BuildContext context) => ValueListenableBuilder<List<J>>(
      valueListenable: library,
      builder: (_, items, __) => Column(children: [
            TextButton.icon(onPressed: () => open(context, const Downloads()), icon: const Icon(Icons.download_done), label: const Text('Downloads')),
            Expanded(child: items.isEmpty ? const Center(child: Text('Abhi kuch save nahi hai')) : grid(items)),
          ]));
}

void saveAddons(List<String> v) {
  addons.value = v;
  prefs.setStringList('addons', v);
}

class Addons extends StatefulWidget {
  const Addons({super.key});
  @override
  State<Addons> createState() => _AddonsState();
}

class _AddonsState extends State<Addons> {
  final input = TextEditingController();
  Future<void> add() async {
    final messenger = ScaffoldMessenger.of(context);
    try {
      final r = await native.invokeMapMethod('import', {'url': input.text.trim()});
      final added = jsonDecode(r!['repos']) as List;
      final old = (jsonDecode(prefs.getString('repos') ?? '[]') as List)
          .where((x) => !added.any((y) => y['repoUrl'] == x['repoUrl']));
      await prefs.setString('repos', jsonEncode([...old, ...added]));
      saveAddons({...addons.value, for (final u in r['addons']) addonBase(u)}.toList());
      if (mounted) setState(() {});
      input.clear();
    } catch (_) {
      messenger.showSnackBar(const SnackBar(content: Text('Manifest load nahi hua, URL check karein')));
    }
  }

  List repos() => jsonDecode(prefs.getString('repos') ?? '[]');
  Future<void> saveRepos(List r) async {
    await prefs.setString('repos', jsonEncode(r));
    if (mounted) setState(() {});
  }

  void removeRepo(String url) => saveRepos(repos()..removeWhere((r) => r['repoUrl'] == url));
  void togglePlugin(String repo, String plugin, bool on) {
    final all = repos();
    for (final r in all) {
      for (final p in r['plugins'] ?? []) {
        if (r['repoUrl'] == repo && p['url'] == plugin) p['enabled'] = on;
      }
    }
    saveRepos(all);
  }

  @override
  Widget build(BuildContext context) => ValueListenableBuilder<List<String>>(
      valueListenable: addons,
      builder: (_, list, __) => ListView(padding: const EdgeInsets.all(20), children: [
            const Text('Addons', style: TextStyle(fontSize: 28, fontWeight: FontWeight.w900)),
            const SizedBox(height: 16),
            TextField(controller: input, decoration: const InputDecoration(labelText: 'Addon ya plugin repo URL')),
            const SizedBox(height: 12),
            FilledButton(onPressed: add, child: const Text('Addon add karein')),
            for (final r in jsonDecode(prefs.getString('repos') ?? '[]'))
              ExpansionTile(title: Text('${r['name']}'), children: [
                for (final p in r['plugins'] ?? [])
                  if (p['isJsScraper'] == true)
                    SwitchListTile(title: Text('${p['name']}'), value: p['enabled'] ?? true, onChanged: (v) => togglePlugin(r['repoUrl'], p['url'], v)),
                TextButton(onPressed: () => removeRepo(r['repoUrl']), child: const Text('Repo hatayein')),
              ]),
            for (final a in list)
              ListTile(title: Text(Uri.parse(a).host), trailing: IconButton(
                  icon: const Icon(Icons.delete_outline),
                  onPressed: () => saveAddons([...list]..remove(a)))),
          ]));
}

class Detail extends StatelessWidget {
  const Detail(this.item, {super.key});
  final J item;
  void toggle() {
    final had = library.value.any((x) => x['id'] == item['id']);
    library.value = had ? library.value.where((x) => x['id'] != item['id']).toList() : [item, ...library.value];
    prefs.setStringList('library', library.value.map(jsonEncode).toList());
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        extendBodyBehindAppBar: true,
        appBar: AppBar(actions: [
          ValueListenableBuilder<List<J>>(valueListenable: library, builder: (_, l, __) => IconButton(
              onPressed: toggle,
              icon: Icon(l.any((x) => x['id'] == item['id']) ? Icons.bookmark : Icons.bookmark_border, color: gold))),
        ]),
        body: Load<J>(() => details(item), (d) => ListView(children: [
              SizedBox(height: 400, child: Stack(fit: StackFit.expand, children: [
                art(d['background'] ?? d['poster']),
                const DecoratedBox(decoration: BoxDecoration(gradient: LinearGradient(
                    begin: Alignment.topCenter, end: Alignment.bottomCenter, stops: [0, 0.45, 1], colors: [Colors.black54, Colors.transparent, ink]))),
                Positioned(left: 20, right: 20, bottom: 12, child: Text(d['name'],
                    style: GoogleFonts.playfairDisplay(fontSize: 36, height: 1.1, fontWeight: FontWeight.w700))),
              ])),
              Padding(padding: const EdgeInsets.symmetric(horizontal: 20), child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text('${d['releaseInfo']}  •  ★ ${d['imdbRating']}  •  ${d['genres'].join(', ')}', style: const TextStyle(color: gold)),
                const SizedBox(height: 12),
                Text(d['description'] ?? '', style: const TextStyle(height: 1.5)),
                const SizedBox(height: 12),
                Text(d['cast'].join(' · '), style: const TextStyle(color: Colors.white54)),
                const SizedBox(height: 20),
                if (item['type'] == 'movie')
                  FilledButton.icon(onPressed: () => showStreams(context, 'movie', d['streamId'], d['name'], int.tryParse('${d['tv']}')),
                      icon: const Icon(Icons.play_arrow), label: const Text('Play'))
                else
                  Episodes(d),
                const SizedBox(height: 30),
              ])),
            ])),
      );
}

class Episodes extends StatefulWidget {
  const Episodes(this.d, {super.key});
  final J d;
  @override
  State<Episodes> createState() => _EpisodesState();
}

class _EpisodesState extends State<Episodes> {
  late int? season = (widget.d['seasons'] as List).isEmpty ? null : widget.d['seasons'][0];
  @override
  Widget build(BuildContext context) => season == null
      ? const Text('Episodes available nahi hain')
      : Column(children: [
          SizedBox(height: 48, child: ListView(scrollDirection: Axis.horizontal, children: [
            for (final s in widget.d['seasons'])
              Padding(padding: const EdgeInsets.only(right: 8), child: ChoiceChip(
                  label: Text('Season $s'), selected: s == season, onSelected: (_) => setState(() => season = s))),
          ])),
          Load<List<J>>(key: ValueKey(season), () => episodes(widget.d, season!), (list) => Column(children: [
                for (final e in list)
                  ListTile(
                    contentPadding: EdgeInsets.zero,
                    leading: art(e['thumb'], w: 96, h: 54),
                    title: Text('${e['n']}. ${e['title']}'),
                    onTap: () => showStreams(context, 'series', e['id'], e['title'], int.tryParse('${widget.d['tv']}')),
                  ),
              ])),
        ]);
}

void showStreams(BuildContext context, String type, String id, String title, int? tmdbId) {
  final repos = prefs.getString('repos') ?? '[]';
  showModalBottomSheet(
    context: context,
    backgroundColor: card,
    builder: (sheet) => addons.value.isEmpty && repos == '[]'
        ? const Padding(padding: EdgeInsets.all(32), child: Text('Pehle Addons tab mein stream addon add karein'))
        : Load<List<J>>(() async {
            final found = await Future.wait([
              streams(addons.value, type, id),
              if (tmdbId != null && repos != '[]') scrape(repos, tmdbId, type, id),
            ]);
            return found.expand((x) => x).toList();
          }, (list) => list.isEmpty
            ? const Center(child: Text('Koi stream nahi mila'))
            : ListView(children: [
                for (final s in list)
                  ListTile(
                    leading: Icon(s['url'] != null ? Icons.play_circle : Icons.open_in_new, color: gold),
                    title: Text('${s['name'] ?? s['addon']}'),
                    subtitle: Text('${s['title'] ?? s['description'] ?? ''}', maxLines: 3),
                    trailing: s['url'] == null && s['infoHash'] != null
                        ? IconButton(icon: const Icon(Icons.download), onPressed: () {
                            native.invokeMethod('download', {'magnet': magnet(s), 'idx': s['fileIdx']});
                            Navigator.pop(sheet);
                            open(context, const Downloads());
                          })
                        : s['url'] == null || '${s['url']}'.contains('.m3u8')
                        ? null
                        : IconButton(icon: const Icon(Icons.download), onPressed: () {
                            download(s['url'], title, Map<String, String>.from(s['behaviorHints']?['proxyHeaders']?['request'] ?? {}));
                            Navigator.pop(sheet);
                            open(context, const Downloads());
                          }),
                    onTap: () async {
                      if (s['url'] == null && s['infoHash'] != null) {
                        open(context, TorrentPage(s, title));
                        return;
                      }
                      if (s['url'] != null) {
                        final h = s['behaviorHints']?['proxyHeaders']?['request'];
                        open(context, Player(s['url'], title, Map<String, String>.from(h ?? {})));
                        return;
                      }
                      final link = s['externalUrl'] ?? (s['infoHash'] == null ? null : 'magnet:?xt=urn:btih:${s['infoHash']}');
                      final messenger = ScaffoldMessenger.of(context);
                      var ok = false;
                      try {
                        ok = link != null && await launchUrl(Uri.parse(link), mode: LaunchMode.externalApplication);
                      } catch (_) {}
                      if (!ok) {
                        Navigator.pop(sheet);
                        messenger.showSnackBar(const SnackBar(content: Text('Is link ko kholne wala app nahi mila')));
                      }
                    },
                  ),
              ])),
  );
}
