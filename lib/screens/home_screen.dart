import 'dart:async';
import 'package:material_ui/material_ui.dart';
import 'package:provider/provider.dart';
import '../models/models.dart';
import '../state/app_controller.dart';
import '../theme/cine_theme.dart';
import '../widgets/cine_components.dart';

class HomeScreen extends StatefulWidget {
  final void Function(String type, String id, bool autoWatch) onOpenDetail;
  final ValueChanged<WatchHistoryItem> onResumeHistory;
  final void Function(
    String addonId,
    String addonName,
    StremioCatalog catalog,
    String? initialGenre,
  ) onOpenCatalogBrowse;

  const HomeScreen({
    super.key,
    required this.onOpenDetail,
    required this.onResumeHistory,
    required this.onOpenCatalogBrowse,
  });

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  String _filterMode = 'All';

  @override
  Widget build(BuildContext context) {
    final controller = context.watch<AppController>();
    final homeRows = controller.homeRows;
    final isLoading = controller.isLoadingHome;
    final watchlistIds = controller.watchlistIds;
    final downloadedIds = controller.completedDownloadMetaIds;
    final history = controller.watchHistory;

    final filteredRows = homeRows.where((row) {
      if (_filterMode == 'Movies') {
        return row.catalog.type.toLowerCase() == 'movie';
      }
      if (_filterMode == 'Series') {
        return row.catalog.type.toLowerCase() == 'series';
      }
      return true;
    }).toList();

    final seenHeroIds = <String>{};
    final heroItems = <CatalogItem>[];
    for (final row in filteredRows) {
      for (final item in row.items) {
        if (seenHeroIds.add(item.id)) {
          heroItems.add(item);
          if (heroItems.length >= 6) break;
        }
      }
      if (heroItems.length >= 6) break;
    }

    final continueWatching = history.where((h) {
      if (h.completed) return false;
      final frac = h.progressFraction;
      if (frac < 0.02 || frac > 0.92) return false;
      if (_filterMode == 'Movies') return h.type.toLowerCase() == 'movie';
      if (_filterMode == 'Series') return h.type.toLowerCase() == 'series';
      return true;
    }).take(12).toList();

    final primaryPair = controller.primaryCatalogAndAddon();
    final quickGenres = (primaryPair?.catalog.allGenres().isNotEmpty ?? false)
        ? primaryPair!.catalog.allGenres().take(12).toList()
        : const [
            'Action',
            'Adventure',
            'Animation',
            'Comedy',
            'Crime',
            'Drama',
            'Horror',
            'Sci-Fi',
            'Thriller',
          ];

    return Scaffold(
      backgroundColor: CineColors.obsidianBg,
      body: RefreshIndicator(
        color: CineColors.accentBright,
        backgroundColor: CineColors.surfaceElevated,
        onRefresh: controller.refreshHomeCatalogs,
        child: (filteredRows.isEmpty && isLoading)
            ? const Center(
                child: CircularProgressIndicator(color: CineColors.accentBright),
              )
            : filteredRows.isEmpty
                ? ListView(
                    physics: const AlwaysScrollableScrollPhysics(),
                    children: [
                      SizedBox(
                        height: MediaQuery.of(context).size.height * 0.72,
                        child: EmptyState(
                          icon: Icons.movie_outlined,
                          title: 'No Catalogs Loaded',
                          subtitle:
                              'Pull down to refresh or manage your Stremio catalog addons in Settings.',
                          action: ElevatedButton.icon(
                            style: ElevatedButton.styleFrom(
                              backgroundColor: CineColors.accent,
                              foregroundColor: Colors.white,
                              shape: RoundedRectangleBorder(
                                borderRadius: BorderRadius.circular(12),
                              ),
                            ),
                            onPressed: controller.refreshHomeCatalogs,
                            icon: const Icon(Icons.refresh_rounded, size: 18),
                            label: const Text('Retry Catalogs'),
                          ),
                        ),
                      ),
                    ],
                  )
                : CustomScrollView(
                    physics: const AlwaysScrollableScrollPhysics(),
                    slivers: [
                      if (heroItems.isNotEmpty)
                        SliverToBoxAdapter(
                          child: _CinemaHeroCarousel(
                            items: heroItems,
                            filterMode: _filterMode,
                            onFilterChanged: (m) =>
                                setState(() => _filterMode = m),
                            watchlistIds: watchlistIds,
                            onWatchNow: (item) =>
                                widget.onOpenDetail(item.type, item.id, true),
                            onInfo: (item) =>
                                widget.onOpenDetail(item.type, item.id, false),
                            onToggleWatchlist: (item) {
                              controller.toggleWatchlist(
                                WatchlistItem(
                                  id: item.id,
                                  type: item.type,
                                  name: item.name,
                                  poster: item.poster,
                                  background: item.background,
                                  imdbRating: item.imdbRating,
                                  year: item.displayYear,
                                ),
                              );
                            },
                          ),
                        ),

                      if (quickGenres.isNotEmpty)
                        SliverToBoxAdapter(
                          child: SizedBox(
                            height: 46,
                            child: ListView.separated(
                              padding: const EdgeInsets.symmetric(
                                  horizontal: 16, vertical: 6),
                              scrollDirection: Axis.horizontal,
                              itemCount: quickGenres.length,
                              separatorBuilder: (_, _) =>
                                  const SizedBox(width: 8),
                              itemBuilder: (context, idx) {
                                final genre = quickGenres[idx];
                                return InkWell(
                                  borderRadius: BorderRadius.circular(20),
                                  onTap: () {
                                    if (primaryPair == null) return;
                                    widget.onOpenCatalogBrowse(
                                      primaryPair.addon.id,
                                      primaryPair.addon.name,
                                      primaryPair.catalog,
                                      genre,
                                    );
                                  },
                                  child: Container(
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 14, vertical: 7),
                                    decoration: BoxDecoration(
                                      color: CineColors.surfaceElevated,
                                      borderRadius: BorderRadius.circular(20),
                                      border: Border.all(
                                          color: CineColors.glassBorder),
                                    ),
                                    alignment: Alignment.center,
                                    child: Text(
                                      genre,
                                      style: const TextStyle(
                                        fontSize: 12,
                                        fontWeight: FontWeight.w600,
                                        color: CineColors.textPrimary,
                                      ),
                                    ),
                                  ),
                                );
                              },
                            ),
                          ),
                        ),

                      if (continueWatching.isNotEmpty)
                        SliverToBoxAdapter(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              const SectionHeader(
                                title: 'Continue Watching',
                                subtitle: 'Pick up where you left off',
                              ),
                              SizedBox(
                                height: 184,
                                child: ListView.separated(
                                  padding: const EdgeInsets.symmetric(
                                      horizontal: 16),
                                  scrollDirection: Axis.horizontal,
                                  itemCount: continueWatching.length,
                                  separatorBuilder: (_, _) =>
                                      const SizedBox(width: 12),
                                  itemBuilder: (context, idx) {
                                    final hist = continueWatching[idx];
                                    return ContinueWatchingCard(
                                      item: hist,
                                      onTap: () => widget.onResumeHistory(hist),
                                      onLongPress: () => controller
                                          .removeHistoryItem(hist.contentKey),
                                    );
                                  },
                                ),
                              ),
                            ],
                          ),
                        ),

                      // Top 10 Showcase Rail
                      if (filteredRows.isNotEmpty)
                        SliverToBoxAdapter(
                          child: Builder(
                            builder: (context) {
                              final firstRow = filteredRows.first;
                              final topItems =
                                  firstRow.items.take(10).toList();
                              final label = firstRow.catalog.name.isNotEmpty
                                  ? firstRow.catalog.name
                                  : 'Trending';
                              return Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  SectionHeader(
                                    title: 'Top 10 $label',
                                    subtitle: firstRow.addonName,
                                    onSeeAll: () => widget.onOpenCatalogBrowse(
                                      firstRow.addonId,
                                      firstRow.addonName,
                                      firstRow.catalog,
                                      null,
                                    ),
                                  ),
                                  SizedBox(
                                    height: 184,
                                    child: ListView.separated(
                                      padding: const EdgeInsets.symmetric(
                                          horizontal: 16),
                                      scrollDirection: Axis.horizontal,
                                      itemCount: topItems.length,
                                      separatorBuilder: (_, _) =>
                                          const SizedBox(width: 10),
                                      itemBuilder: (context, idx) {
                                        final item = topItems[idx];
                                        return TopTenPosterCard(
                                          rank: idx + 1,
                                          item: item,
                                          isOfflineReady:
                                              downloadedIds.contains(item.id),
                                          onTap: () => widget.onOpenDetail(
                                              item.type, item.id, false),
                                        );
                                      },
                                    ),
                                  ),
                                ],
                              );
                            },
                          ),
                        ),

