import 'dart:async';
import 'package:material_ui/material_ui.dart';
import 'package:provider/provider.dart';
import '../models/models.dart';
import '../services/native_bridge.dart';
import '../services/stremio_client.dart';
import '../state/app_controller.dart';
import '../theme/cine_theme.dart';
import '../widgets/cine_components.dart';

class DetailScreen extends StatefulWidget {
  final String type;
  final String metaId;
  final bool autoOpenSources;
  final ValueChanged<PlayerLaunchArgs> onOpenPlayer;

  const DetailScreen({
    super.key,
    required this.type,
    required this.metaId,
    this.autoOpenSources = false,
    required this.onOpenPlayer,
  });

  @override
  State<DetailScreen> createState() => _DetailScreenState();
}

class _DetailScreenState extends State<DetailScreen> {
  MetaDetail? _meta;
  bool _isLoading = true;
  int _selectedSeason = 1;
  String _selectedTab = 'Episodes';
  bool _synopsisExpanded = false;

  @override
  void initState() {
    super.initState();
    _loadMeta();
  }

  Future<void> _loadMeta() async {
    final controller = context.read<AppController>();
    final fetched = await controller.fetchMetaDetail(widget.type, widget.metaId);
    if (!mounted) return;
    final seasons = (fetched?.videos ?? const <MetaVideo>[])
        .map((v) => v.season)
        .toSet()
        .toList()
      ..sort();
    setState(() {
      _meta = fetched;
      if (seasons.isNotEmpty) {
        _selectedSeason = seasons.firstWhere((s) => s > 0, orElse: () => seasons.first);
      }
      _isLoading = false;
    });

    if (widget.autoOpenSources && fetched != null) {
      WidgetsBinding.instance.addPostFrameCallback((_) {
        if (!mounted) return;
        final firstEp = fetched.isSeries
            ? fetched.videos
                .where((v) => v.season == _selectedSeason)
                .firstOrNull
            : null;
        _openStreamPicker(
          downloadMode: false,
          season: firstEp?.season,
          episode: firstEp?.episodeNumber,
          episodeTitle: firstEp?.displayTitle,
        );
      });
    }
  }

  void _openTrailer(MetaDetail detail) {
    final ytId = detail.trailerYoutubeId;
    final url = ytId != null
        ? 'https://www.youtube.com/watch?v=$ytId'
        : 'https://www.youtube.com/results?search_query=${Uri.encodeComponent('${detail.name} ${detail.displayYear} official trailer')}';
    NativeSystemBridge.openUrl(url);
  }

  void _playOffline(MetaDetail detail, DownloadRecord rec, List<MetaVideo> allEpisodes) {
    final history = context.read<AppController>().watchHistory;
    final hist = history
        .where((h) =>
            h.metaId == detail.id &&
            h.season == rec.season &&
            h.episode == rec.episode)
        .firstOrNull;
    widget.onOpenPlayer(
      PlayerLaunchArgs(
        metaId: detail.id,
        type: detail.type,
        title: detail.name,
        poster: detail.poster,
        backdrop: detail.background,
        season: rec.season,
        episode: rec.episode,
        episodeTitle: rec.episodeTitle,
        startPositionMs:
            (hist != null && !hist.completed) ? hist.positionMs : 0,
        isOffline: true,
        episodes: allEpisodes,
        offlineRecord: rec,
      ),
    );
  }

