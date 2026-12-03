import 'package:flutter/material.dart';
import '../main.dart';
import '../models/media_item.dart';
import '../services/download_service.dart';
import '../services/watchlist_service.dart';
import '../theme.dart';
import '../widgets/common.dart';
import 'exo_player_screen.dart';

class MovieDetailScreen extends StatelessWidget {
  const MovieDetailScreen({super.key, required this.item});
  final MediaItem item;

  Future<void> _confirmAndDownload(BuildContext context) async {
    final confirmed = await showModalBottomSheet<bool>(
      context: context,
      backgroundColor: kSurface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(16)),
      ),
      builder: (ctx) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(20),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  const Icon(Icons.download_for_offline_rounded, color: kAccent, size: 26),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Text(
                      'Download Movie',
                      style: Theme.of(ctx).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.bold),
                    ),
                  ),
                  IconButton(
                    icon: const Icon(Icons.close, color: Colors.white54),
                    onPressed: () => Navigator.pop(ctx, false),
                  ),
                ],
              ),
              const SizedBox(height: 12),
              Text(item.title, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold, color: Colors.white)),
              const SizedBox(height: 12),
              _detailRow('Video Quality', item.quality),
              _detailRow('Audio Language', item.language),
              _detailRow('Estimated Size', fmtBytes(item.fileSizeBytes)),
              _detailRow('Format', item.ext.toUpperCase()),
              _detailRow('Storage Location', '/Download/CineFlix'),
              const SizedBox(height: 18),
              SizedBox(
                width: double.infinity,
                child: ElevatedButton.icon(
                  style: ElevatedButton.styleFrom(
                    backgroundColor: kAccent,
                    foregroundColor: Colors.white,
                    padding: const EdgeInsets.symmetric(vertical: 14),
                    shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
                  ),
                  icon: const Icon(Icons.download_rounded),
                  label: const Text('Start Offline Download', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 15)),
                  onPressed: () => Navigator.pop(ctx, true),
                ),
              ),
            ],
          ),
        ),
      ),
    );

    if (confirmed != true) return;
    await DownloadManager.instance.start(item);
    if (context.mounted) {
      Navigator.of(context).popUntil((r) => r.isFirst);
      RootNav.index.value = 2; // Jump straight to Downloads tab
    }
  }

  Widget _detailRow(String k, String v) => Padding(
        padding: const EdgeInsets.symmetric(vertical: 4),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Text(k, style: const TextStyle(color: Colors.white54, fontSize: 13)),
            Text(v, style: const TextStyle(color: Colors.white, fontSize: 13, fontWeight: FontWeight.w600)),
          ],
        ),
      );

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: Text(item.title, overflow: TextOverflow.ellipsis)),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Poster(
            url: item.backdropUrl.isNotEmpty ? item.backdropUrl : item.posterUrl,
            title: item.title,
            width: double.infinity,
            height: 220,
            radius: 12,
          ),
          const SizedBox(height: 16),
          Text(
            item.title,
            style: const TextStyle(fontSize: 24, fontWeight: FontWeight.bold, color: Colors.white),
          ),
          const SizedBox(height: 8),
          Wrap(
            spacing: 8,
            runSpacing: 6,
            children: [
              _chip('${item.year}'),
              _chip('${item.runtimeMin} min'),
              _chip(item.rating),
              _chip(item.quality),
              _chip(fmtBytes(item.fileSizeBytes)),
            ],
          ),
          const SizedBox(height: 18),
          ListenableBuilder(
            listenable: DownloadManager.instance,
            builder: (context, _) {
              final task = DownloadManager.instance.taskFor(item.id);
              if (task != null && task.status == DlStatus.completed && task.path != null) {
                return ElevatedButton.icon(
                  style: ElevatedButton.styleFrom(
                    backgroundColor: Colors.green.shade700,
                    foregroundColor: Colors.white,
                    padding: const EdgeInsets.symmetric(vertical: 14),
                    shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
                  ),
                  icon: const Icon(Icons.play_arrow_rounded, size: 24),
                  label: const Text('Play Downloaded Movie', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 15)),
                  onPressed: () {
                    Navigator.of(context).push(
                      MaterialPageRoute<void>(
                        builder: (_) => ExoPlayerScreen(path: task.path!, title: item.title),
                      ),
                    );
                  },
                );
              }
              return ElevatedButton.icon(
                style: ElevatedButton.styleFrom(
                  backgroundColor: kAccent,
                  foregroundColor: Colors.white,
                  padding: const EdgeInsets.symmetric(vertical: 14),
                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
                ),
                icon: const Icon(Icons.download_rounded, size: 22),
                label: Text(
                  task == null ? 'Download to Watch Offline' : 'View in Downloads (${(task.progress * 100).toStringAsFixed(0)}%)',
                  style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 15),
                ),
                onPressed: () {
                  if (task != null) {
                    Navigator.of(context).popUntil((r) => r.isFirst);
                    RootNav.index.value = 2;
                  } else {
                    _confirmAndDownload(context);
                  }
                },
              );
            },
          ),
          const SizedBox(height: 10),
          ListenableBuilder(
            listenable: WatchlistService.instance,
            builder: (context, _) {
              final saved = WatchlistService.instance.contains(item.id);
              return OutlinedButton.icon(
                style: OutlinedButton.styleFrom(
                  foregroundColor: Colors.white,
                  side: const BorderSide(color: Colors.white24),
                  padding: const EdgeInsets.symmetric(vertical: 12),
                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
                ),
                icon: Icon(saved ? Icons.bookmark_added : Icons.bookmark_add_outlined),
                label: Text(saved ? 'Saved in My List' : 'Add to My List'),
                onPressed: () => WatchlistService.instance.toggle(item),
              );
            },
          ),
          const SizedBox(height: 20),
          const Text('Overview', style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold, color: Colors.white)),
          const SizedBox(height: 8),
          Text(
            item.overview,
            style: const TextStyle(color: Colors.white70, fontSize: 14, height: 1.5),
          ),
          const SizedBox(height: 16),
          Text(
            'Genres: ${item.genres.join(", ")}',
            style: const TextStyle(color: Colors.white54, fontSize: 12),
          ),
          const SizedBox(height: 4),
          Text(
            'Source: ${item.source} (${item.license})',
            style: const TextStyle(color: Colors.white38, fontSize: 12),
          ),
        ],
      ),
    );
  }

  Widget _chip(String label) => Container(
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
        decoration: BoxDecoration(
          color: kSurface,
          borderRadius: BorderRadius.circular(4),
          border: Border.all(color: Colors.white12),
        ),
        child: Text(label, style: const TextStyle(color: Colors.white70, fontSize: 11, fontWeight: FontWeight.w600)),
      );
}