                      // Remaining Catalog Rows
                      SliverList(
                        delegate: SliverChildBuilderDelegate(
                          (context, idx) {
                            final row = filteredRows[idx + 1];
                            final title = row.catalog.name.isNotEmpty
                                ? row.catalog.name
                                : row.catalog.id;
                            return Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                SectionHeader(
                                  title: title,
                                  subtitle: row.addonName,
                                  onSeeAll: () => widget.onOpenCatalogBrowse(
                                    row.addonId,
                                    row.addonName,
                                    row.catalog,
                                    null,
                                  ),
                                ),
                                SizedBox(
                                  height: 226,
                                  child: ListView.separated(
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 16),
                                    scrollDirection: Axis.horizontal,
                                    itemCount: row.items.length,
                                    separatorBuilder: (_, _) =>
                                        const SizedBox(width: 10),
                                    itemBuilder: (context, pIdx) {
                                      final item = row.items[pIdx];
                                      return PosterCard(
                                        item: item,
                                        isOfflineReady:
                                            downloadedIds.contains(item.id),
                                        onTap: () => widget.onOpenDetail(
                                            item.type, item.id, false),
                                      );
                                    },
                                  ),
                                ),
                              ],
                            );
                          },
                          childCount: (filteredRows.length - 1).clamp(0, 999),
                        ),
                      ),
                      const SliverToBoxAdapter(child: SizedBox(height: 28)),
                    ],
                  ),
      ),
    );
  }
}

