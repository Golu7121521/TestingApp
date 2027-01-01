import 'package:cached_network_image/cached_network_image.dart';
import 'package:material_ui/material_ui.dart';
import '../models/models.dart';
import '../theme/cine_theme.dart';

enum MainTab {
  home('Home', Icons.home_rounded, Icons.home_outlined),
  search('Search', Icons.search_rounded, Icons.search_outlined),
  library('Library', Icons.video_library_rounded, Icons.video_library_outlined),
  settings('Settings', Icons.settings_rounded, Icons.settings_outlined);

  final String label;
  final IconData activeIcon;
  final IconData inactiveIcon;
  const MainTab(this.label, this.activeIcon, this.inactiveIcon);
}

class BrandLogoMark extends StatelessWidget {
  const BrandLogoMark({super.key});

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          width: 28,
          height: 28,
          decoration: const BoxDecoration(
            shape: BoxShape.circle,
            gradient: CineGradients.primary,
          ),
          child: const Icon(
            Icons.play_arrow_rounded,
            color: Colors.white,
            size: 18,
          ),
        ),
        const SizedBox(width: 8),
        const Text(
          'CineStream',
          style: TextStyle(
            fontSize: 20,
            fontWeight: FontWeight.w900,
            letterSpacing: -0.5,
            color: CineColors.textPrimary,
          ),
        ),
      ],
    );
  }
}

class CinemaBottomBar extends StatelessWidget {
  final MainTab selectedTab;
  final int activeDownloadCount;
  final ValueChanged<MainTab> onSelectTab;

  const CinemaBottomBar({
    super.key,
    required this.selectedTab,
    required this.activeDownloadCount,
    required this.onSelectTab,
  });

  @override
  Widget build(BuildContext context) {
    final bottomPad = MediaQuery.of(context).padding.bottom;
    return Container(
      decoration: const BoxDecoration(
        color: CineColors.bottomBarBg,
        border: Border(
          top: BorderSide(color: CineColors.glassBorder, width: 0.8),
        ),
      ),
      padding: EdgeInsets.only(bottom: bottomPad),
      child: SizedBox(
        height: 64,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 8),
          child: Row(
            children: MainTab.values.map((tab) {
              final isSelected = tab == selectedTab;
              return Expanded(
                child: InkWell(
                  borderRadius: BorderRadius.circular(14),
                  onTap: () => onSelectTab(tab),
                  child: Column(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      Stack(
                        clipBehavior: Clip.none,
                        children: [
                          AnimatedContainer(
                            duration: const Duration(milliseconds: 200),
                            padding: const EdgeInsets.symmetric(
                              horizontal: 16,
                              vertical: 4,
                            ),
                            decoration: BoxDecoration(
                              color: isSelected
                                  ? CineColors.accent.withValues(alpha: 0.18)
                                  : Colors.transparent,
                              borderRadius: BorderRadius.circular(16),
                            ),
                            child: Icon(
                              isSelected ? tab.activeIcon : tab.inactiveIcon,
                              color: isSelected
                                  ? CineColors.accentBright
                                  : CineColors.textMuted,
                              size: 22,
                            ),
                          ),
                          if (tab == MainTab.library && activeDownloadCount > 0)
                            Positioned(
                              right: 4,
                              top: -2,
                              child: Container(
                                width: 16,
                                height: 16,
                                decoration: const BoxDecoration(
                                  color: CineColors.skyAccent,
                                  shape: BoxShape.circle,
                                ),
                                alignment: Alignment.center,
                                child: Text(
                                  activeDownloadCount > 9
                                      ? '9+'
                                      : '$activeDownloadCount',
                                  style: const TextStyle(
                                    fontSize: 9,
                                    fontWeight: FontWeight.w900,
                                    color: Colors.black,
                                    height: 1,
                                  ),
                                ),
                              ),
                            ),
                        ],
                      ),
                      const SizedBox(height: 2),
                      Text(
                        tab.label,
                        style: TextStyle(
                          fontSize: 11,
                          fontWeight:
                              isSelected ? FontWeight.w700 : FontWeight.w500,
                          color: isSelected
                              ? Colors.white
                              : CineColors.textMuted,
                        ),
                      ),
                    ],
                  ),
                ),
              );
            }).toList(),
          ),
        ),
      ),
    );
  }
}

class GlassIconButton extends StatelessWidget {
  final IconData icon;
  final String tooltip;
  final VoidCallback onPressed;
  final double size;
  final Color tint;

