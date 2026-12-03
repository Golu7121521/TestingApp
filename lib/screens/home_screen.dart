import 'package:flutter/material.dart';
import '../main.dart';
import '../models/media_item.dart';
import '../services/media_service.dart';
import '../services/watchlist_service.dart';
import '../theme.dart';
import '../widgets/common.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  Map<String, List<MediaItem>> _sections = {};
  MediaItem? _hero;
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    final sections = await MediaService.instance.home();
    final featured = await MediaService.instance.featured();
    if (mounted) {
      setState(() {
        _sections = sections;
        _hero = featured.isNotEmpty ? featured.first : null;
        _loading = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    if (_loading) {
      return const Scaffold(
        body: Center(child: CircularProgressIndicator(color: kAccent)),
      );
    }

    return Scaffold(
      extendBodyBehindAppBar: true,
      appBar: AppBar(
        backgroundColor: Colors.black54,
        title: const Row(
          children: [
            Icon(Icons.local_movies_rounded, color: kAccent, size: 26),
            SizedBox(width: 8),
            Text(
              'CINEFLIX',
              style: TextStyle(color: kAccent, fontWeight: FontWeight.w900, letterSpacing: 1.2, fontSize: 22),
            ),
          ],
        ),
        actions: [
          IconButton(
            icon: const Icon(Icons.search_rounded, color: Colors.white),
            onPressed: () => RootNav.index.value = 1,
          ),
        ],
      ),
      body: RefreshIndicator(
        color: kAccent,
        onRefresh: _load,
        child: ListView(
          padding: const EdgeInsets.only(bottom: 24),
          children: [
            if (_hero != null) _HeroBanner(item: _hero!),
            for (final entry in _sections.entries)
              MovieRow(title: entry.key, items: entry.value),
          ],
        ),
      ),
    );
  }
}

class _HeroBanner extends StatelessWidget {
  const _HeroBanner({required this.item});
  final MediaItem item;

  @override
  Widget build(BuildContext context) {
    return Stack(
      alignment: Alignment.bottomCenter,
      children: [
        Poster(
          url: item.backdropUrl.isNotEmpty ? item.backdropUrl : item.posterUrl,
          title: item.title,
          width: double.infinity,
          height: 430,
          radius: 0,
        ),
        Container(
          height: 430,
          decoration: BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.topCenter,
              end: Alignment.bottomCenter,
              stops: const [0.15, 0.65, 1.0],
              colors: [
                Colors.black45,
                kBg.withOpacity(0.75),
                kBg,
              ],
            ),
          ),
        ),
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 0, 16, 16),
          child: Column(
            children: [
              Text(
                item.title.toUpperCase(),
                textAlign: TextAlign.center,
                style: const TextStyle(fontSize: 24, fontWeight: FontWeight.w900, color: Colors.white),
              ),
              const SizedBox(height: 6),
              Text(
                '${item.year} • ${item.genres.join(" • ")} • ${item.quality}',
                style: const TextStyle(color: Colors.white70, fontSize: 12),
              ),
              const SizedBox(height: 14),
              Row(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  ElevatedButton.icon(
                    style: ElevatedButton.styleFrom(
                      backgroundColor: kAccent,
                      foregroundColor: Colors.white,
                      padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 11),
                      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(6)),
                    ),
                    icon: const Icon(Icons.download_rounded, size: 20),
                    label: const Text('Download Movie', style: TextStyle(fontWeight: FontWeight.bold)),
                    onPressed: () => openDetail(context, item),
                  ),
                  const SizedBox(width: 12),
                  ListenableBuilder(
                    listenable: WatchlistService.instance,
                    builder: (context, _) {
                      final saved = WatchlistService.instance.contains(item.id);
                      return OutlinedButton.icon(
                        style: OutlinedButton.styleFrom(
                          foregroundColor: Colors.white,
                          side: const BorderSide(color: Colors.white38),
                          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 11),
                          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(6)),
                        ),
                        icon: Icon(saved ? Icons.check : Icons.add, size: 20),
                        label: Text(saved ? 'In My List' : 'My List'),
                        onPressed: () => WatchlistService.instance.toggle(item),
                      );
                    },
                  ),
                ],
              ),
            ],
          ),
        ),
      ],
    );
  }
}