class _CinemaHeroCarousel extends StatefulWidget {
  final List<CatalogItem> items;
  final String filterMode;
  final ValueChanged<String> onFilterChanged;
  final Set<String> watchlistIds;
  final ValueChanged<CatalogItem> onWatchNow;
  final ValueChanged<CatalogItem> onInfo;
  final ValueChanged<CatalogItem> onToggleWatchlist;

  const _CinemaHeroCarousel({
    required this.items,
    required this.filterMode,
    required this.onFilterChanged,
    required this.watchlistIds,
    required this.onWatchNow,
    required this.onInfo,
    required this.onToggleWatchlist,
  });

  @override
  State<_CinemaHeroCarousel> createState() => _CinemaHeroCarouselState();
}

class _CinemaHeroCarouselState extends State<_CinemaHeroCarousel> {
  late final PageController _pageController;
  Timer? _autoTimer;
  int _currentPage = 0;

  @override
  void initState() {
    super.initState();
    _pageController = PageController();
    _startAutoAdvance();
  }

  void _startAutoAdvance() {
    _autoTimer?.cancel();
    if (widget.items.length <= 1) return;
    _autoTimer = Timer.periodic(const Duration(seconds: 6), (_) {
      if (!mounted || !_pageController.hasClients) return;
      final next = (_currentPage + 1) % widget.items.length;
      _pageController.animateToPage(
        next,
        duration: const Duration(milliseconds: 500),
        curve: Curves.easeOutCubic,
      );
    });
  }