  const GlassIconButton({
    super.key,
    required this.icon,
    required this.tooltip,
    required this.onPressed,
    this.size = 40,
    this.tint = Colors.white,
  });

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.transparent,
      child: InkWell(
        onTap: onPressed,
        borderRadius: BorderRadius.circular(size / 2),
        child: Container(
          width: size,
          height: size,
          decoration: BoxDecoration(
            color: CineColors.glassBg,
            shape: BoxShape.circle,
            border: Border.all(color: CineColors.glassBorder),
          ),
          alignment: Alignment.center,
          child: Icon(icon, color: tint, size: 20),
        ),
      ),
    );
  }
}

class BadgePill extends StatelessWidget {
  final String text;
  final Color bgColor;
  final Color textColor;

  const BadgePill({
    super.key,
    required this.text,
    required this.bgColor,
    required this.textColor,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 3),
      decoration: BoxDecoration(
        color: bgColor,
        borderRadius: BorderRadius.circular(6),
      ),
      child: Text(
        text,
        style: TextStyle(
          fontSize: 10,
          fontWeight: FontWeight.w800,
          letterSpacing: 0.4,
          color: textColor,
        ),
      ),
    );
  }
}

class QualityBadge extends StatelessWidget {
  final StreamQuality quality;
  const QualityBadge({super.key, required this.quality});

  @override
  Widget build(BuildContext context) {
    final Color bg;
    final Color fg;
    switch (quality) {
      case StreamQuality.uhd4k:
        bg = CineColors.purple4K.withValues(alpha: 0.22);
        fg = CineColors.purple4K;
      case StreamQuality.fhd1080p:
        bg = CineColors.skyAccent.withValues(alpha: 0.20);
        fg = CineColors.skyAccent;
      case StreamQuality.hd720p:
        bg = CineColors.emeraldBadge.withValues(alpha: 0.20);
        fg = CineColors.emeraldBadge;
      case StreamQuality.sd480p:
      case StreamQuality.unknown:
        bg = CineColors.surfaceHighlight;
        fg = CineColors.textSecondary;
    }
    return BadgePill(text: quality.shortLabel, bgColor: bg, textColor: fg);
  }
}

class FormatBadge extends StatelessWidget {
  final StreamFormat format;
  const FormatBadge({super.key, required this.format});

  @override
  Widget build(BuildContext context) {
    final isP2P = format == StreamFormat.torrent;
    return BadgePill(
      text: format.label,
      bgColor: isP2P
          ? CineColors.goldBadge.withValues(alpha: 0.20)
          : CineColors.surfaceHighlight,
      textColor: isP2P ? CineColors.goldBadge : CineColors.textSecondary,
    );
  }
}

class SectionHeader extends StatelessWidget {
  final String title;
  final String? subtitle;
  final VoidCallback? onSeeAll;

  const SectionHeader({
    super.key,
    required this.title,
    this.subtitle,
    this.onSeeAll,
  });

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 14, 16, 10),
      child: Row(
        children: [
          Container(
            width: 4,
            height: 22,
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(4),
              gradient: const LinearGradient(
                begin: Alignment.topCenter,
                end: Alignment.bottomCenter,
                colors: [CineColors.accentBright, CineColors.accentDeep],
              ),
            ),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  title,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: Theme.of(context).textTheme.titleLarge,
                ),
                if (subtitle != null && subtitle!.isNotEmpty)
                  Text(
                    subtitle!,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      fontSize: 11,
                      color: CineColors.textMuted,
                    ),
                  ),
              ],
            ),
          ),
          if (onSeeAll != null)
            InkWell(
              onTap: onSeeAll,
              borderRadius: BorderRadius.circular(14),
              child: Container(
                padding:
                    const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
                decoration: BoxDecoration(
                  color: CineColors.surfaceElevated,
                  borderRadius: BorderRadius.circular(14),
                  border: Border.all(color: CineColors.glassBorder),
                ),
                child: const Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(
                      'See All',
                      style: TextStyle(
                        fontSize: 11,
                        fontWeight: FontWeight.w600,
                        color: CineColors.textSecondary,
                      ),
                    ),
                    SizedBox(width: 2),
                    Icon(
                      Icons.chevron_right_rounded,
                      size: 14,
                      color: CineColors.textSecondary,
                    ),
                  ],
                ),
              ),
            ),
        ],
      ),
    );
  }
}

class PosterFallback extends StatelessWidget {
  final String title;
  const PosterFallback({super.key, required this.title});

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: const BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [CineColors.surfaceElevated, CineColors.obsidianBg],
        ),
      ),
      padding: const EdgeInsets.all(10),
      alignment: Alignment.center,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          const Icon(
            Icons.movie_rounded,
            color: CineColors.textMuted,
            size: 28,
          ),
          const SizedBox(height: 6),
          Text(
            title,
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
            textAlign: TextAlign.center,
            style: const TextStyle(
              fontSize: 11,
              fontWeight: FontWeight.w600,
              color: CineColors.textSecondary,
            ),
          ),
        ],
      ),
    );
  }
}

