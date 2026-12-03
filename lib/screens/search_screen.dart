import 'dart:async';
import 'package:flutter/material.dart';
import '../models/media_item.dart';
import '../services/media_service.dart';
import '../theme.dart';
import '../widgets/common.dart';

class SearchScreen extends StatefulWidget {
  const SearchScreen({super.key});

  @override
  State<SearchScreen> createState() => _SearchScreenState();
}

class _SearchScreenState extends State<SearchScreen> {
  final TextEditingController _ctrl = TextEditingController();
  Timer? _debounce;
  List<MediaItem> _results = [];
  List<MediaItem> _topSearches = [];
  String? _selectedGenre;
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _init();
  }

  Future<void> _init() async {
    final top = await MediaService.instance.topSearches();
    if (mounted) {
      setState(() {
        _topSearches = top;
        _results = top;
        _loading = false;
      });
    }
  }

  @override
  void dispose() {
    _debounce?.cancel();
    _ctrl.dispose();
    super.dispose();
  }

  void _onQueryChanged(String q) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 250), () async {
      final list = await MediaService.instance.search(q, genre: _selectedGenre);
      if (mounted) setState(() => _results = list);
    });
  }

  Future<void> _selectGenre(String? genre) async {
    setState(() => _selectedGenre = genre);
    final list = await MediaService.instance.search(_ctrl.text, genre: genre);
    if (mounted) setState(() => _results = list);
  }

  @override
  Widget build(BuildContext context) {
    final isFiltered = _ctrl.text.trim().isNotEmpty || _selectedGenre != null;
    final list = isFiltered ? _results : _topSearches;

    return Scaffold(
      appBar: AppBar(title: const Text('Search Movies')),
      body: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Container(
              decoration: BoxDecoration(
                color: kSurface,
                borderRadius: BorderRadius.circular(8),
              ),
              child: TextField(
                controller: _ctrl,
                style: const TextStyle(color: Colors.white),
                decoration: InputDecoration(
                  prefixIcon: const Icon(Icons.search, color: Colors.white54),
                  suffixIcon: _ctrl.text.isNotEmpty
                      ? IconButton(
                          icon: const Icon(Icons.clear, color: Colors.white54),
                          onPressed: () {
                            _ctrl.clear();
                            _onQueryChanged('');
                          },
                        )
                      : null,
                  hintText: 'Search movies by title or genre...',
                  hintStyle: const TextStyle(color: Colors.white38, fontSize: 14),
                  border: InputBorder.none,
                  contentPadding: const EdgeInsets.symmetric(vertical: 14),
                ),
                onChanged: _onQueryChanged,
              ),
            ),
            const SizedBox(height: 12),
            SizedBox(
              height: 36,
              child: ListView(
                scrollDirection: Axis.horizontal,
                children: [
                  Padding(
                    padding: const EdgeInsets.only(right: 8),
                    child: ChoiceChip(
                      label: const Text('All'),
                      selected: _selectedGenre == null,
                      selectedColor: kAccent,
                      backgroundColor: kSurface,
                      showCheckmark: false,
                      onSelected: (_) => _selectGenre(null),
                    ),
                  ),
                  for (final g in MediaService.genres)
                    Padding(
                      padding: const EdgeInsets.only(right: 8),
                      child: ChoiceChip(
                        label: Text(g),
                        selected: _selectedGenre == g,
                        selectedColor: kAccent,
                        backgroundColor: kSurface,
                        showCheckmark: false,
                        onSelected: (_) => _selectGenre(_selectedGenre == g ? null : g),
                      ),
                    ),
                ],
              ),
            ),
            const SizedBox(height: 16),
            Text(
              isFiltered ? 'Matching Movies (${list.length})' : 'Top Searches',
              style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold, color: Colors.white),
            ),
            const SizedBox(height: 10),
            Expanded(
              child: _loading
                  ? const Center(child: CircularProgressIndicator(color: kAccent))
                  : list.isEmpty
                      ? const Center(
                          child: Text('No movies found matching your search.', style: TextStyle(color: Colors.white54)),
                        )
                      : ListView.separated(
                          itemCount: list.length,
                          separatorBuilder: (_, __) => const SizedBox(height: 10),
                          itemBuilder: (context, idx) {
                            final m = list[idx];
                            return InkWell(
                              onTap: () => openDetail(context, m),
                              borderRadius: BorderRadius.circular(8),
                              child: Container(
                                padding: const EdgeInsets.all(8),
                                decoration: BoxDecoration(
                                  color: kSurface,
                                  borderRadius: BorderRadius.circular(8),
                                ),
                                child: Row(
                                  children: [
                                    Poster(url: m.posterUrl, title: m.title, width: 60, height: 85),
                                    const SizedBox(width: 12),
                                    Expanded(
                                      child: Column(
                                        crossAxisAlignment: CrossAxisAlignment.start,
                                        children: [
                                          Text(
                                            m.title,
                                            maxLines: 1,
                                            overflow: TextOverflow.ellipsis,
                                            style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 15),
                                          ),
                                          const SizedBox(height: 4),
                                          Text(
                                            '${m.year} • ${m.quality} • ${fmtBytes(m.fileSizeBytes)}',
                                            style: const TextStyle(color: Colors.white60, fontSize: 12),
                                          ),
                                          const SizedBox(height: 4),
                                          Text(
                                            m.genres.join(', '),
                                            maxLines: 1,
                                            overflow: TextOverflow.ellipsis,
                                            style: const TextStyle(color: Colors.white38, fontSize: 11),
                                          ),
                                        ],
                                      ),
                                    ),
                                    const Icon(Icons.download_for_offline_outlined, color: kAccent),
                                  ],
                                ),
                              ),
                            );
                          },
                        ),
            ),
          ],
        ),
      ),
    );
  }
}
