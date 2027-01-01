import 'dart:async';
import 'package:material_ui/material_ui.dart';
import 'package:provider/provider.dart';
import '../models/models.dart';
import '../state/app_controller.dart';
import '../theme/cine_theme.dart';
import '../widgets/cine_components.dart';

class _GenreCardSpec {
  final String name;
  final Color startColor;
  final Color endColor;
  final IconData icon;

  const _GenreCardSpec(this.name, this.startColor, this.endColor, this.icon);
}

const List<_GenreCardSpec> _browseGenres = [
  _GenreCardSpec(
      'Action', Color(0xFFB91C1C), Color(0xFF450A0A), Icons.local_fire_department_rounded),
  _GenreCardSpec(
      'Sci-Fi', Color(0xFF0369A1), Color(0xFF082F49), Icons.rocket_launch_rounded),
  _GenreCardSpec(
      'Thriller', Color(0xFF6D28D9), Color(0xFF2E1065), Icons.bolt_rounded),
  _GenreCardSpec(
      'Comedy', Color(0xFFD97706), Color(0xFF451A03), Icons.mood_rounded),
  _GenreCardSpec(
      'Drama', Color(0xFF1D4ED8), Color(0xFF172554), Icons.theater_comedy_rounded),
  _GenreCardSpec(
      'Horror', Color(0xFF3F3F46), Color(0xFF09090B), Icons.psychology_rounded),
  _GenreCardSpec(
      'Animation', Color(0xFF0F766E), Color(0xFF042F2E), Icons.auto_awesome_rounded),
  _GenreCardSpec(
      'Romance', Color(0xFFBE185D), Color(0xFF500724), Icons.favorite_rounded),
  _GenreCardSpec(
      'Crime', Color(0xFF475569), Color(0xFF0F172A), Icons.gavel_rounded),
  _GenreCardSpec(
      'Documentary', Color(0xFF15803D), Color(0xFF052E16), Icons.public_rounded),
];

class SearchScreen extends StatefulWidget {
  final void Function(String type, String id) onOpenDetail;
  final void Function(
    String addonId,
    String addonName,
    StremioCatalog catalog,
    String genre,
  ) onOpenGenreBrowse;

  const SearchScreen({
    super.key,
    required this.onOpenDetail,
    required this.onOpenGenreBrowse,
  });

  @override
  State<SearchScreen> createState() => _SearchScreenState();
}

class _SearchScreenState extends State<SearchScreen> {
  final TextEditingController _textController = TextEditingController();
  Timer? _debounce;
  String _typeFilter = 'All';
  bool _isSearching = false;
  List<CatalogItem> _results = const [];

  @override
  void dispose() {
    _debounce?.cancel();
    _textController.dispose();
    super.dispose();
  }

  void _scheduleSearch() {
    _debounce?.cancel();
    final clean = _textController.text.trim();
    if (clean.length < 2) {
      setState(() {
        _results = const [];
        _isSearching = false;
      });
      return;
    }
    setState(() => _isSearching = true);
    _debounce = Timer(const Duration(milliseconds: 380), () async {
      final controller = context.read<AppController>();
      final filterParam = switch (_typeFilter) {
        'Movies' => 'movie',
        'Series' => 'series',
        _ => null,
      };
      final found =
          await controller.searchCatalogs(clean, typeFilter: filterParam);
      if (!mounted) return;
      setState(() {
        _results = found;
        _isSearching = false;
      });
    });
  }