  void _openStreamPicker({
    required bool downloadMode,
    int? season,
    int? episode,
    String? episodeTitle,
  }) {
    final detail = _meta;
    if (detail == null) return;
    final allEpisodes = List<MetaVideo>.from(detail.videos)
      ..sort((a, b) {
        final sCmp = a.season.compareTo(b.season);
        return sCmp != 0 ? sCmp : a.episodeNumber.compareTo(b.episodeNumber);
      });

    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: CineColors.surfaceDark,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
      ),
      builder: (sheetCtx) {
        return _StreamPickerSheet(
          detail: detail,
          downloadMode: downloadMode,
          season: season,
          episode: episode,
          episodeTitle: episodeTitle,
          allEpisodes: allEpisodes,
          onPlayStream: (stream, allStreams) {
            Navigator.of(sheetCtx).pop();
            final history = context.read<AppController>().watchHistory;
            final hist = history
                .where((h) =>
                    h.metaId == detail.id &&
                    h.season == season &&
                    h.episode == episode)
                .firstOrNull;
            widget.onOpenPlayer(
              PlayerLaunchArgs(
                metaId: detail.id,
                type: detail.type,
                title: detail.name,
                poster: detail.poster,
                backdrop: detail.background,
                season: season,
                episode: episode,
                episodeTitle: episodeTitle,
                startPositionMs:
                    (hist != null && !hist.completed) ? hist.positionMs : 0,
                isOffline: false,
                selectedStream: stream,
                allStreams: allStreams,
                episodes: allEpisodes,
              ),
            );
          },
          onDownloadStream: (stream) async {
            Navigator.of(sheetCtx).pop();
            final controller = context.read<AppController>();
            final epObj = allEpisodes
                .where((v) =>
                    v.season == season && v.episodeNumber == episode)
                .firstOrNull;
            final ok = await controller.enqueueDownload(
              metaId: detail.id,
              type: detail.type,
              title: detail.name,
              episodeTitle: episodeTitle,
              season: season,
              episode: episode,
              poster: detail.poster,
              thumbnail: epObj?.thumbnail ?? detail.background ?? detail.poster,
              stream: stream,
            );
            if (!mounted) return;
            ScaffoldMessenger.of(context).showSnackBar(
              SnackBar(
                content: Text(
                  ok
                      ? 'Queued download in CineStream Vault'
                      : 'Torrent streams cannot be saved offline; choose a direct/HLS stream.',
                ),
                backgroundColor:
                    ok ? CineColors.surfaceElevated : CineColors.errorRed,
              ),
            );
          },
        );
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    final controller = context.watch<AppController>();
    final watchlistIds = controller.watchlistIds;
    final history = controller.watchHistory;
    final downloads = controller.downloads;
    final topPad = MediaQuery.of(context).padding.top;

    if (_isLoading) {
      return const Scaffold(
        backgroundColor: CineColors.obsidianBg,
        body: Center(
          child: CircularProgressIndicator(color: CineColors.accentBright),
        ),
      );
    }

    final detail =
        _meta ?? MetaDetail(id: widget.metaId, type: widget.type, name: 'Unknown Title');
    final isInList = watchlistIds.contains(detail.id);

    final allEpisodes = List<MetaVideo>.from(detail.videos)
      ..sort((a, b) {
        final sCmp = a.season.compareTo(b.season);
        return sCmp != 0 ? sCmp : a.episodeNumber.compareTo(b.episodeNumber);
      });
    final seasons = allEpisodes.map((v) => v.season).toSet().toList()..sort();
    final seasonEpisodes =
        allEpisodes.where((v) => v.season == _selectedSeason).toList();

    final recentHistory = history
        .where((h) => h.metaId == detail.id && !h.completed)
        .firstOrNull;

    final int? targetSeason = detail.isSeries
        ? (recentHistory?.season ??
            seasonEpisodes.firstOrNull?.season ??
            1)
        : null;
    final int? targetEpisode = detail.isSeries
        ? (recentHistory?.episode ??
            seasonEpisodes.firstOrNull?.episodeNumber ??
            1)
        : null;
    final targetEpObj = allEpisodes
        .where((v) =>
            v.season == targetSeason && v.episodeNumber == targetEpisode)
        .firstOrNull;

    final primaryDlId = AppController.makeDownloadId(
        detail.id, targetSeason, targetEpisode);
    final primaryDownload =
        downloads.where((d) => d.downloadId == primaryDlId).firstOrNull;
    final isOfflineReady = primaryDownload?.status == DownloadStatus.completed;

    final String ctaLabel;
    if (isOfflineReady) {
      ctaLabel = 'Play Offline';
    } else if (recentHistory != null &&
        detail.isSeries &&
        recentHistory.season != null &&
        recentHistory.episode != null) {
      ctaLabel =
          'Resume S${recentHistory.season} · E${recentHistory.episode}';
    } else if (recentHistory != null) {
      ctaLabel = 'Resume Watching';
    } else {
      ctaLabel = 'Watch Now';
    }

    return Scaffold(
      backgroundColor: CineColors.obsidianBg,
      body: CustomScrollView(
        slivers: [
          // Edge-to-Edge Hero Header
          SliverToBoxAdapter(
            child: SizedBox(
              height: 410,
              child: Stack(
                fit: StackFit.expand,
                children: [
                  CineCachedImage(
                    url: detail.background ?? detail.poster,
                    fallbackTitle: detail.name,
                  ),
                  Container(
                    decoration: const BoxDecoration(
                      gradient: CineGradients.heroBackdrop,
                    ),
                  ),
                  // Top Glass Buttons
                  Positioned(
                    top: topPad + 10,
                    left: 16,
                    right: 16,
                    child: Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        GlassIconButton(
                          icon: Icons.arrow_back_rounded,
                          tooltip: 'Back',
                          onPressed: () => Navigator.of(context).pop(),
                        ),
                        GlassIconButton(
                          icon: isInList
                              ? Icons.bookmark_rounded
                              : Icons.bookmark_border_rounded,
                          tooltip: 'Bookmark',
                          tint: isInList
                              ? CineColors.accentBright
                              : Colors.white,
                          onPressed: () {
                            controller.toggleWatchlist(
                              WatchlistItem(
                                id: detail.id,
                                type: detail.type,
                                name: detail.name,
                                poster: detail.poster,
                                background: detail.background,
                                imdbRating: detail.imdbRating,
                                year: detail.displayYear,
                              ),
                            );
                          },
                        ),
                      ],
                    ),
                  ),

                  // Centered Trailer Pill
                  if (detail.trailerYoutubeId != null)
                    Center(
                      child: InkWell(
                        borderRadius: BorderRadius.circular(24),
                        onTap: () => _openTrailer(detail),
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                              horizontal: 16, vertical: 9),
                          decoration: BoxDecoration(
                            color: CineColors.glassBg,
                            borderRadius: BorderRadius.circular(24),
                            border: Border.all(color: CineColors.glassBorder),
                          ),
                          child: const Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Icon(Icons.play_arrow_rounded,
                                  color: Colors.white, size: 18),
                              SizedBox(width: 4),
                              Text(
                                'Trailer',
                                style: TextStyle(
                                  fontSize: 14,
                                  fontWeight: FontWeight.w700,
                                  color: Colors.white,
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ),

                  // Bottom Metadata & Title
                  Positioned(
                    left: 16,
                    right: 16,
                    bottom: 14,
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Wrap(
                          spacing: 6,
                          runSpacing: 6,
                          children: [
                            BadgePill(
                              text: detail.isSeries ? 'SERIES' : 'MOVIE',
                              bgColor:
                                  CineColors.skyAccent.withValues(alpha: 0.22),
                              textColor: CineColors.skyAccent,
                            ),
                            if (detail.imdbRating != null &&
                                detail.imdbRating!.isNotEmpty &&
                                detail.imdbRating != 'N/A')
                              BadgePill(
                                text: 'IMDb ${detail.imdbRating}',
                                bgColor:
                                    CineColors.goldBadge.withValues(alpha: 0.22),
                                textColor: CineColors.goldBadge,
                              ),
                            if (detail.displayYear.isNotEmpty)
                              BadgePill(
                                text: detail.displayYear,
                                bgColor: CineColors.surfaceElevated,
                                textColor: CineColors.textSecondary,
                              ),
                            if (detail.runtime != null)
                              BadgePill(
                                text: detail.runtime!,
                                bgColor: CineColors.surfaceElevated,
                                textColor: CineColors.textSecondary,
                              ),
                            if (isOfflineReady)
                              BadgePill(
                                text: 'OFFLINE READY',
                                bgColor: CineColors.emeraldBadge
                                    .withValues(alpha: 0.22),
                                textColor: CineColors.emeraldBadge,
                              ),
                          ],
                        ),
                        const SizedBox(height: 8),
                        Text(
                          detail.name,
                          maxLines: 2,
                          overflow: TextOverflow.ellipsis,
                          style: Theme.of(context).textTheme.displaySmall,
                        ),
                        if (detail.genres.isNotEmpty) ...[
                          const SizedBox(height: 4),
                          Text(
                            detail.genres.join(' • '),
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: const TextStyle(
                              fontSize: 13,
                              color: CineColors.textSecondary,
                            ),
                          ),
                        ],
                      ],
                    ),
                  ),
                ],
              ),
            ),
          ),

          // Primary CTA + Inline Download Card + 4-Tile Action Bar
          SliverToBoxAdapter(
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 16),
              child: Column(
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: InkWell(
                          borderRadius: BorderRadius.circular(14),
                          onTap: () {
                            if (isOfflineReady && primaryDownload != null) {
                              _playOffline(
                                  detail, primaryDownload, allEpisodes);
                            } else {
                              _openStreamPicker(
                                downloadMode: false,
                                season: targetSeason,
                                episode: targetEpisode,
                                episodeTitle: targetEpObj?.displayTitle,
                              );
                            }
                          },
                          child: Container(
                            height: 50,
                            decoration: BoxDecoration(
                              borderRadius: BorderRadius.circular(14),
                              color: isOfflineReady
                                  ? const Color(0xFF059669)
                                  : null,
                              gradient: isOfflineReady
                                  ? null
                                  : CineGradients.primary,
                            ),
                            alignment: Alignment.center,
                            child: Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                const Icon(Icons.play_arrow_rounded,
                                    color: Colors.white),
                                const SizedBox(width: 6),
                                Text(
                                  ctaLabel,
                                  style: const TextStyle(
                                    fontSize: 15,
                                    fontWeight: FontWeight.w800,
                                    color: Colors.white,
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ),
                      ),
                      if (isOfflineReady) ...[
                        const SizedBox(width: 10),
                        InkWell(
                          borderRadius: BorderRadius.circular(14),
                          onTap: () => _openStreamPicker(
                            downloadMode: false,
                            season: targetSeason,
                            episode: targetEpisode,
                            episodeTitle: targetEpObj?.displayTitle,
                          ),
                          child: Container(
                            height: 50,
                            padding:
                                const EdgeInsets.symmetric(horizontal: 18),
                            decoration: BoxDecoration(
                              color: CineColors.surfaceElevated,
                              borderRadius: BorderRadius.circular(14),
                              border:
                                  Border.all(color: CineColors.glassBorder),
                            ),
                            alignment: Alignment.center,
                            child: const Text(
                              'Stream',
                              style: TextStyle(
                                fontSize: 15,
                                fontWeight: FontWeight.w600,
                                color: Colors.white,
                              ),
                            ),
                          ),
                        ),
                      ],
                    ],
                  ),
                  const SizedBox(height: 10),

                  _DetailDownloadCard(
                    record: primaryDownload,
                    defaultLabel: (detail.isSeries &&
                            targetSeason != null &&
                            targetEpisode != null)
                        ? 'Download S${targetSeason.toString().padLeft(2, '0')}E${targetEpisode.toString().padLeft(2, '0')} In-App'
                        : 'Download Inside App',
                    onStartDownload: () => _openStreamPicker(
                      downloadMode: true,
                      season: targetSeason,
                      episode: targetEpisode,
                      episodeTitle: targetEpObj?.displayTitle,
                    ),
                    onPause: () {
                      if (primaryDownload != null) {
                        controller.pauseDownload(primaryDownload.downloadId);
                      }
                    },
                    onResume: () {
                      if (primaryDownload != null) {
                        controller.resumeDownload(primaryDownload.downloadId);
                      }
                    },
                    onRetry: () {
                      if (primaryDownload != null) {
                        controller.retryDownload(primaryDownload);
                      }
                    },
                    onDelete: () {
                      if (primaryDownload != null) {
                        controller.deleteDownload(primaryDownload.downloadId);
                      }
                    },
                  ),
                  const SizedBox(height: 12),

                  Row(
                    children: [
                      Expanded(
                        child: _SecondaryActionTile(
                          icon: isInList
                              ? Icons.check_rounded
                              : Icons.add_rounded,
                          label: isInList ? 'In My List' : 'My List',
                          tint: isInList
                              ? CineColors.emeraldBadge
                              : Colors.white,
                          onTap: () {
                            controller.toggleWatchlist(
                              WatchlistItem(
                                id: detail.id,
                                type: detail.type,
                                name: detail.name,
                                poster: detail.poster,
                                background: detail.background,
                                imdbRating: detail.imdbRating,
                                year: detail.displayYear,
                              ),
                            );
                          },
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: _SecondaryActionTile(
                          icon: Icons.videocam_rounded,
                          label: 'Trailer',
                          onTap: () => _openTrailer(detail),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: _SecondaryActionTile(
                          icon: Icons.tune_rounded,
                          label: 'Sources',
                          onTap: () => _openStreamPicker(
                            downloadMode: false,
                            season: targetSeason,
                            episode: targetEpisode,
                            episodeTitle: targetEpObj?.displayTitle,
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: _SecondaryActionTile(
                          icon: Icons.share_rounded,
                          label: 'Share',
                          onTap: () {
                            NativeSystemBridge.shareText(
                              'Watch ${detail.name} (${detail.displayYear}) on CineStream!',
                              subject: detail.name,
                            );
                          },
                        ),
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ),

          // Series Segmented Tabs
          if (detail.isSeries && allEpisodes.isNotEmpty)
            SliverToBoxAdapter(
              child: Padding(
                padding:
                    const EdgeInsets.symmetric(horizontal: 16, vertical: 16),
                child: Container(
                  padding: const EdgeInsets.all(4),
                  decoration: BoxDecoration(
                    color: CineColors.surfaceDark,
                    borderRadius: BorderRadius.circular(14),
                    border: Border.all(color: CineColors.glassBorder),
                  ),
                  child: Row(
                    children: ['Episodes', 'Overview & Cast'].map((tab) {
                      final active = tab == _selectedTab;
                      return Expanded(
                        child: InkWell(
                          borderRadius: BorderRadius.circular(10),
                          onTap: () => setState(() => _selectedTab = tab),
                          child: AnimatedContainer(
                            duration: const Duration(milliseconds: 180),
                            padding: const EdgeInsets.symmetric(vertical: 10),
                            decoration: BoxDecoration(
                              color: active
                                  ? CineColors.accent
                                  : Colors.transparent,
                              borderRadius: BorderRadius.circular(10),
                            ),
                            alignment: Alignment.center,
                            child: Text(
                              tab,
                              style: TextStyle(
                                fontSize: 14,
                                fontWeight: FontWeight.w700,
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
                ),
              ),
            )
          else
            const SliverToBoxAdapter(child: SizedBox(height: 16)),

          if (detail.isSeries &&
              allEpisodes.isNotEmpty &&
              _selectedTab == 'Episodes') ...[
            SliverToBoxAdapter(
              child: Padding(
                padding:
                    const EdgeInsets.symmetric(horizontal: 16, vertical: 4),
                child: Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    PopupMenuButton<int>(
                      color: CineColors.surfaceDark,
                      initialValue: _selectedSeason,
                      onSelected: (s) => setState(() => _selectedSeason = s),
                      itemBuilder: (context) => seasons
                          .map(
                            (s) => PopupMenuItem<int>(
                              value: s,
                              child: Text(
                                s == 0 ? 'Specials' : 'Season $s',
                                style: const TextStyle(color: Colors.white),
                              ),
                            ),
                          )
                          .toList(),
                      child: Container(
                        padding: const EdgeInsets.symmetric(
                            horizontal: 14, vertical: 8),
                        decoration: BoxDecoration(
                          color: CineColors.surfaceElevated,
                          borderRadius: BorderRadius.circular(12),
                          border: Border.all(color: CineColors.glassBorder),
                        ),
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            Text(
                              _selectedSeason == 0
                                  ? 'Specials'
                                  : 'Season $_selectedSeason',
                              style: Theme.of(context).textTheme.titleMedium,
                            ),
                            const SizedBox(width: 6),
                            const Icon(Icons.keyboard_arrow_down_rounded,
                                color: Colors.white),
                          ],
                        ),
                      ),
                    ),
                    Text(
                      '${seasonEpisodes.length} episodes',
                      style: const TextStyle(
                        fontSize: 12,
                        fontWeight: FontWeight.w600,
                        color: CineColors.textMuted,
                      ),
                    ),
                  ],
                ),
              ),
            ),
            const SliverToBoxAdapter(child: SizedBox(height: 8)),
            SliverPadding(
              padding: const EdgeInsets.symmetric(horizontal: 16),
              sliver: SliverList(
                delegate: SliverChildBuilderDelegate(
                  (context, idx) {
                    final ep = seasonEpisodes[idx];
                    final epDlId = AppController.makeDownloadId(
                        detail.id, ep.season, ep.episodeNumber);
                    final epDl = downloads
                        .where((d) => d.downloadId == epDlId)
                        .firstOrNull;
                    final epHist = history
                        .where((h) =>
                            h.metaId == detail.id &&
                            h.season == ep.season &&
                            h.episode == ep.episodeNumber)
                        .firstOrNull;
                    return Padding(
                      padding: const EdgeInsets.only(bottom: 10),
                      child: _EpisodeDetailCard(
                        episode: ep,
                        fallbackBackdrop: detail.background ?? detail.poster,
                        history: epHist,
                        download: epDl,
                        onPlay: () {
                          if (epDl?.status == DownloadStatus.completed) {
                            _playOffline(detail, epDl!, allEpisodes);
                          } else {
                            _openStreamPicker(
                              downloadMode: false,
                              season: ep.season,
                              episode: ep.episodeNumber,
                              episodeTitle: ep.displayTitle,
                            );
                          }
                        },
                        onDownload: () => _openStreamPicker(
                          downloadMode: true,
                          season: ep.season,
                          episode: ep.episodeNumber,
                          episodeTitle: ep.displayTitle,
                        ),
                        onPause: () {
                          if (epDl != null) {
                            controller.pauseDownload(epDl.downloadId);
                          }
                        },
                        onResume: () {
                          if (epDl != null) {
                            controller.resumeDownload(epDl.downloadId);
                          }
                        },
                        onRetry: () {
                          if (epDl != null) {
                            controller.retryDownload(epDl);
                          }
                        },
                      ),
                    );
                  },
                  childCount: seasonEpisodes.length,
                ),
              ),
            ),
          ] else
            SliverToBoxAdapter(
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    if (detail.description != null &&
                        detail.description!.isNotEmpty) ...[
                      Container(
                        width: double.infinity,
                        padding: const EdgeInsets.all(14),
                        decoration: BoxDecoration(
                          color: CineColors.surfaceDark,
                          borderRadius: BorderRadius.circular(16),
                          border: Border.all(color: CineColors.glassBorder),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text('Synopsis',
                                style: Theme.of(context).textTheme.titleMedium),
                            const SizedBox(height: 6),
                            Text(
                              detail.description!,
                              maxLines: _synopsisExpanded ? 50 : 4,
                              overflow: TextOverflow.ellipsis,
                              style: Theme.of(context).textTheme.bodyMedium,
                            ),
                            if (detail.description!.length > 160) ...[
                              const SizedBox(height: 6),
                              InkWell(
                                onTap: () => setState(
                                    () => _synopsisExpanded = !_synopsisExpanded),
                                child: Text(
                                  _synopsisExpanded ? 'Show less' : 'Read more',
                                  style: const TextStyle(
                                    fontSize: 12,
                                    fontWeight: FontWeight.w700,
                                    color: CineColors.skyAccent,
                                  ),
                                ),
                              ),
                            ],
                          ],
                        ),
                      ),
                      const SizedBox(height: 16),
                    ],
                    if (detail.resolvedCast().isNotEmpty) ...[
                      Text('Top Cast',
                          style: Theme.of(context).textTheme.titleLarge),
                      const SizedBox(height: 10),
                      SizedBox(
                        height: 112,
                        child: ListView.separated(
                          scrollDirection: Axis.horizontal,
                          itemCount: detail.resolvedCast().take(15).length,
                          separatorBuilder: (_, _) =>
                              const SizedBox(width: 10),
                          itemBuilder: (context, idx) {
                            final member = detail.resolvedCast()[idx];
                            return _CastPill(member: member);
                          },
                        ),
                      ),
                      const SizedBox(height: 16),
                    ],
                    _MetadataInfoTable(detail: detail),
                  ],
                ),
              ),
            ),

          const SliverToBoxAdapter(child: SizedBox(height: 36)),
        ],
      ),
    );
  }
}

class _SecondaryActionTile extends StatelessWidget {
  final IconData icon;
  final String label;
  final VoidCallback onTap;
  final Color tint;

  const _SecondaryActionTile({
    required this.icon,
    required this.label,
    required this.onTap,
    this.tint = Colors.white,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      borderRadius: BorderRadius.circular(14),
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 11),
        decoration: BoxDecoration(
          color: CineColors.surfaceDark,
          borderRadius: BorderRadius.circular(14),
          border: Border.all(color: CineColors.glassBorder),
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, color: tint, size: 20),
            const SizedBox(height: 4),
            Text(
              label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(
                fontSize: 11,
                fontWeight: FontWeight.w600,
                color: CineColors.textSecondary,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _DetailDownloadCard extends StatelessWidget {
  final DownloadRecord? record;
  final String defaultLabel;
  final VoidCallback onStartDownload;
  final VoidCallback onPause;
  final VoidCallback onResume;
  final VoidCallback onRetry;
  final VoidCallback onDelete;

  const _DetailDownloadCard({
    required this.record,
    required this.defaultLabel,
    required this.onStartDownload,
    required this.onPause,
    required this.onResume,
    required this.onRetry,
    required this.onDelete,
  });

  @override
  Widget build(BuildContext context) {
    final rec = record;
    if (rec == null) {
      return InkWell(
        borderRadius: BorderRadius.circular(14),
        onTap: onStartDownload,
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          decoration: BoxDecoration(
            color: CineColors.surfaceDark,
            borderRadius: BorderRadius.circular(14),
            border: Border.all(color: CineColors.glassBorder),
          ),
          child: Row(
            children: [
              const Icon(Icons.download_rounded,
                  color: CineColors.skyAccent, size: 20),
              const SizedBox(width: 10),
              Expanded(
                child: Text(
                  defaultLabel,
                  style: const TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                    color: CineColors.textPrimary,
                  ),
                ),
              ),
              const Text(
                'Vault',
                style: TextStyle(
                  fontSize: 11.5,
                  fontWeight: FontWeight.w700,
                  color: CineColors.skyAccent,
                ),
              ),
            ],
          ),
        ),
      );
    }

    final pct = (rec.percent / 100.0).clamp(0.0, 1.0);
    return Container(
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: CineColors.surfaceDark,
        borderRadius: BorderRadius.circular(14),
        border: Border.all(color: CineColors.glassBorder),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      switch (rec.status) {
                        DownloadStatus.completed => 'Saved Offline in Vault',
                        DownloadStatus.downloading =>
                          'Downloading • ${rec.percent.toInt()}%',
                        DownloadStatus.paused =>
                          'Paused • ${rec.percent.toInt()}%',
                        DownloadStatus.failed => 'Download Failed',
                        DownloadStatus.queued => 'Queued for Download',
                      },
                      style: const TextStyle(
                        fontSize: 13.5,
                        fontWeight: FontWeight.w700,
                        color: CineColors.textPrimary,
                      ),
                    ),
                    Text(
                      '${rec.qualityLabel} • ${StremioClient.formatBytes(rec.downloadedBytes)}${rec.speedBytesPerSec > 0 ? ' • ${StremioClient.formatBytes(rec.speedBytesPerSec)}/s' : ''}',
                      style: const TextStyle(
                        fontSize: 11.5,
                        color: CineColors.textMuted,
                      ),
                    ),
                  ],
                ),
              ),
              if (rec.status == DownloadStatus.downloading ||
                  rec.status == DownloadStatus.queued)
                IconButton(
                  icon: const Icon(Icons.pause_rounded,
                      color: CineColors.skyAccent),
                  onPressed: onPause,
                ),
              if (rec.status == DownloadStatus.paused)
                IconButton(
                  icon: const Icon(Icons.play_arrow_rounded,
                      color: CineColors.skyAccent),
                  onPressed: onResume,
                ),
              if (rec.status == DownloadStatus.failed)
                IconButton(
                  icon: const Icon(Icons.refresh_rounded,
                      color: CineColors.goldBadge),
                  onPressed: onRetry,
                ),
              IconButton(
                icon: const Icon(Icons.delete_outline_rounded,
                    color: CineColors.coralAccent),
                onPressed: onDelete,
              ),
            ],
          ),
          if (rec.status != DownloadStatus.completed) ...[
            const SizedBox(height: 4),
            ClipRRect(
              borderRadius: BorderRadius.circular(4),
              child: LinearProgressIndicator(
                value: pct,
                minHeight: 4,
                backgroundColor: CineColors.surfaceHighlight,
                valueColor: const AlwaysStoppedAnimation<Color>(
                    CineColors.skyAccent),
              ),
            ),
          ],
        ],
      ),
    );
  }
}

