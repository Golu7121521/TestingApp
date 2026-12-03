import 'package:flutter/material.dart';

import 'screens/downloads_screen.dart';
import 'screens/home_screen.dart';
import 'screens/my_list_screen.dart';
import 'screens/search_screen.dart';
import 'services/download_service.dart';
import 'services/watchlist_service.dart';
import 'theme.dart';

class RootNav {
  static final ValueNotifier<int> index = ValueNotifier<int>(0);
}

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await DownloadManager.instance.init();
  await WatchlistService.instance.init();
  runApp(const CineFlixApp());
}

class CineFlixApp extends StatelessWidget {
  const CineFlixApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
        title: 'CineFlix',
        debugShowCheckedModeBanner: false,
        theme: buildTheme(),
        home: const MainNavigationScreen(),
      );
}

class MainNavigationScreen extends StatelessWidget {
  const MainNavigationScreen({super.key});

  static const _pages = [HomeScreen(), SearchScreen(), DownloadsScreen(), MyListScreen()];
  static const _tabs = [
    (Icons.home_rounded, Icons.home_outlined, 'Home'),
    (Icons.search_rounded, Icons.search_rounded, 'Search'),
    (Icons.download_rounded, Icons.download_outlined, 'Downloads'),
    (Icons.bookmark_rounded, Icons.bookmark_outline_rounded, 'My List'),
  ];

  @override
  Widget build(BuildContext context) => ValueListenableBuilder<int>(
        valueListenable: RootNav.index,
        builder: (_, i, __) => Scaffold(
          body: SafeArea(top: false, child: IndexedStack(index: i, children: _pages)),
          bottomNavigationBar: BottomNavigationBar(
            currentIndex: i,
            onTap: (v) => RootNav.index.value = v,
            type: BottomNavigationBarType.fixed,
            backgroundColor: kBg,
            selectedItemColor: kAccent,
            unselectedItemColor: Colors.white60,
            selectedFontSize: 12,
            unselectedFontSize: 12,
            items: [
              for (final t in _tabs)
                BottomNavigationBarItem(
                  icon: Icon(t.$2),
                  activeIcon: Icon(t.$1),
                  label: t.$3,
                ),
            ],
          ),
        ),
      );
}