  @override
  Widget build(BuildContext context) {
    final controller = context.watch<AppController>();
    final recentSearches = controller.recentSearches;
    final downloadedIds = controller.completedDownloadMetaIds;
    final topPad = MediaQuery.of(context).padding.top;
    final query = _textController.text.trim();

    return Scaffold(
      backgroundColor: CineColors.obsidianBg,
      body: Padding(
        padding: EdgeInsets.fromLTRB(16, topPad + 12, 16, 0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text('Search', style: Theme.of(context).textTheme.headlineLarge),
            const Text(
              'Explore movies, series & genres',
              style: TextStyle(fontSize: 13, color: CineColors.textMuted),
            ),
            const SizedBox(height: 14),

            // Frosted Search Bar
            Container(
              height: 50,
              decoration: BoxDecoration(
                color: CineColors.surfaceElevated,
                borderRadius: BorderRadius.circular(16),
                border: Border.all(color: CineColors.glassBorder),
              ),
              padding: const EdgeInsets.symmetric(horizontal: 14),
              child: Row(
                children: [
                  const Icon(Icons.search_rounded, color: CineColors.textMuted),
                  const SizedBox(width: 10),
                  Expanded(
                    child: TextField(
                      controller: _textController,
                      onChanged: (_) => _scheduleSearch(),
                      onSubmitted: (val) {
                        controller.addRecentSearch(val);
                        FocusScope.of(context).unfocus();
                      },
                      textInputAction: TextInputAction.search,
                      style: const TextStyle(fontSize: 15, color: Colors.white),
                      cursorColor: CineColors.accentBright,
                      decoration: const InputDecoration(
                        hintText: 'Search movies, shows, actors...',
                        hintStyle: TextStyle(color: CineColors.textMuted),
                        border: InputBorder.none,
                        isDense: true,
                      ),
                    ),
                  ),
                  if (_textController.text.isNotEmpty)
                    IconButton(
                      padding: EdgeInsets.zero,
                      constraints: const BoxConstraints(),
                      icon: const Icon(
                        Icons.close_rounded,
                        size: 20,
                        color: CineColors.textSecondary,
                      ),
                      onPressed: () {
                        _textController.clear();
                        _scheduleSearch();
                      },
                    ),
                ],
              ),
            ),
            const SizedBox(height: 12),

            // Type Filter Chips + Live Count
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Row(
                  children: ['All', 'Movies', 'Series'].map((tab) {
                    final active = tab == _typeFilter;
                    return Padding(
                      padding: const EdgeInsets.only(right: 8),
                      child: InkWell(
                        borderRadius: BorderRadius.circular(20),
                        onTap: () {
                          setState(() => _typeFilter = tab);
                          _scheduleSearch();
                        },
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                              horizontal: 14, vertical: 6),
                          decoration: BoxDecoration(
                            color: active
                                ? CineColors.accent
                                : CineColors.surfaceElevated,
                            borderRadius: BorderRadius.circular(20),
                            border: Border.all(color: CineColors.glassBorder),
                          ),
                          child: Text(
                            tab,
                            style: TextStyle(
                              fontSize: 12,
                              fontWeight: FontWeight.w600,
                              color: active
                                  ? Colors.white
                                  : CineColors.textSecondary,
                            ),
                          ),
                        ),
                      ),
                    );
                  }).toList(),
                ),
                if (query.length >= 2 && !_isSearching)
                  Text(
                    '${_results.length} found',
                    style: const TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w700,
                      color: CineColors.skyAccent,
                    ),
                  ),
              ],
            ),
            const SizedBox(height: 14),

            Expanded(
              child: query.length < 2
                  ? _buildDefaultBrowse(controller, recentSearches)
                  : _isSearching
                      ? const Center(
                          child: CircularProgressIndicator(
                            color: CineColors.accentBright,
                          ),
                        )
                      : _results.isEmpty
                          ? EmptyState(
                              icon: Icons.search_off_rounded,
                              title: 'No Results Found',
                              subtitle:
                                  'Try another title or switch between Movies and Series.',
                            )
                          : GridView.builder(
                              padding: const EdgeInsets.only(bottom: 24),
                              gridDelegate:
                                  const SliverGridDelegateWithFixedCrossAxisCount(
                                crossAxisCount: 3,
                                crossAxisSpacing: 10,
                                mainAxisSpacing: 14,
                                childAspectRatio: 0.56,
                              ),
                              itemCount: _results.length,
                              itemBuilder: (context, idx) {
                                final item = _results[idx];
                                return PosterCard(
                                  width: null,
                                  item: item,
                                  isOfflineReady:
                                      downloadedIds.contains(item.id),
                                  onTap: () {
                                    controller.addRecentSearch(query);
                                    widget.onOpenDetail(item.type, item.id);
                                  },
                                );
                              },
                            ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildDefaultBrowse(
    AppController controller,
    List<String> recentSearches,
  ) {
    return CustomScrollView(
      slivers: [
        if (recentSearches.isNotEmpty) ...[
          SliverToBoxAdapter(
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text('Recent Searches',
                    style: Theme.of(context).textTheme.titleMedium),
                InkWell(
                  onTap: controller.clearRecentSearches,
                  child: const Text(
                    'Clear',
                    style: TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w600,
                      color: CineColors.coralAccent,
                    ),
                  ),
                ),
              ],
            ),
          ),
          const SliverToBoxAdapter(child: SizedBox(height: 8)),
          SliverToBoxAdapter(
            child: SizedBox(
              height: 36,
              child: ListView.separated(
                scrollDirection: Axis.horizontal,
                itemCount: recentSearches.length,
                separatorBuilder: (_, _) => const SizedBox(width: 8),
                itemBuilder: (context, idx) {
                  final term = recentSearches[idx];
                  return InkWell(
                    borderRadius: BorderRadius.circular(18),
                    onTap: () {
                      _textController.text = term;
                      _textController.selection =
                          TextSelection.collapsed(offset: term.length);
                      _scheduleSearch();
                    },
                    child: Container(
                      padding: const EdgeInsets.symmetric(horizontal: 12),
                      decoration: BoxDecoration(
                        color: CineColors.surfaceElevated,
                        borderRadius: BorderRadius.circular(18),
                        border: Border.all(color: CineColors.glassBorder),
                      ),
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          const Icon(Icons.history_rounded,
                              size: 14, color: CineColors.textMuted),
                          const SizedBox(width: 6),
                          Text(
                            term,
                            style: const TextStyle(
                              fontSize: 12,
                              color: CineColors.textPrimary,
                            ),
                          ),
                        ],
                      ),
                    ),
                  );
                },
              ),
            ),
          ),
          const SliverToBoxAdapter(child: SizedBox(height: 18)),
        ],
        SliverToBoxAdapter(
          child: Text('Browse Genres',
              style: Theme.of(context).textTheme.titleLarge),
        ),
        const SliverToBoxAdapter(child: SizedBox(height: 10)),
        SliverGrid(
          gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
            crossAxisCount: 2,
            crossAxisSpacing: 10,
            mainAxisSpacing: 10,
            childAspectRatio: 2.1,
          ),
          delegate: SliverChildBuilderDelegate(
            (context, idx) {
              final spec = _browseGenres[idx];
              return InkWell(
                borderRadius: BorderRadius.circular(16),
                onTap: () {
                  final pair = controller.primaryCatalogAndAddon();
                  if (pair == null) return;
                  widget.onOpenGenreBrowse(
                    pair.addon.id,
                    pair.addon.name,
                    pair.catalog,
                    spec.name,
                  );
                },
                child: Container(
                  decoration: BoxDecoration(
                    borderRadius: BorderRadius.circular(16),
                    gradient: LinearGradient(
                      colors: [spec.startColor, spec.endColor],
                      begin: Alignment.topLeft,
                      end: Alignment.bottomRight,
                    ),
                    border: Border.all(color: CineColors.glassBorder),
                  ),
                  padding: const EdgeInsets.symmetric(horizontal: 14),
                  child: Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Expanded(
                        child: Text(
                          spec.name,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 15,
                            fontWeight: FontWeight.w800,
                            color: Colors.white,
                          ),
                        ),
                      ),
                      Icon(
                        spec.icon,
                        size: 28,
                        color: Colors.white.withValues(alpha: 0.78),
                      ),
                    ],
                  ),
                ),
              );
            },
            childCount: _browseGenres.length,
          ),
        ),
        const SliverToBoxAdapter(child: SizedBox(height: 24)),
      ],
    );
  }
}
