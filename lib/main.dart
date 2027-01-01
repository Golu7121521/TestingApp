import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';
import 'screens/main_shell.dart';
import 'state/app_controller.dart';
import 'theme/cine_theme.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
  SystemChrome.setSystemUIOverlayStyle(
    const SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      systemNavigationBarColor: Colors.transparent,
      statusBarIconBrightness: Brightness.light,
      systemNavigationBarIconBrightness: Brightness.light,
    ),
  );
  runApp(const CineStreamApp());
}

class CineStreamApp extends StatelessWidget {
  final AppController? controllerOverride;

  const CineStreamApp({super.key, this.controllerOverride});

  @override
  Widget build(BuildContext context) {
    return ChangeNotifierProvider<AppController>(
      create: (_) {
        final ctrl = controllerOverride ?? AppController();
        ctrl.init();
        return ctrl;
      },
      child: MaterialApp(
        title: 'CineStream',
        debugShowCheckedModeBanner: false,
        theme: CineTheme.darkTheme,
        builder: (context, child) {
          final mq = MediaQuery.of(context);
          final clampedScale = mq.textScaler.clamp(maxScaleFactor: 1.15);
          return MediaQuery(
            data: mq.copyWith(textScaler: clampedScale),
            child: child ?? const SizedBox.shrink(),
          );
        },
        home: const MainShell(),
      ),
    );
  }
}
