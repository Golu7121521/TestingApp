import 'package:material_ui/material_ui.dart';
import 'package:provider/provider.dart';
import '../models/models.dart';
import '../services/stremio_client.dart';
import '../state/app_controller.dart';
import '../theme/cine_theme.dart';
import '../widgets/cine_components.dart';

class LibraryScreen extends StatefulWidget {
  final void Function(String type, String id) onOpenDetail;
  final ValueChanged<PlayerLaunchArgs> onOpenPlayer;

  const LibraryScreen({
    super.key,
    required this.onOpenDetail,
    required this.onOpenPlayer,
  });

  @override
  State<LibraryScreen> createState() => _LibraryScreenState();
}

class _LibraryScreenState extends State<LibraryScreen> {
  String _selectedTab = 'Downloads';

  void _confirmClearHistory(AppController controller) {
    showDialog<void>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Clear Watch History'),
        content: const Text(
          'Remove all watch progress and resume points across movies and series?',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(),
            child: const Text('Cancel'),
          ),
          TextButton(
            onPressed: () {
              controller.clearWatchHistory();
              Navigator.of(ctx).pop();
            },
            child: const Text(
              'Clear All',
              style: TextStyle(color: CineColors.coralAccent),
            ),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final controller = context.watch<AppController>();
    final downloads = controller.downloads;
    final watchlist = controller.watchlist;
    final history = controller.watchHistory;
    final vaultLabel = StremioClient.formatBytes(controller.vaultSizeBytes);
    final completedCount =
        downloads.where((d) => d.status == DownloadStatus.completed).length;
    final topPad = MediaQuery.of(context).padding.top;

    return Scaffold(
      backgroundColor: CineColors.obsidianBg,
      body: Padding(
        padding: EdgeInsets.fromLTRB(16, topPad + 12, 16, 0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text('Library',
                    style: Theme.of(context).textTheme.headlineLarge),
                BadgePill(
                  text: vaultLabel,
                  bgColor: CineColors.skyAccent.withValues(alpha: 0.2),
                  textColor: CineColors.skyAccent,
                ),
              ],
            ),
            const SizedBox(height: 14),

            // 3-Segment Switcher
            Container(
              padding: const EdgeInsets.all(4),
              decoration: BoxDecoration(
                color: CineColors.surfaceDark,
                borderRadius: BorderRadius.circular(14),
                border: Border.all(color: CineColors.glassBorder),
              ),
              child: Row(
                children: [
                  ('Downloads', downloads.length),
                  ('My List', watchlist.length),
                  ('History', history.length),
                ].map((entry) {
                  final active = entry.$1 == _selectedTab;
                  return Expanded(
                    child: InkWell(
                      borderRadius: BorderRadius.circular(10),
                      onTap: () => setState(() => _selectedTab = entry.$1),
                      child: AnimatedContainer(
                        duration: const Duration(milliseconds: 180),
                        padding: const EdgeInsets.symmetric(vertical: 9),
                        decoration: BoxDecoration(
                          color: active ? CineColors.accent : Colors.transparent,
                          borderRadius: BorderRadius.circular(10),
                        ),
                        alignment: Alignment.center,
                        child: Text(
                          '${entry.$1} (${entry.$2})',
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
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
            const SizedBox(height: 14),

            Expanded(
              child: switch (_selectedTab) {
                'Downloads' =>
                  _buildDownloadsTab(controller, downloads, completedCount, vaultLabel),
                'My List' => _buildWatchlistTab(controller, watchlist),
                _ => _buildHistoryTab(controller, history),
              },
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildDownloadsTab(
    AppController controller,
    List<DownloadRecord> downloads,
    int completedCount,
    String vaultLabel,
  ) {
    return Column(
      children: [
        Container(
          padding: const EdgeInsets.all(12),
          decoration: BoxDecoration(
            color: CineColors.surfaceDark,
            borderRadius: BorderRadius.circular(14),
            border: Border.all(color: CineColors.glassBorder),
          ),
          child: Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text('In-App Private Vault',
                        style: Theme.of(context).textTheme.titleMedium),
                    Text(
                      '$completedCount ready • $vaultLabel used',
                      style: const TextStyle(
                        fontSize: 11.5,
                        color: CineColors.textMuted,
                      ),
                    ),
                  ],
                ),
              ),
              InkWell(
                borderRadius: BorderRadius.circular(16),
                onTap: controller.pauseAllDownloads,
                child: Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                  decoration: BoxDecoration(
                    color: CineColors.surfaceElevated,
                    borderRadius: BorderRadius.circular(16),
                    border: Border.all(color: CineColors.glassBorder),
                  ),
                  child: const Text(
                    'Pause All',
                    style: TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w700,
                      color: Colors.white,
                    ),
                  ),
                ),
              ),
              const SizedBox(width: 6),
              InkWell(
                borderRadius: BorderRadius.circular(16),
                onTap: controller.resumeAllDownloads,
                child: Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                  decoration: BoxDecoration(
                    color: CineColors.skyAccent.withValues(alpha: 0.2),
                    borderRadius: BorderRadius.circular(16),
                  ),
                  child: const Text(
                    'Resume All',
                    style: TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w700,
                      color: CineColors.skyAccent,
                    ),
                  ),
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 12),
        Expanded(
          child: downloads.isEmpty
              ? const EmptyState(
                  icon: Icons.download_rounded,
                  title: 'No Offline Downloads',
                  subtitle:
                      'Downloaded movies and episodes appear here for zero-network playback.',
                )
              : ListView.separated(
                  padding: const EdgeInsets.only(bottom: 24),
                  itemCount: downloads.length,
                  separatorBuilder: (_, _) => const SizedBox(height: 10),
                  itemBuilder: (context, idx) {
                    final rec = downloads[idx];
                    return _DownloadItemCard(
                      record: rec,
                      onPlayOffline: () {
                        widget.onOpenPlayer(
                          PlayerLaunchArgs(
                            metaId: rec.metaId,
                            type: rec.type,
                            title: rec.title,
                            poster: rec.poster,
                            backdrop: rec.thumbnail,
                            season: rec.season,
                            episode: rec.episode,
                            episodeTitle: rec.episodeTitle,
                            isOffline: true,
                            offlineRecord: rec,
                          ),
                        );
                      },
                      onPause: () => controller.pauseDownload(rec.downloadId),
                      onResume: () => controller.resumeDownload(rec.downloadId),
                      onRetry: () => controller.retryDownload(rec),
                      onDelete: () => controller.deleteDownload(rec.downloadId),
                    );
                  },
                ),
        ),
      ],
    );
  }

  Widget _buildWatchlistTab(
    AppController controller,
    List<WatchlistItem> watchlist,
  ) {
    if (watchlist.isEmpty) {
      return const EmptyState(
        icon: Icons.bookmark_border_rounded,
        title: 'Your List Is Empty',
        subtitle: 'Tap + My List on any movie or series to bookmark it here.',
      );
    }
    final downloadedIds = controller.completedDownloadMetaIds;
    return GridView.builder(
      padding: const EdgeInsets.only(bottom: 24),
      gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
        crossAxisCount: 3,
        crossAxisSpacing: 10,
        mainAxisSpacing: 14,
        childAspectRatio: 0.56,
      ),
      itemCount: watchlist.length,
      itemBuilder: (context, idx) {
        final w = watchlist[idx];
        return PosterCard(
          width: null,
          item: CatalogItem(
            id: w.id,
            type: w.type,
            name: w.name,
            poster: w.poster,
            background: w.background,
            imdbRating: w.imdbRating,
            releaseInfo: w.year,
          ),
          isOfflineReady: downloadedIds.contains(w.id),
          onTap: () => widget.onOpenDetail(w.type, w.id),
        );
      },
    );
  }

  Widget _buildHistoryTab(
    AppController controller,
    List<WatchHistoryItem> history,
  ) {
    if (history.isEmpty) {
      return const EmptyState(
        icon: Icons.history_rounded,
        title: 'No Watch History',
        subtitle: 'Movies and episodes you watch will appear here.',
      );
    }
    return Column(
      children: [
        Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Text('Recently Watched',
                style: Theme.of(context).textTheme.titleMedium),
            InkWell(
              onTap: () => _confirmClearHistory(controller),
              child: const Text(
                'Clear All',
                style: TextStyle(
                  fontSize: 12,
                  fontWeight: FontWeight.w700,
                  color: CineColors.coralAccent,
                ),
              ),
            ),
          ],
        ),
        const SizedBox(height: 10),
        Expanded(
          child: ListView.separated(
            padding: const EdgeInsets.only(bottom: 24),
            itemCount: history.length,
            separatorBuilder: (_, _) => const SizedBox(height: 10),
            itemBuilder: (context, idx) {
              final h = history[idx];
              final epLabel = (h.season != null && h.episode != null)
                  ? 'S${h.season} · E${h.episode}${h.episodeTitle != null ? ' • ${h.episodeTitle}' : ''}'
                  : '${(h.progressFraction * 100).round()}% watched';
              return InkWell(
                borderRadius: BorderRadius.circular(14),
                onTap: () => widget.onOpenDetail(h.type, h.metaId),
                child: Container(
                  padding: const EdgeInsets.all(10),
                  decoration: BoxDecoration(
                    color: CineColors.surfaceDark,
                    borderRadius: BorderRadius.circular(14),
                    border: Border.all(color: CineColors.glassBorder),
                  ),
                  child: Row(
                    children: [
                      SizedBox(
                        width: 112,
                        child: AspectRatio(
                          aspectRatio: 16 / 9,
                          child: ClipRRect(
                            borderRadius: BorderRadius.circular(10),
                            child: Stack(
                              fit: StackFit.expand,
                              children: [
                                CineCachedImage(
                                  url: h.backdrop ?? h.poster,
                                  fallbackTitle: h.title,
                                ),
                                Positioned(
                                  left: 0,
                                  right: 0,
                                  bottom: 0,
                                  child: LinearProgressIndicator(
                                    value: h.progressFraction,
                                    minHeight: 3,
                                    backgroundColor: Colors.white24,
                                    valueColor:
                                        const AlwaysStoppedAnimation<Color>(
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
                            Text(
                              h.title,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                fontSize: 14,
                                fontWeight: FontWeight.w700,
                                color: Colors.white,
                              ),
                            ),
                            const SizedBox(height: 3),
                            Text(
                              epLabel,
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
                        icon: const Icon(Icons.close_rounded,
                            size: 18, color: CineColors.textMuted),
                        onPressed: () =>
                            controller.removeHistoryItem(h.contentKey),
                      ),
                    ],
                  ),
                ),
              );
            },
          ),
        ),
      ],
    );
  }
}

class _DownloadItemCard extends StatelessWidget {
  final DownloadRecord record;
  final VoidCallback onPlayOffline;
  final VoidCallback onPause;
  final VoidCallback onResume;
  final VoidCallback onRetry;
  final VoidCallback onDelete;

  const _DownloadItemCard({
    required this.record,
    required this.onPlayOffline,
    required this.onPause,
    required this.onResume,
    required this.onRetry,
    required this.onDelete,
  });

  @override
  Widget build(BuildContext context) {
    final pct = (record.percent / 100.0).clamp(0.0, 1.0);
    final subtitle = (record.season != null && record.episode != null)
        ? 'S${record.season} · E${record.episode}${record.episodeTitle != null ? ' • ${record.episodeTitle}' : ''}'
        : '${record.qualityLabel} • ${record.formatLabel}';

    return InkWell(
      borderRadius: BorderRadius.circular(14),
      onTap: record.status == DownloadStatus.completed ? onPlayOffline : null,
      child: Container(
        padding: const EdgeInsets.all(10),
        decoration: BoxDecoration(
          color: CineColors.surfaceDark,
          borderRadius: BorderRadius.circular(14),
          border: Border.all(color: CineColors.glassBorder),
        ),
        child: Column(
          children: [
            Row(
              children: [
                SizedBox(
                  width: 94,
                  child: AspectRatio(
                    aspectRatio: 16 / 9,
                    child: ClipRRect(
                      borderRadius: BorderRadius.circular(10),
                      child: CineCachedImage(
                        url: record.thumbnail ?? record.poster,
                        fallbackTitle: record.title,
                      ),
                    ),
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        record.title,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: const TextStyle(
                          fontSize: 14,
                          fontWeight: FontWeight.w700,
                          color: Colors.white,
                        ),
                      ),
                      const SizedBox(height: 2),
                      Text(
                        subtitle,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: const TextStyle(
                          fontSize: 11.5,
                          color: CineColors.textSecondary,
                        ),
                      ),
                      const SizedBox(height: 2),
                      Text(
                        switch (record.status) {
                          DownloadStatus.completed =>
                            'Offline Ready • ${StremioClient.formatBytes(record.downloadedBytes)}',
                          DownloadStatus.downloading =>
                            '${record.percent.toInt()}% • ${StremioClient.formatBytes(record.speedBytesPerSec)}/s',
                          DownloadStatus.paused =>
                            'Paused • ${record.percent.toInt()}%',
                          DownloadStatus.failed => record.error ?? 'Failed',
                          DownloadStatus.queued => 'Queued...',
                        },
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(
                          fontSize: 11,
                          fontWeight: FontWeight.w600,
                          color: record.status == DownloadStatus.completed
                              ? CineColors.emeraldBadge
                              : (record.status == DownloadStatus.failed
                                  ? CineColors.errorRed
                                  : CineColors.skyAccent),
                        ),
                      ),
                    ],
                  ),
                ),
                if (record.status == DownloadStatus.completed)
                  IconButton(
                    icon: const Icon(Icons.play_circle_filled_rounded,
                        color: CineColors.emeraldBadge, size: 28),
                    onPressed: onPlayOffline,
                  ),
                if (record.status == DownloadStatus.downloading ||
                    record.status == DownloadStatus.queued)
                  IconButton(
                    icon: const Icon(Icons.pause_rounded,
                        color: CineColors.skyAccent),
                    onPressed: onPause,
                  ),
                if (record.status == DownloadStatus.paused)
                  IconButton(
                    icon: const Icon(Icons.play_arrow_rounded,
                        color: CineColors.skyAccent),
                    onPressed: onResume,
                  ),
                if (record.status == DownloadStatus.failed)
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
            if (record.status != DownloadStatus.completed) ...[
              const SizedBox(height: 8),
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
      ),
    );
  }
}