class _EpisodeDetailCard extends StatelessWidget {
  final MetaVideo episode;
  final String? fallbackBackdrop;
  final WatchHistoryItem? history;
  final DownloadRecord? download;
  final VoidCallback onPlay;
  final VoidCallback onDownload;
  final VoidCallback onPause;
  final VoidCallback onResume;
  final VoidCallback onRetry;

  const _EpisodeDetailCard({
    required this.episode,
    required this.fallbackBackdrop,
    required this.history,
    required this.download,
    required this.onPlay,
    required this.onDownload,
    required this.onPause,
    required this.onResume,
    required this.onRetry,
  });

  @override
  Widget build(BuildContext context) {
    final dl = download;
    final progress = history?.progressFraction ?? 0.0;
    return InkWell(
      borderRadius: BorderRadius.circular(14),
      onTap: onPlay,
      child: Container(
        padding: const EdgeInsets.all(10),
        decoration: BoxDecoration(
          color: CineColors.surfaceDark,
          borderRadius: BorderRadius.circular(14),
          border: Border.all(color: CineColors.glassBorder),
        ),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            SizedBox(
              width: 124,
              child: AspectRatio(
                aspectRatio: 16 / 9,
                child: ClipRRect(
                  borderRadius: BorderRadius.circular(10),
                  child: Stack(
                    fit: StackFit.expand,
                    children: [
                      CineCachedImage(
                        url: episode.thumbnail ?? fallbackBackdrop,
                        fallbackTitle: 'E${episode.episodeNumber}',
                      ),
                      Center(
                        child: Container(
                          width: 30,
                          height: 30,
                          decoration: const BoxDecoration(
                            color: CineColors.glassBg,
                            shape: BoxShape.circle,
                          ),
                          child: const Icon(Icons.play_arrow_rounded,
                              color: Colors.white, size: 18),
                        ),
                      ),
                      if (progress > 0.02)
                        Positioned(
                          left: 0,
                          right: 0,
                          bottom: 0,
                          child: LinearProgressIndicator(
                            value: progress,
                            minHeight: 3,
                            backgroundColor: Colors.white24,
                            valueColor: const AlwaysStoppedAnimation<Color>(
                                CineColors.accentBright),
                          ),
                        ),
                    ],
                  ),
                ),
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Text(
                        'E${episode.episodeNumber}',
                        style: const TextStyle(
                          fontSize: 11.5,
                          fontWeight: FontWeight.w800,
                          color: CineColors.skyAccent,
                        ),
                      ),
                      if (history?.completed == true) ...[
                        const SizedBox(width: 6),
                        const Icon(Icons.check_circle_rounded,
                            size: 13, color: CineColors.emeraldBadge),
                      ],
                    ],
                  ),
                  const SizedBox(height: 2),
                  Text(
                    episode.displayTitle,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      fontSize: 13.5,
                      fontWeight: FontWeight.w700,
                      color: CineColors.textPrimary,
                    ),
                  ),
                  if (episode.displayOverview.isNotEmpty) ...[
                    const SizedBox(height: 3),
                    Text(
                      episode.displayOverview,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontSize: 11.5,
                        color: CineColors.textMuted,
                      ),
                    ),
                  ],
                ],
              ),
            ),
            const SizedBox(width: 6),
            _buildTrailingAction(dl),
          ],
        ),
      ),
    );
  }

  Widget _buildTrailingAction(DownloadRecord? dl) {
    if (dl == null) {
      return IconButton(
        icon: const Icon(Icons.download_for_offline_outlined,
            color: CineColors.textSecondary, size: 22),
        onPressed: onDownload,
      );
    }
    switch (dl.status) {
      case DownloadStatus.completed:
        return IconButton(
          icon: const Icon(Icons.check_circle_rounded,
              color: CineColors.emeraldBadge, size: 22),
          onPressed: onPlay,
        );
      case DownloadStatus.downloading:
      case DownloadStatus.queued:
        return IconButton(
          icon: const Icon(Icons.pause_circle_outline_rounded,
              color: CineColors.skyAccent, size: 22),
          onPressed: onPause,
        );
      case DownloadStatus.paused:
        return IconButton(
          icon: const Icon(Icons.play_circle_outline_rounded,
              color: CineColors.skyAccent, size: 22),
          onPressed: onResume,
        );
      case DownloadStatus.failed:
        return IconButton(
          icon: const Icon(Icons.refresh_rounded,
              color: CineColors.goldBadge, size: 22),
          onPressed: onRetry,
        );
    }
  }
}

