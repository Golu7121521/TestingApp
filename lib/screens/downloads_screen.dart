import 'dart:async';
import 'dart:io';
import 'package:flutter/material.dart';
import '../services/download_service.dart';
import '../theme.dart';
import '../widgets/common.dart';
import 'exo_player_screen.dart';

class DownloadsScreen extends StatefulWidget {
  const DownloadsScreen({super.key});

  @override
  State<DownloadsScreen> createState() => _DownloadsScreenState();
}

class _DownloadsScreenState extends State<DownloadsScreen> {
  final _dm = DownloadManager.instance;
  Map<String, int> _storage = {'total': 0, 'free': 0};
  Timer? _storageTimer;

  @override
  void initState() {
    super.initState();
    _loadStorage();
    _storageTimer = Timer.periodic(const Duration(seconds: 5), (_) => _loadStorage());
  }

  @override
  void dispose() {
    _storageTimer?.cancel();
    super.dispose();
  }

  Future<void> _loadStorage() async {
    final s = await _dm.storageInfo();
    if (mounted) setState(() => _storage = s);
  }

  Future<void> _confirmDelete(DownloadTask t, {required bool isCompleted}) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        backgroundColor: kSurface,
        title: Text(isCompleted ? 'Delete Downloaded Movie?' : 'Cancel Download?'),
        content: Text(
          isCompleted
              ? 'Remove "${t.item.title}" permanently from device storage?'
              : 'Stop downloading "${t.item.title}" and remove temporary files?',
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Keep')),
          ElevatedButton(
            style: ElevatedButton.styleFrom(backgroundColor: kAccent, foregroundColor: Colors.white),
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(isCompleted ? 'Delete' : 'Cancel'),
          ),
        ],
      ),
    );
    if (ok == true) {
      await _dm.delete(t.item.id);
      _loadStorage();
    }
  }

  void _playOffline(DownloadTask t) {
    final filePath = t.path;
    if (filePath == null || !File(filePath).existsSync()) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Video file not found on device storage.')),
      );
      return;
    }
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => ExoPlayerScreen(path: filePath, title: t.item.title),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final total = _storage['total'] ?? 0;
    final free = _storage['free'] ?? 0;
    final used = (total - free).clamp(0, total);
    final fraction = total > 0 ? used / total : 0.0;

    return Scaffold(
      appBar: AppBar(title: const Text('Downloads')),
      body: ListenableBuilder(
        listenable: _dm,
        builder: (context, _) {
          final active = _dm.active;
          final completed = _dm.completed;

          return ListView(
            padding: const EdgeInsets.all(16),
            children: [
              // Storage Bar
              Container(
                padding: const EdgeInsets.all(16),
                decoration: BoxDecoration(
                  color: kSurface,
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(color: Colors.white10),
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    const Row(
                      children: [
                        Icon(Icons.sd_storage_rounded, color: kAccent, size: 20),
                        SizedBox(width: 8),
                        Text('Device Storage', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 14)),
                      ],
                    ),
                    const SizedBox(height: 12),
                    ClipRRect(
                      borderRadius: BorderRadius.circular(6),
                      child: LinearProgressIndicator(
                        value: fraction,
                        minHeight: 8,
                        backgroundColor: Colors.white12,
                        valueColor: const AlwaysStoppedAnimation<Color>(kAccent),
                      ),
                    ),
                    const SizedBox(height: 8),
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Text(
                          total > 0 ? '${fmtBytes(used)} used of ${fmtBytes(total)}' : 'Calculating storage...',
                          style: const TextStyle(color: Colors.white60, fontSize: 12),
                        ),
                        if (total > 0)
                          Text(
                            '${fmtBytes(free)} Free',
                            style: const TextStyle(color: Colors.greenAccent, fontSize: 12, fontWeight: FontWeight.w600),
                          ),
                      ],
                    ),
                  ],
                ),
              ),
              const SizedBox(height: 22),

              // Active Downloads Section
              Text(
                'Downloading (${active.length})',
                style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold),
              ),
              const SizedBox(height: 10),
              if (active.isEmpty)
                const Padding(
                  padding: EdgeInsets.symmetric(vertical: 16),
                  child: Text('No active downloads right now.', style: TextStyle(color: Colors.white38, fontSize: 13)),
                )
              else
                ...active.map((t) => _ActiveDownloadCard(
                      task: t,
                      onPause: () => _dm.pause(t.item.id),
                      onResume: () => _dm.resume(t.item.id),
                      onCancel: () => _confirmDelete(t, isCompleted: false),
                    )),

              const SizedBox(height: 20),

              // Completed Downloads Section
              Text(
                'Downloaded Movies (${completed.length})',
                style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold),
              ),
              const SizedBox(height: 10),
              if (completed.isEmpty)
                const Padding(
                  padding: EdgeInsets.symmetric(vertical: 16),
                  child: Text('Completed offline movies will appear here.', style: TextStyle(color: Colors.white38, fontSize: 13)),
                )
              else
                ...completed.map((t) => _CompletedDownloadCard(
                      task: t,
                      onPlay: () => _playOffline(t),
                      onDelete: () => _confirmDelete(t, isCompleted: true),
                    )),
            ],
          );
        },
      ),
    );
  }
}