class CineCachedImage extends StatelessWidget {
  final String? url;
  final String fallbackTitle;
  final BoxFit fit;

  const CineCachedImage({
    super.key,
    required this.url,
    required this.fallbackTitle,
    this.fit = BoxFit.cover,
  });

  @override
  Widget build(BuildContext context) {
    if (url == null || url!.trim().isEmpty) {
      return PosterFallback(title: fallbackTitle);
    }
    return CachedNetworkImage(
      imageUrl: url!,
      fit: fit,
      placeholder: (ctx, _) => Container(color: CineColors.surfaceElevated),
      errorWidget: (ctx, _, _) => PosterFallback(title: fallbackTitle),
    );
  }
}

class PosterCard extends StatelessWidget {
  final CatalogItem item;
  final bool isOfflineReady;
  final VoidCallback onTap;
  final double? width;

  const PosterCard({
    super.key,
    required this.item,
    required this.isOfflineReady,
    required this.onTap,
    this.width = 122,
  });

  @override
  Widget build(BuildContext context) {
    final card = InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          AspectRatio(
            aspectRatio: 2 / 3,
            child: ClipRRect(
              borderRadius: BorderRadius.circular(14),
              child: Stack(
                fit: StackFit.expand,
                children: [
                  CineCachedImage(
                    url: item.poster ?? item.background,
                    fallbackTitle: item.name,
                  ),
                  Container(
                    decoration: BoxDecoration(
                      borderRadius: BorderRadius.circular(14),
                      border: Border.all(color: CineColors.glassBorder),
                    ),
                  ),
                  if (item.imdbRating != null &&
                      item.imdbRating!.isNotEmpty &&
                      item.imdbRating != 'N/A')
                    Positioned(
                      top: 6,
                      left: 6,
                      child: Container(
                        padding: const EdgeInsets.symmetric(
                            horizontal: 5, vertical: 2),
                        decoration: BoxDecoration(
                          color: const Color(0xCC07090F),
                          borderRadius: BorderRadius.circular(6),
                        ),
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            const Icon(
                              Icons.star_rounded,
                              size: 11,
                              color: CineColors.goldBadge,
                            ),
                            const SizedBox(width: 2),
                            Text(
                              item.imdbRating!,
                              style: const TextStyle(
                                fontSize: 10,
                                fontWeight: FontWeight.w700,
                                color: Colors.white,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                  if (isOfflineReady)
                    Positioned(
                      top: 6,
                      right: 6,
                      child: Container(
                        padding: const EdgeInsets.all(3),
                        decoration: const BoxDecoration(
                          color: CineColors.emeraldBadge,
                          shape: BoxShape.circle,
                        ),
                        child: const Icon(
                          Icons.download_done_rounded,
                          size: 11,
                          color: Colors.black,
                        ),
                      ),
                    )
                  else if (item.isSeries)
                    Positioned(
                      bottom: 6,
                      right: 6,
                      child: Container(
                        padding: const EdgeInsets.symmetric(
                            horizontal: 5, vertical: 2),
                        decoration: BoxDecoration(
                          color: CineColors.skyAccent.withValues(alpha: 0.85),
                          borderRadius: BorderRadius.circular(5),
                        ),
                        child: const Text(
                          'TV',
                          style: TextStyle(
                            fontSize: 9,
                            fontWeight: FontWeight.w900,
                            color: Colors.black,
                          ),
                        ),
                      ),
                    ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 6),
          Text(
            item.name,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(
              fontSize: 12.5,
              fontWeight: FontWeight.w600,
              color: CineColors.textPrimary,
            ),
          ),
          if (item.displayYear.isNotEmpty)
            Text(
              item.displayYear,
              style: const TextStyle(
                fontSize: 11,
                color: CineColors.textMuted,
              ),
            ),
        ],
      ),
    );

    if (width != null) {
      return SizedBox(width: width, child: card);
    }
    return card;
  }
}

class TopTenPosterCard extends StatelessWidget {
  final int rank;
  final CatalogItem item;
  final bool isOfflineReady;
  final VoidCallback onTap;

  const TopTenPosterCard({
    super.key,
    required this.rank,
    required this.item,
    required this.isOfflineReady,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: 148,
      height: 178,
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(14),
        child: Stack(
          children: [
            Positioned(
              left: 0,
              bottom: 0,
              child: Stack(
                children: [
                  Text(
                    '$rank',
                    style: TextStyle(
                      fontSize: 82,
                      fontWeight: FontWeight.w900,
                      height: 0.85,
                      letterSpacing: -4,
                      foreground: Paint()
                        ..style = PaintingStyle.stroke
                        ..strokeWidth = 3
                        ..color = CineColors.accentBright.withValues(alpha: 0.72),
                    ),
                  ),
                  Text(
                    '$rank',
                    style: const TextStyle(
                      fontSize: 82,
                      fontWeight: FontWeight.w900,
                      height: 0.85,
                      letterSpacing: -4,
                      color: CineColors.obsidianBg,
                    ),
                  ),
                ],
              ),
            ),
            Positioned(
              right: 0,
              top: 0,
              bottom: 0,
              width: 116,
              child: ClipRRect(
                borderRadius: BorderRadius.circular(14),
                child: Stack(
                  fit: StackFit.expand,
                  children: [
                    CineCachedImage(
                      url: item.poster ?? item.background,
                      fallbackTitle: item.name,
                    ),
                    Container(
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(14),
                        border: Border.all(color: CineColors.glassBorder),
                      ),
                    ),
                    if (isOfflineReady)
                      Positioned(
                        top: 6,
                        right: 6,
                        child: Container(
                          padding: const EdgeInsets.all(3),
                          decoration: const BoxDecoration(
                            color: CineColors.emeraldBadge,
                            shape: BoxShape.circle,
                          ),
                          child: const Icon(
                            Icons.download_done_rounded,
                            size: 11,
                            color: Colors.black,
                          ),
                        ),
                      ),
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class ContinueWatchingCard extends StatelessWidget {
  final WatchHistoryItem item;
  final VoidCallback onTap;
  final VoidCallback? onLongPress;

  const ContinueWatchingCard({
    super.key,
    required this.item,
    required this.onTap,
    this.onLongPress,
  });

  @override
  Widget build(BuildContext context) {
    final subtitle = (item.season != null && item.episode != null)
        ? 'S${item.season} · E${item.episode}${item.episodeTitle != null ? ' • ${item.episodeTitle}' : ''}'
        : '${(item.progressFraction * 100).round()}% watched';

    return SizedBox(
      width: 218,
      child: InkWell(
        onTap: onTap,
        onLongPress: onLongPress,
        borderRadius: BorderRadius.circular(14),
        child: Container(
          decoration: BoxDecoration(
            color: CineColors.surfaceDark,
            borderRadius: BorderRadius.circular(14),
            border: Border.all(color: CineColors.glassBorder),
          ),
          clipBehavior: Clip.antiAlias,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              AspectRatio(
                aspectRatio: 16 / 9,
                child: Stack(
                  fit: StackFit.expand,
                  children: [
                    CineCachedImage(
                      url: item.backdrop ?? item.poster,
                      fallbackTitle: item.title,
                    ),
                    Container(
                      decoration: const BoxDecoration(
                        gradient: LinearGradient(
                          begin: Alignment.topCenter,
                          end: Alignment.bottomCenter,
                          colors: [Colors.transparent, Color(0xCC07090F)],
                        ),
                      ),
                    ),
                    Center(
                      child: Container(
                        width: 40,
                        height: 40,
                        decoration: BoxDecoration(
                          color: CineColors.glassBg,
                          shape: BoxShape.circle,
                          border: Border.all(color: Colors.white54),
                        ),
                        child: const Icon(
                          Icons.play_arrow_rounded,
                          color: Colors.white,
                          size: 24,
                        ),
                      ),
                    ),
                    Positioned(
                      left: 0,
                      right: 0,
                      bottom: 0,
                      child: LinearProgressIndicator(
                        value: item.progressFraction,
                        minHeight: 3.5,
                        backgroundColor: Colors.white24,
                        valueColor: const AlwaysStoppedAnimation<Color>(
                            CineColors.accentBright),
                      ),
                    ),
                  ],
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(10, 8, 10, 9),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      item.title,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontSize: 13,
                        fontWeight: FontWeight.w700,
                        color: CineColors.textPrimary,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      subtitle,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontSize: 11,
                        color: CineColors.textMuted,
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class EmptyState extends StatelessWidget {
  final IconData icon;
  final String title;
  final String subtitle;
  final Widget? action;

  const EmptyState({
    super.key,
    required this.icon,
    required this.title,
    required this.subtitle,
    this.action,
  });

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(
              width: 64,
              height: 64,
              decoration: BoxDecoration(
                color: CineColors.surfaceElevated,
                shape: BoxShape.circle,
                border: Border.all(color: CineColors.glassBorder),
              ),
              child: Icon(icon, size: 30, color: CineColors.accentBright),
            ),
            const SizedBox(height: 14),
            Text(
              title,
              textAlign: TextAlign.center,
              style: Theme.of(context).textTheme.titleLarge,
            ),
            const SizedBox(height: 6),
            Text(
              subtitle,
              textAlign: TextAlign.center,
              style: Theme.of(context).textTheme.bodyMedium,
            ),
            if (action != null) ...[
              const SizedBox(height: 16),
              action!,
            ],
          ],
        ),
      ),
    );
  }
}