class _CastPill extends StatelessWidget {
  final CastMember member;
  const _CastPill({required this.member});

  @override
  Widget build(BuildContext context) {
    return Container(
      width: 92,
      padding: const EdgeInsets.all(8),
      decoration: BoxDecoration(
        color: CineColors.surfaceDark,
        borderRadius: BorderRadius.circular(14),
        border: Border.all(color: CineColors.glassBorder),
      ),
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          ClipOval(
            child: SizedBox(
              width: 48,
              height: 48,
              child: member.photo != null
                  ? CineCachedImage(
                      url: member.photo,
                      fallbackTitle: member.name,
                    )
                  : Container(
                      color: CineColors.surfaceElevated,
                      alignment: Alignment.center,
                      child: Text(
                        member.name.isNotEmpty ? member.name[0] : '?',
                        style: const TextStyle(
                          fontWeight: FontWeight.w800,
                          color: CineColors.textPrimary,
                        ),
                      ),
                    ),
            ),
          ),
          const SizedBox(height: 6),
          Text(
            member.name,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            textAlign: TextAlign.center,
            style: const TextStyle(
              fontSize: 11,
              fontWeight: FontWeight.w700,
              color: CineColors.textPrimary,
            ),
          ),
          if (member.character != null)
            Text(
              member.character!,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              textAlign: TextAlign.center,
              style: const TextStyle(
                fontSize: 10,
                color: CineColors.textMuted,
              ),
            ),
        ],
      ),
    );
  }
}