  @override
  void didUpdateWidget(covariant _CinemaHeroCarousel oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.items.length != widget.items.length) {
      _currentPage = 0;
      if (_pageController.hasClients) {
        _pageController.jumpToPage(0);
      }
      _startAutoAdvance();
    }
  }

  @override
  void dispose() {
    _autoTimer?.cancel();
    _pageController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final topPad = MediaQuery.of(context).padding.top;
    return SizedBox(
      height: 460 + topPad * 0.4,
      child: Stack(
        children: [
          PageView.builder(
            controller: _pageController,
            itemCount: widget.items.length,
            onPageChanged: (idx) => setState(() => _currentPage = idx),
            itemBuilder: (context, idx) {
              final item = widget.items[idx];
              final inList = widget.watchlistIds.contains(item.id);
              return GestureDetector(
                onTap: () => widget.onInfo(item),
                child: Stack(
                  fit: StackFit.expand,
                  children: [
                    CineCachedImage(
                      url: item.background ?? item.poster,
                      fallbackTitle: item.name,
                    ),
                    Container(
                      decoration: const BoxDecoration(
                        gradient: CineGradients.heroBackdrop,
                      ),
                    ),
                    Positioned(
                      left: 16,
                      right: 16,
                      bottom: 24,
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            children: [
                              BadgePill(
                                text: item.isSeries ? 'SERIES' : 'MOVIE',
                                bgColor:
                                    CineColors.skyAccent.withValues(alpha: 0.22),
                                textColor: CineColors.skyAccent,
                              ),
                              if (item.imdbRating != null &&
                                  item.imdbRating!.isNotEmpty &&
                                  item.imdbRating != 'N/A') ...[
                                const SizedBox(width: 6),
                                BadgePill(
                                  text: 'IMDb ${item.imdbRating}',
                                  bgColor: CineColors.goldBadge
                                      .withValues(alpha: 0.22),
                                  textColor: CineColors.goldBadge,
                                ),
                              ],
                              if (item.displayYear.isNotEmpty) ...[
                                const SizedBox(width: 6),
                                BadgePill(
                                  text: item.displayYear,
                                  bgColor: CineColors.surfaceElevated,
                                  textColor: CineColors.textSecondary,
                                ),
                              ],
                            ],
                          ),
                          const SizedBox(height: 8),
                          Text(
                            item.name,
                            maxLines: 2,
                            overflow: TextOverflow.ellipsis,
                            style: Theme.of(context).textTheme.displaySmall,
                          ),
                          if (item.genres.isNotEmpty) ...[
                            const SizedBox(height: 4),
                            Text(
                              item.genres.take(3).join(' • '),
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                fontSize: 12.5,
                                color: CineColors.textSecondary,
                              ),
                            ),
                          ],
                          const SizedBox(height: 14),
                          Row(
                            children: [
                              Expanded(
                                child: InkWell(
                                  borderRadius: BorderRadius.circular(14),
                                  onTap: () => widget.onWatchNow(item),
                                  child: Container(
                                    height: 46,
                                    decoration: BoxDecoration(
                                      gradient: CineGradients.primary,
                                      borderRadius: BorderRadius.circular(14),
                                    ),
                                    alignment: Alignment.center,
                                    child: const Row(
                                      mainAxisSize: MainAxisSize.min,
                                      children: [
                                        Icon(Icons.play_arrow_rounded,
                                            color: Colors.white),
                                        SizedBox(width: 4),
                                        Text(
                                          'Watch Now',
                                          style: TextStyle(
                                            fontSize: 15,
                                            fontWeight: FontWeight.w700,
                                            color: Colors.white,
                                          ),
                                        ),
                                      ],
                                    ),
                                  ),
                                ),
                              ),
                              const SizedBox(width: 10),
                              InkWell(
                                borderRadius: BorderRadius.circular(14),
                                onTap: () => widget.onToggleWatchlist(item),
                                child: Container(
                                  height: 46,
                                  padding: const EdgeInsets.symmetric(
                                      horizontal: 14),
                                  decoration: BoxDecoration(
                                    color: CineColors.glassBg,
                                    borderRadius: BorderRadius.circular(14),
                                    border: Border.all(
                                        color: CineColors.glassBorder),
                                  ),
                                  alignment: Alignment.center,
                                  child: Row(
                                    mainAxisSize: MainAxisSize.min,
                                    children: [
                                      Icon(
                                        inList
                                            ? Icons.check_rounded
                                            : Icons.add_rounded,
                                        color: inList
                                            ? CineColors.emeraldBadge
                                            : Colors.white,
                                        size: 19,
                                      ),
                                      const SizedBox(width: 4),
                                      Text(
                                        inList ? 'In List' : 'My List',
                                        style: const TextStyle(
                                          fontSize: 13,
                                          fontWeight: FontWeight.w600,
                                          color: Colors.white,
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                              ),
                              const SizedBox(width: 10),
                              GlassIconButton(
                                icon: Icons.info_outline_rounded,
                                tooltip: 'Details',
                                size: 46,
                                onPressed: () => widget.onInfo(item),
                              ),
                            ],
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              );
            },
          ),

          // Floating Top Brand Bar + Filter Pills
          Positioned(
            top: topPad + 8,
            left: 16,
            right: 16,
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                const BrandLogoMark(),
                Container(
                  padding: const EdgeInsets.all(3),
                  decoration: BoxDecoration(
                    color: CineColors.glassBg,
                    borderRadius: BorderRadius.circular(20),
                    border: Border.all(color: CineColors.glassBorder),
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: ['All', 'Movies', 'Series'].map((mode) {
                      final active = mode == widget.filterMode;
                      return GestureDetector(
                        onTap: () => widget.onFilterChanged(mode),
                        child: AnimatedContainer(
                          duration: const Duration(milliseconds: 180),
                          padding: const EdgeInsets.symmetric(
                              horizontal: 11, vertical: 5),
                          decoration: BoxDecoration(
                            color: active
                                ? CineColors.accent
                                : Colors.transparent,
                            borderRadius: BorderRadius.circular(16),
                          ),
                          child: Text(
                            mode,
                            style: TextStyle(
                              fontSize: 11.5,
                              fontWeight: FontWeight.w700,
                              color: active
                                  ? Colors.white
                                  : CineColors.textSecondary,
                            ),
                          ),
                        ),
                      );
                    }).toList(),
                  ),
                ),
              ],
            ),
          ),

          // Animated Dot Indicators
          if (widget.items.length > 1)
            Positioned(
              left: 0,
              right: 0,
              bottom: 6,
              child: Row(
                mainAxisAlignment: MainAxisAlignment.center,
                children: List.generate(widget.items.length, (i) {
                  final active = i == _currentPage;
                  return AnimatedContainer(
                    duration: const Duration(milliseconds: 220),
                    margin: const EdgeInsets.symmetric(horizontal: 3),
                    width: active ? 18 : 6,
                    height: 6,
                    decoration: BoxDecoration(
                      color: active
                          ? CineColors.accentBright
                          : Colors.white.withValues(alpha: 0.35),
                      borderRadius: BorderRadius.circular(3),
                    ),
                  );
                }),
              ),
            ),
        ],
      ),
    );
  }
}
