import 'package:material_ui/material_ui.dart';
import 'package:provider/provider.dart';
import '../models/models.dart';
import '../services/stremio_client.dart';
import '../state/app_controller.dart';
import '../theme/cine_theme.dart';
import '../widgets/cine_components.dart';

class CatalogBrowseScreen extends StatefulWidget {
  final String addonId;
  final String addonName;
  final StremioCatalog catalog;
  final String? initialGenre;
  final void Function(String type, String id) onOpenDetail;

  const CatalogBrowseScreen({
    super.key,
    required this.addonId,
    required this.addonName,
    required this.catalog,
    this.initialGenre,
    required this.onOpenDetail,
  });

  @override
  State<CatalogBrowseScreen> createState() => _CatalogBrowseScreenState();
}

class _CatalogBrowseScreenState extends State<CatalogBrowseScreen> {
  final ScrollController _scrollController = ScrollController();
  late List<String> _genres;
  String? _selectedGenre;
  List<CatalogItem> _items = const [];
  bool _isLoading = true;
  bool _isLoadingMore = false;
  bool _hasMore = true;

  @override
  void initState() {
    super.initState();
    _genres = widget.catalog.allGenres();
    if (widget.initialGenre != null && widget.initialGenre!.isNotEmpty) {
      _selectedGenre = GenreAliases.resolveMatchingGenre(
            widget.initialGenre!,
            _genres,
          ) ??
          widget.initialGenre;
    }
    _scrollController.addListener(_onScroll);
    _loadInitial();
  }

  void _onScroll() {
    if (_scrollController.position.pixels >=
            _scrollController.position.maxScrollExtent - 300 &&
        !_isLoading &&
        !_isLoadingMore &&
        _hasMore) {
      _loadMore();
    }
  }

  Future<void> _loadInitial() async {
    setState(() {
      _isLoading = true;
      _hasMore = true;
      _items = const [];
    });
    final controller = context.read<AppController>();
    final page = await controller.fetchCatalogPage(
      addonId: widget.addonId,
      catalog: widget.catalog,
      genre: _selectedGenre,
      skip: 0,
    );
    if (!mounted) return;
    setState(() {
      _items = page;
      _hasMore = page.length >= 10;
      _isLoading = false;
    });
  }

  Future<void> _loadMore() async {
    setState(() => _isLoadingMore = true);
    final controller = context.read<AppController>();
    final page = await controller.fetchCatalogPage(
      addonId: widget.addonId,
      catalog: widget.catalog,
      genre: _selectedGenre,
      skip: _items.length,
    );
    if (!mounted) return;
    setState(() {
      final existingIds = _items.map((e) => '${e.type}:${e.id}').toSet();
      final fresh =
          page.where((e) => existingIds.add('${e.type}:${e.id}')).toList();
      _items = [..._items, ...fresh];
      _hasMore = fresh.isNotEmpty;
      _isLoadingMore = false;
    });
  }

  @override
  void dispose() {
    _scrollController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final downloadedIds =
        context.watch<AppController>().completedDownloadMetaIds;
    final topPad = MediaQuery.of(context).padding.top;
    final title = widget.catalog.name.isNotEmpty
        ? widget.catalog.name
        : widget.catalog.id;

    return Scaffold(
      backgroundColor: CineColors.obsidianBg,
      body: Column(
        children: [
          Padding(
            padding: EdgeInsets.fromLTRB(16, topPad + 10, 16, 10),
            child: Row(
              children: [
                GlassIconButton(
                  icon: Icons.arrow_back_rounded,
                  tooltip: 'Back',
                  onPressed: () => Navigator.of(context).pop(),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        title,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: Theme.of(context).textTheme.headlineMedium,
                      ),
                      Text(
                        widget.addonName,
                        style: const TextStyle(
                            fontSize: 12, color: CineColors.textMuted),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),

          if (_genres.isNotEmpty)
            SizedBox(
              height: 44,
              child: ListView(
                padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 4),
                scrollDirection: Axis.horizontal,
                children: [
                  _GenreFilterChip(
                    label: 'All',
                    active: _selectedGenre == null,
                    onTap: () {
                      setState(() => _selectedGenre = null);
                      _loadInitial();
                    },
                  ),
                  ..._genres.map((g) {
                    return Padding(
                      padding: const EdgeInsets.only(left: 8),
                      child: _GenreFilterChip(
                        label: g,
                        active: _selectedGenre == g,
                        onTap: () {
                          setState(() => _selectedGenre = g);
                          _loadInitial();
                        },
                      ),
                    );
                  }),
                ],
              ),
            ),

          Expanded(
            child: _isLoading
                ? const Center(
                    child: CircularProgressIndicator(
                      color: CineColors.accentBright,
                    ),
                  )
                : _items.isEmpty
                    ? const EmptyState(
                        icon: Icons.movie_filter_outlined,
                        title: 'No Titles Available',
                        subtitle:
                            'No items matched this catalog or genre filter.',
                      )
                    : GridView.builder(
                        controller: _scrollController,
                        padding: const EdgeInsets.fromLTRB(16, 10, 16, 28),
                        gridDelegate:
                            const SliverGridDelegateWithFixedCrossAxisCount(
                          crossAxisCount: 3,
                          crossAxisSpacing: 10,
                          mainAxisSpacing: 14,
                          childAspectRatio: 0.56,
                        ),
                        itemCount: _items.length + (_isLoadingMore ? 1 : 0),
                        itemBuilder: (context, idx) {
                          if (idx >= _items.length) {
                            return const Center(
                              child: CircularProgressIndicator(
                                color: CineColors.accentBright,
                              ),
                            );
                          }
                          final item = _items[idx];
                          return PosterCard(
                            width: null,
                            item: item,
                            isOfflineReady: downloadedIds.contains(item.id),
                            onTap: () => widget.onOpenDetail(item.type, item.id),
                          );
                        },
                      ),
          ),
        ],
      ),
    );
  }
}

class _GenreFilterChip extends StatelessWidget {
  final String label;
  final bool active;
  final VoidCallback onTap;

  const _GenreFilterChip({
    required this.label,
    required this.active,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      borderRadius: BorderRadius.circular(20),
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 6),
        decoration: BoxDecoration(
          color: active ? CineColors.accent : CineColors.surfaceElevated,
          borderRadius: BorderRadius.circular(20),
          border: Border.all(color: CineColors.glassBorder),
        ),
        alignment: Alignment.center,
        child: Text(
          label,
          style: TextStyle(
            fontSize: 12,
            fontWeight: FontWeight.w600,
            color: active ? Colors.white : CineColors.textSecondary,
          ),
        ),
      ),
    );
  }
}