class _MetadataInfoTable extends StatelessWidget {
  final MetaDetail detail;
  const _MetadataInfoTable({required this.detail});

  @override
  Widget build(BuildContext context) {
    final rows = <(String, String)>[
      if (detail.director.isNotEmpty)
        ('Director', detail.director.join(', ')),
      if (detail.writer.isNotEmpty) ('Writers', detail.writer.join(', ')),
      if (detail.country != null) ('Country', detail.country!),
      if (detail.awards != null) ('Awards', detail.awards!),
    ];
    if (rows.isEmpty) return const SizedBox.shrink();

    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: CineColors.surfaceDark,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: CineColors.glassBorder),
      ),
      child: Column(
        children: rows.map((entry) {
          return Padding(
            padding: const EdgeInsets.symmetric(vertical: 4),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                SizedBox(
                  width: 82,
                  child: Text(
                    entry.$1,
                    style: const TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w600,
                      color: CineColors.textMuted,
                    ),
                  ),
                ),
                Expanded(
                  child: Text(
                    entry.$2,
                    style: const TextStyle(
                      fontSize: 13,
                      color: CineColors.textPrimary,
                    ),
                  ),
                ),
              ],
            ),
          );
        }).toList(),
      ),
    );
  }
}

class _StreamPickerSheet extends StatefulWidget {
  final MetaDetail detail;
  final bool downloadMode;
  final int? season;
  final int? episode;
  final String? episodeTitle;
  final List<MetaVideo> allEpisodes;
  final void Function(ResolvedStream selected, List<ResolvedStream> all)
      onPlayStream;
  final ValueChanged<ResolvedStream> onDownloadStream;

