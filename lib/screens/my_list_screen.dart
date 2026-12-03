import 'package:flutter/material.dart';
import '../services/watchlist_service.dart';
import '../theme.dart';
import '../widgets/common.dart';

class MyListScreen extends StatelessWidget {
  const MyListScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final wl = WatchlistService.instance;
    return Scaffold(
      appBar: AppBar(title: const Text('My Watchlist')),
      body: ListenableBuilder(
        listenable: wl,
        builder: (context, _) {
          final items = wl.items;
          if (items.isEmpty) {
            return const Center(
              child: Column(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  Icon(Icons.bookmark_border_rounded, size: 64, color: Colors.white24),
                  SizedBox(height: 12),
                  Text('Your watchlist is empty', style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold)),
                  SizedBox(height: 6),
                  Text('Save movies to easily find and download them later.', style: TextStyle(color: Colors.white54, fontSize: 12)),
                ],
              ),
            );
          }

          return GridView.builder(
            padding: const EdgeInsets.all(16),
            itemCount: items.length,
            gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
              crossAxisCount: 3,
              childAspectRatio: 0.64,
              crossAxisSpacing: 10,
              mainAxisSpacing: 12,
            ),
            itemBuilder: (context, idx) {
              final m = items[idx];
              return Stack(
                children: [
                  GestureDetector(
                    onTap: () => openDetail(context, m),
                    child: Poster(
                      url: m.posterUrl,
                      title: m.title,
                      width: double.infinity,
                      height: double.infinity,
                    ),
                  ),
                  Positioned(
                    top: 4,
                    right: 4,
                    child: GestureDetector(
                      onTap: () => wl.remove(m.id),
                      child: Container(
                        padding: const EdgeInsets.all(4),
                        decoration: const BoxDecoration(
                          color: Colors.black87,
                          shape: BoxShape.circle,
                        ),
                        child: const Icon(Icons.close, size: 15, color: kAccent),
                      ),
                    ),
                  ),
                ],
              );
            },
          );
        },
      ),
    );
  }
}