class _ActiveDownloadCard extends StatelessWidget {
  const _ActiveDownloadCard({
    required this.task,
    required this.onPause,
    required this.onResume,
    required this.onCancel,
  });

  final DownloadTask task;
  final VoidCallback onPause;
  final VoidCallback onResume;
  final VoidCallback onCancel;

  @override
  Widget build(BuildContext context) {
    final isPaused = task.status == DlStatus.paused;
    final isFailed = task.status == DlStatus.failed;
    final pct = (task.progress * 100).toStringAsFixed(1);

    return Container(
      margin: const EdgeInsets.only(bottom: 12),
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: kSurface,
        borderRadius: BorderRadius.circular(10),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Poster(url: task.item.posterUrl, title: task.item.title, width: 46, height: 64, radius: 6),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      task.item.title,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 15),
                    ),
                    const SizedBox(height: 4),
                    Text(
                      '${task.item.quality} • ${fmtBytes(task.received)} / ${fmtBytes(task.total)}',
                      style: const TextStyle(color: Colors.white60, fontSize: 12),
                    ),
                  ],
                ),
              ),
              if (isPaused || isFailed)
                IconButton(
                  tooltip: 'Resume',
                  icon: const Icon(Icons.play_arrow_rounded, color: Colors.white),
                  onPressed: onResume,
                )
              else
                IconButton(
                  tooltip: 'Pause',
                  icon: const Icon(Icons.pause_rounded, color: Colors.white),
                  onPressed: onPause,
                ),
              IconButton(
                tooltip: 'Cancel',
                icon: const Icon(Icons.close_rounded, color: Colors.white54),
                onPressed: onCancel,
              ),
            ],
          ),
          const SizedBox(height: 10),
          ClipRRect(
            borderRadius: BorderRadius.circular(4),
            child: LinearProgressIndicator(
              value: task.progress > 0 ? task.progress : (isPaused || isFailed ? 0 : null),
              minHeight: 5,
              backgroundColor: Colors.white12,
              valueColor: AlwaysStoppedAnimation<Color>(isFailed ? Colors.orange : kAccent),
            ),
          ),
          const SizedBox(height: 6),
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                isFailed
                    ? 'Failed: ${task.error ?? "Network error"}'
                    : isPaused
                        ? 'Paused ($pct%)'
                        : 'Downloading... $pct%',
                style: TextStyle(color: isFailed ? Colors.orangeAccent : Colors.white60, fontSize: 11),
              ),
              if (!isPaused && !isFailed)
                Text(
                  '${fmtBytes(task.speed)}/s',
                  style: const TextStyle(color: kAccent, fontSize: 11, fontWeight: FontWeight.bold),
                ),
            ],
          ),
        ],
      ),
    );
  }
}

class _CompletedDownloadCard extends StatelessWidget {
  const _CompletedDownloadCard({
    required this.task,
    required this.onPlay,
    required this.onDelete,
  });

  final DownloadTask task;
  final VoidCallback onPlay;
  final VoidCallback onDelete;

  @override
  Widget build(BuildContext context) {
    return Container(
      margin: const EdgeInsets.only(bottom: 12),
      decoration: BoxDecoration(
        color: kSurface,
        borderRadius: BorderRadius.circular(10),
      ),
      child: ListTile(
        contentPadding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
        onTap: onPlay,
        leading: Stack(
          alignment: Alignment.center,
          children: [
            Poster(url: task.item.posterUrl, title: task.item.title, width: 52, height: 74, radius: 6),
            const CircleAvatar(
              radius: 14,
              backgroundColor: Colors.black54,
              child: Icon(Icons.play_arrow_rounded, color: Colors.white, size: 20),
            ),
          ],
        ),
        title: Text(
          task.item.title,
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
          style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 15),
        ),
        subtitle: Text(
          '${task.item.quality} • ${fmtBytes(task.total)} • Ready Offline',
          style: const TextStyle(color: Colors.greenAccent, fontSize: 12),
        ),
        trailing: IconButton(
          tooltip: 'Delete Movie',
          icon: const Icon(Icons.delete_outline_rounded, color: kAccent),
          onPressed: onDelete,
        ),
      ),
    );
  }
}
