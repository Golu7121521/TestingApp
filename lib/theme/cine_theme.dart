import 'package:material_ui/material_ui.dart';

class CineColors {
  CineColors._();

  static const Color obsidianBg = Color(0xFF07090F);
  static const Color surfaceDark = Color(0xFF0E121D);
  static const Color surfaceElevated = Color(0xFF161C2C);
  static const Color surfaceHighlight = Color(0xFF20283E);
  static const Color glassBg = Color(0xCC111624);
  static const Color glassBorder = Color(0x1FFFFFFF);
  static const Color dividerSubtle = Color(0xFF1E263B);
  static const Color bottomBarBg = Color(0xF70A0D16);

  static const Color accent = Color(0xFFE50914);
  static const Color accentBright = Color(0xFFFF3358);
  static const Color accentDeep = Color(0xFFA80710);
  static const Color skyAccent = Color(0xFF38BDF8);
  static const Color goldBadge = Color(0xFFF5B942);
  static const Color emeraldBadge = Color(0xFF10B981);
  static const Color purple4K = Color(0xFFC084FC);
  static const Color coralAccent = Color(0xFFFF5A6E);
  static const Color errorRed = Color(0xFFEF4444);

  static const Color textPrimary = Color(0xFFFFFFFF);
  static const Color textSecondary = Color(0xFFB4BCD0);
  static const Color textMuted = Color(0xFF7B859E);
}

class CineGradients {
  CineGradients._();

  static const LinearGradient primary = LinearGradient(
    colors: [CineColors.accent, CineColors.accentBright],
    begin: Alignment.centerLeft,
    end: Alignment.centerRight,
  );

  static const LinearGradient heroBackdrop = LinearGradient(
    begin: Alignment.topCenter,
    end: Alignment.bottomCenter,
    stops: [0.0, 0.25, 0.58, 0.82, 1.0],
    colors: [
      Color(0x9907090F),
      Color(0x2207090F),
      Color(0x9907090F),
      Color(0xE607090F),
      CineColors.obsidianBg,
    ],
  );
}

class CineTheme {
  CineTheme._();

  static ThemeData get darkTheme {
    const scheme = ColorScheme.dark(
      primary: CineColors.accent,
      onPrimary: Colors.white,
      secondary: CineColors.skyAccent,
      onSecondary: Colors.black,
      tertiary: CineColors.purple4K,
      surface: CineColors.surfaceDark,
      onSurface: CineColors.textPrimary,
      surfaceContainerHighest: CineColors.surfaceElevated,
      onSurfaceVariant: CineColors.textSecondary,
      outline: CineColors.glassBorder,
      error: CineColors.errorRed,
      onError: Colors.white,
    );

    return ThemeData(
      useMaterial3: true,
      brightness: Brightness.dark,
      colorScheme: scheme,
      scaffoldBackgroundColor: CineColors.obsidianBg,
      canvasColor: CineColors.surfaceDark,
      splashFactory: InkSparkle.splashFactory,
      dividerColor: CineColors.dividerSubtle,
      textTheme: const TextTheme(
        displaySmall: TextStyle(
          fontSize: 28,
          fontWeight: FontWeight.w900,
          height: 1.18,
          letterSpacing: -0.6,
          color: CineColors.textPrimary,
        ),
        headlineLarge: TextStyle(
          fontSize: 26,
          fontWeight: FontWeight.w800,
          height: 1.22,
          color: CineColors.textPrimary,
        ),
        headlineMedium: TextStyle(
          fontSize: 21,
          fontWeight: FontWeight.w700,
          height: 1.28,
          color: CineColors.textPrimary,
        ),
        titleLarge: TextStyle(
          fontSize: 18,
          fontWeight: FontWeight.w700,
          color: CineColors.textPrimary,
        ),
        titleMedium: TextStyle(
          fontSize: 15,
          fontWeight: FontWeight.w600,
          color: CineColors.textPrimary,
        ),
        bodyLarge: TextStyle(
          fontSize: 15,
          fontWeight: FontWeight.w400,
          color: CineColors.textPrimary,
        ),
        bodyMedium: TextStyle(
          fontSize: 13,
          fontWeight: FontWeight.w400,
          color: CineColors.textSecondary,
        ),
        labelMedium: TextStyle(
          fontSize: 11,
          fontWeight: FontWeight.w600,
          letterSpacing: 0.4,
          color: CineColors.textPrimary,
        ),
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: CineColors.surfaceDark,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(18),
          side: const BorderSide(color: CineColors.glassBorder),
        ),
      ),
      bottomSheetTheme: const BottomSheetThemeData(
        backgroundColor: CineColors.surfaceDark,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
        ),
      ),
    );
  }
}
