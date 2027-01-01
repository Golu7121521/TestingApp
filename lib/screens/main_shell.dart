import 'package:material_ui/material_ui.dart';
import 'package:provider/provider.dart';
import '../models/models.dart';
import '../state/app_controller.dart';
import '../widgets/cine_components.dart';
import 'catalog_browse_screen.dart';
import 'detail_screen.dart';
import 'home_screen.dart';
import 'library_screen.dart';
import 'player_screen.dart';
import 'search_screen.dart';
import 'settings_screen.dart';

class MainShell extends StatefulWidget {
  const MainShell({super.key});

  @override
  State<MainShell> createState() => _MainShellState();
}

class _MainShellState extends State<MainShell> {
  MainTab _selectedTab = MainTab.home;

  void _openDetail(String type, String id, {bool autoWatch = false}) {
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => DetailScreen(
          type: type,
          metaId: id,
          autoOpenSources: autoWatch,
          onOpenPlayer: _openPlayer,
        ),
      ),
    );
  }

  void _openCatalogBrowse(
    String addonId,
    String addonName,
    StremioCatalog catalog,
    String? initialGenre,
  ) {
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => CatalogBrowseScreen(
          addonId: addonId,
          addonName: addonName,
          catalog: catalog,
          initialGenre: initialGenre,
          onOpenDetail: (type, id) => _openDetail(type, id),
        ),
      ),
    );
  }

  void _openPlayer(PlayerLaunchArgs args) {
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => CinemaPlayerScreen(args: args),
      ),
    );
  }

  void _resumeHistory(WatchHistoryItem item) {
    final controller = context.read<AppController>();
    final dl = controller.getDownloadRecord(
        item.metaId, item.season, item.episode);
    if (dl != null && dl.status == DownloadStatus.completed) {
      _openPlayer(
        PlayerLaunchArgs(
          metaId: item.metaId,
          type: item.type,
          title: item.title,
          poster: item.poster,
          backdrop: item.backdrop,
          season: item.season,
          episode: item.episode,
          episodeTitle: item.episodeTitle,
          startPositionMs: item.positionMs,
          isOffline: true,
          offlineRecord: dl,
        ),
      );
      return;
    }
    _openDetail(item.type, item.metaId, autoWatch: true);
  }

  @override
  Widget build(BuildContext context) {
    final activeDownloads = context.watch<AppController>().activeDownloadCount;

    return Scaffold(
      body: IndexedStack(
        index: _selectedTab.index,
        children: [
          HomeScreen(
            onOpenDetail: (type, id, autoWatch) =>
                _openDetail(type, id, autoWatch: autoWatch),
            onResumeHistory: _resumeHistory,
            onOpenCatalogBrowse: _openCatalogBrowse,
          ),
          SearchScreen(
            onOpenDetail: (type, id) => _openDetail(type, id),
            onOpenGenreBrowse: (addonId, addonName, catalog, genre) =>
                _openCatalogBrowse(addonId, addonName, catalog, genre),
          ),
          LibraryScreen(
            onOpenDetail: (type, id) => _openDetail(type, id),
            onOpenPlayer: _openPlayer,
          ),
          const SettingsScreen(),
        ],
      ),
      bottomNavigationBar: CinemaBottomBar(
        selectedTab: _selectedTab,
        activeDownloadCount: activeDownloads,
        onSelectTab: (tab) => setState(() => _selectedTab = tab),
      ),
    );
  }
}