  const _StreamPickerSheet({
    required this.detail,
    required this.downloadMode,
    this.season,
    this.episode,
    this.episodeTitle,
    required this.allEpisodes,
    required this.onPlayStream,
    required this.onDownloadStream,
  });

  @override
  State<_StreamPickerSheet> createState() => _StreamPickerSheetState();
}

class _StreamPickerSheetState extends State<_StreamPickerSheet> {
  StreamSubscription<StreamSearchState>? _sub;
  StreamSearchState _state = const StreamSearchState(isSearching: true);
  String _qualityFilter = 'All';

  @override
  void initState() {
    super.initState();
    _startSearch();
  }

  void _startSearch() {
    _sub?.cancel();
    final controller = context.read<AppController>();
    _sub = controller
        .searchStreams(
      metaId: widget.detail.id,
      type: widget.detail.type,
      season: widget.season,
      episode: widget.episode,
      meta: widget.detail,
    )
        .listen((s) {
      if (!mounted) return;
      setState(() => _state = s);
    });
  }

  @override
  void dispose() {
    _sub?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final streams = _state.streams.where((s) {
      if (widget.downloadMode && s.isTorrent) return false;
      switch (_qualityFilter) {
        case '4K':
          return s.quality == StreamQuality.uhd4k;
        case '1080p':
          return s.quality == StreamQuality.fhd1080p;
        case '720p':
          return s.quality == StreamQuality.hd720p;
        case 'Direct':
          return !s.isTorrent;
        case 'Torrent':
          return s.isTorrent;
        default:
          return true;
      }
    }).toList();

    final epSubtitle = (widget.season != null && widget.episode != null)
        ? 'S${widget.season.toString().padLeft(2, '0')}E${widget.episode.toString().padLeft(2, '0')}${widget.episodeTitle != null ? ' • ${widget.episodeTitle}' : ''}'
        : widget.detail.name;

    return DraggableScrollableSheet(
      initialChildSize: 0.72,
      minChildSize: 0.45,
      maxChildSize: 0.94,
      expand: false,
      builder: (context, scrollCtrl) {
        return Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Center(
                child: Container(
                  width: 38,
                  height: 4,
                  decoration: BoxDecoration(
                    color: CineColors.textMuted.withValues(alpha: 0.45),
                    borderRadius: BorderRadius.circular(2),
                  ),
                ),
              ),
              const SizedBox(height: 12),
              Row(
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          widget.downloadMode
                              ? 'Select Stream to Download'
                              : 'Select Stream Source',
                          style: Theme.of(context).textTheme.titleLarge,
                        ),
                        Text(
                          epSubtitle,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 12,
                            color: CineColors.textMuted,
                          ),
                        ),
                      ],
                    ),
                  ),
                  IconButton(
                    icon: const Icon(Icons.refresh_rounded,
                        color: CineColors.skyAccent),
                    onPressed: _startSearch,
                  ),
                ],
              ),
              const SizedBox(height: 8),

              // Scanning Progress Bar
              Row(
                children: [
                  if (_state.isSearching) ...[
                    const SizedBox(
                      width: 14,
                      height: 14,
                      child: CircularProgressIndicator(
                        strokeWidth: 2,
                        color: CineColors.accentBright,
                      ),
                    ),
                    const SizedBox(width: 8),
                  ],
                  Text(
                    _state.isSearching
                        ? 'Scanning sources (${_state.completedSources}/${_state.totalSources}) • ${streams.length} found'
                        : '${streams.length} stream${streams.length == 1 ? '' : 's'} ready',
                    style: const TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w600,
                      color: CineColors.skyAccent,
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 10),

              // Quality/Type Filters
              SizedBox(
                height: 34,
                child: ListView(
                  scrollDirection: Axis.horizontal,
                  children: (widget.downloadMode
                          ? ['All', '4K', '1080p', '720p']
                          : ['All', '4K', '1080p', '720p', 'Direct', 'Torrent'])
                      .map((f) {
                    final active = f == _qualityFilter;
                    return Padding(
                      padding: const EdgeInsets.only(right: 8),
                      child: InkWell(
                        borderRadius: BorderRadius.circular(18),
                        onTap: () => setState(() => _qualityFilter = f),
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                              horizontal: 12, vertical: 6),
                          decoration: BoxDecoration(
                            color: active
                                ? CineColors.accent
                                : CineColors.surfaceElevated,
                            borderRadius: BorderRadius.circular(18),
                            border: Border.all(color: CineColors.glassBorder),
                          ),
                          child: Text(
                            f,
                            style: TextStyle(
                              fontSize: 11.5,
                              fontWeight: FontWeight.w700,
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
              ),
              const SizedBox(height: 12),

              Expanded(
                child: streams.isEmpty
                    ? Center(
                        child: _state.isSearching
                            ? const Text(
                                'Fetching streams from HdHub, Pipe, and JS plugins...',
                                textAlign: TextAlign.center,
                                style: TextStyle(color: CineColors.textMuted),
                              )
                            : const EmptyState(
                                icon: Icons.cloud_off_rounded,
                                title: 'No Streams Found',
                                subtitle:
                                    'Try refreshing or enabling more addons and JS plugins in Settings.',
                              ),
                      )
                    : ListView.separated(
                        controller: scrollCtrl,
                        itemCount: streams.length,
                        separatorBuilder: (_, _) => const SizedBox(height: 10),
                        itemBuilder: (context, idx) {
                          final stream = streams[idx];
                          return InkWell(
                            borderRadius: BorderRadius.circular(14),
                            onTap: () {
                              if (widget.downloadMode) {
                                widget.onDownloadStream(stream);
                              } else {
                                widget.onPlayStream(stream, _state.streams);
                              }
                            },
                            child: Container(
                              padding: const EdgeInsets.all(12),
                              decoration: BoxDecoration(
                                color: CineColors.surfaceElevated,
                                borderRadius: BorderRadius.circular(14),
                                border:
                                    Border.all(color: CineColors.glassBorder),
                              ),
                              child: Row(
                                children: [
                                  Expanded(
                                    child: Column(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.start,
                                      children: [
                                        Wrap(
                                          spacing: 6,
                                          runSpacing: 4,
                                          children: [
                                            QualityBadge(
                                                quality: stream.quality),
                                            FormatBadge(format: stream.format),
                                            if (stream.languageTag != null)
                                              BadgePill(
                                                text: stream.languageTag!,
                                                bgColor: CineColors.accent
                                                    .withValues(alpha: 0.2),
                                                textColor:
                                                    CineColors.accentBright,
                                              ),
                                            if (stream.sizeLabel != null)
                                              BadgePill(
                                                text: stream.sizeLabel!,
                                                bgColor:
                                                    CineColors.surfaceHighlight,
                                                textColor:
                                                    CineColors.textSecondary,
                                              ),
                                            if (stream.subtitles.isNotEmpty)
                                              BadgePill(
                                                text:
                                                    '${stream.subtitles.length} SUB',
                                                bgColor: CineColors.emeraldBadge
                                                    .withValues(alpha: 0.2),
                                                textColor:
                                                    CineColors.emeraldBadge,
                                              ),
                                          ],
                                        ),
                                        const SizedBox(height: 6),
                                        Text(
                                          stream.title,
                                          maxLines: 1,
                                          overflow: TextOverflow.ellipsis,
                                          style: const TextStyle(
                                            fontSize: 13.5,
                                            fontWeight: FontWeight.w700,
                                            color: CineColors.textPrimary,
                                          ),
                                        ),
                                        if (stream.description.isNotEmpty) ...[
                                          const SizedBox(height: 2),
                                          Text(
                                            stream.description,
                                            maxLines: 2,
                                            overflow: TextOverflow.ellipsis,
                                            style: const TextStyle(
                                              fontSize: 11.5,
                                              color: CineColors.textMuted,
                                            ),
                                          ),
                                        ],
                                        const SizedBox(height: 4),
                                        Text(
                                          stream.providerName,
                                          style: const TextStyle(
                                            fontSize: 11,
                                            fontWeight: FontWeight.w700,
                                            color: CineColors.skyAccent,
                                          ),
                                        ),
                                      ],
                                    ),
                                  ),
                                  const SizedBox(width: 8),
                                  Container(
                                    width: 38,
                                    height: 38,
                                    decoration: BoxDecoration(
                                      gradient: widget.downloadMode
                                          ? null
                                          : CineGradients.primary,
                                      color: widget.downloadMode
                                          ? CineColors.skyAccent
                                              .withValues(alpha: 0.2)
                                          : null,
                                      shape: BoxShape.circle,
                                    ),
                                    child: Icon(
                                      widget.downloadMode
                                          ? Icons.download_rounded
                                          : Icons.play_arrow_rounded,
                                      color: widget.downloadMode
                                          ? CineColors.skyAccent
                                          : Colors.white,
                                      size: 22,
                                    ),
                                  ),
                                ],
                              ),
                            ),
                          );
                        },
                      ),
              ),
            ],
          ),
        );
      },
    );
  }
}
