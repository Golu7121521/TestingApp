import 'package:material_ui/material_ui.dart';
import 'package:provider/provider.dart';
import '../models/models.dart';
import '../services/native_bridge.dart';
import '../services/stremio_client.dart';
import '../state/app_controller.dart';
import '../theme/cine_theme.dart';
import '../widgets/cine_components.dart';

class SettingsScreen extends StatefulWidget {
  const SettingsScreen({super.key});

  @override
  State<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends State<SettingsScreen> {
  String _selectedTab = 'Sources';
  String? _statusMessage;
  final Set<String> _expandedPackIds = {'community_providers_default'};
  Map<String, String> _appInfo = const {
    'versionName': '1.0.0',
    'versionCode': '1',
    'abi': 'arm64-v8a',
  };

  @override
  void initState() {
    super.initState();
    NativeSystemBridge.getAppInfo().then((info) {
      if (mounted) setState(() => _appInfo = info);
    });
  }

  void _showStatus(String msg) {
    setState(() => _statusMessage = msg);
  }

  Future<void> _showAddUrlDialog({
    required String title,
    required String hint,
    required Future<bool> Function(String url) onSubmit,
  }) async {
    final textCtrl = TextEditingController();
    bool submitting = false;
    await showDialog<void>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setDialogState) => AlertDialog(
          title: Text(title),
          content: TextField(
            controller: textCtrl,
            style: const TextStyle(color: Colors.white),
            decoration: InputDecoration(
              hintText: hint,
              hintStyle: const TextStyle(color: CineColors.textMuted),
              filled: true,
              fillColor: CineColors.surfaceElevated,
              border: OutlineInputBorder(
                borderRadius: BorderRadius.circular(12),
                borderSide: const BorderSide(color: CineColors.glassBorder),
              ),
            ),
          ),
          actions: [
            TextButton(
              onPressed: submitting ? null : () => Navigator.of(ctx).pop(),
              child: const Text('Cancel'),
            ),
            ElevatedButton(
              style: ElevatedButton.styleFrom(
                backgroundColor: CineColors.accent,
                foregroundColor: Colors.white,
              ),
              onPressed: submitting
                  ? null
                  : () async {
                      final url = textCtrl.text.trim();
                      if (url.isEmpty) return;
                      setDialogState(() => submitting = true);
                      final ok = await onSubmit(url);
                      if (!ctx.mounted) return;
                      Navigator.of(ctx).pop();
                      _showStatus(ok
                          ? 'Added successfully!'
                          : 'Failed to load manifest or URL already exists.');
                    },
              child: submitting
                  ? const SizedBox(
                      width: 16,
                      height: 16,
                      child: CircularProgressIndicator(
                          strokeWidth: 2, color: Colors.white),
                    )
                  : const Text('Add'),
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _showEnumDialog<T>({
    required String title,
    required List<T> values,
    required T current,
    required String Function(T) labelOf,
    required ValueChanged<T> onSelect,
  }) async {
    await showDialog<void>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(title),
        content: RadioGroup<T>(
          groupValue: current,
          onChanged: (val) {
            if (val != null) {
              onSelect(val);
              Navigator.of(ctx).pop();
            }
          },
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: values.map((v) {
              return RadioListTile<T>(
                activeColor: CineColors.accentBright,
                value: v,
                title: Text(
                  labelOf(v),
                  style: const TextStyle(color: Colors.white, fontSize: 14),
                ),
              );
            }).toList(),
          ),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final controller = context.watch<AppController>();
    final settings = controller.settings;
    final catalogAddons = controller.catalogAddons;
    final streamAddons = controller.streamAddons;
    final providerPacks = controller.providerManifests;
    final topPad = MediaQuery.of(context).padding.top;

    final activeSourcesCount = streamAddons.where((a) => a.enabled).length +
        providerPacks
            .where((p) => p.enabled)
            .fold<int>(0, (sum, p) => sum + p.providers.where((e) => e.enabled).length);
    final activeCatalogsCount = catalogAddons.where((c) => c.enabled).length;
    final vaultLabel = StremioClient.formatBytes(controller.vaultSizeBytes);
    final scriptCacheLabel =
        StremioClient.formatBytes(controller.scriptCacheSizeBytes);

    return Scaffold(
      backgroundColor: CineColors.obsidianBg,
      body: ListView(
        padding: EdgeInsets.fromLTRB(16, topPad + 12, 16, 32),
        children: [
          Text('Settings', style: Theme.of(context).textTheme.headlineLarge),
          const SizedBox(height: 12),

          // Overview Stats Card
          Container(
            padding: const EdgeInsets.symmetric(vertical: 14),
            decoration: BoxDecoration(
              color: CineColors.surfaceDark,
              borderRadius: BorderRadius.circular(16),
              border: Border.all(color: CineColors.glassBorder),
            ),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceEvenly,
              children: [
                _StatColumn('Sources', '$activeSourcesCount',
                    CineColors.accentBright),
                _StatColumn(
                    'Catalogs', '$activeCatalogsCount', CineColors.skyAccent),
                _StatColumn('Offline', vaultLabel, CineColors.emeraldBadge),
              ],
            ),
          ),
          const SizedBox(height: 12),

          // 4 Segmented Tabs
          Container(
            padding: const EdgeInsets.all(4),
            decoration: BoxDecoration(
              color: CineColors.surfaceDark,
              borderRadius: BorderRadius.circular(14),
              border: Border.all(color: CineColors.glassBorder),
            ),
            child: Row(
              children: ['Sources', 'Catalogs', 'Playback', 'Storage'].map((t) {
                final active = t == _selectedTab;
                return Expanded(
                  child: InkWell(
                    borderRadius: BorderRadius.circular(10),
                    onTap: () => setState(() => _selectedTab = t),
                    child: AnimatedContainer(
                      duration: const Duration(milliseconds: 180),
                      padding: const EdgeInsets.symmetric(vertical: 9),
                      decoration: BoxDecoration(
                        color: active ? CineColors.accent : Colors.transparent,
                        borderRadius: BorderRadius.circular(10),
                      ),
                      alignment: Alignment.center,
                      child: Text(
                        t,
                        style: TextStyle(
                          fontSize: 12,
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

          if (_statusMessage != null) ...[
            const SizedBox(height: 12),
            Container(
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: CineColors.skyAccent.withValues(alpha: 0.16),
                borderRadius: BorderRadius.circular(12),
                border: Border.all(
                    color: CineColors.skyAccent.withValues(alpha: 0.4)),
              ),
              child: Text(
                _statusMessage!,
                style: const TextStyle(
                    fontSize: 12.5, color: CineColors.skyAccent),
              ),
            ),
          ],
          const SizedBox(height: 12),

          if (_selectedTab == 'Sources') ...[
            _SettingsCard(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Text('Stremio Stream Addons',
                          style: Theme.of(context).textTheme.titleMedium),
                      _SmallActionPill(
                        label: '+ Add',
                        onTap: () => _showAddUrlDialog(
                          title: 'Add Stremio Stream Addon',
                          hint: 'https://.../manifest.json or stremio://...',
                          onSubmit: controller.addStreamAddon,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 10),
                  ...streamAddons.map((addon) {
                    return Padding(
                      padding: const EdgeInsets.symmetric(vertical: 6),
                      child: Row(
                        children: [
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Row(
                                  children: [
                                    Flexible(
                                      child: Text(
                                        addon.name,
                                        maxLines: 1,
                                        overflow: TextOverflow.ellipsis,
                                        style: Theme.of(context)
                                            .textTheme
                                            .titleMedium,
                                      ),
                                    ),
                                    if (addon.isDefault) ...[
                                      const SizedBox(width: 6),
                                      BadgePill(
                                        text: 'DEFAULT',
                                        bgColor: CineColors.accent
                                            .withValues(alpha: 0.22),
                                        textColor: CineColors.accentBright,
                                      ),
                                    ],
                                  ],
                                ),
                                Text(
                                  addon.manifestUrl,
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
                          IconButton(
                            icon: const Icon(Icons.refresh_rounded,
                                size: 20, color: CineColors.textSecondary),
                            onPressed: () async {
                              await controller.refreshStreamAddon(addon.id);
                              _showStatus('Refreshed ${addon.name}');
                            },
                          ),
                          if (!addon.isDefault)
                            IconButton(
                              icon: const Icon(Icons.delete_outline_rounded,
                                  size: 20, color: CineColors.coralAccent),
                              onPressed: () =>
                                  controller.removeStreamAddon(addon.id),
                            ),
                          Switch(
                            value: addon.enabled,
                            activeThumbColor: Colors.white,
                            activeTrackColor: CineColors.accent,
                            onChanged: (v) =>
                                controller.toggleStreamAddon(addon.id, v),
                          ),
                        ],
                      ),
                    );
                  }),
                ],
              ),
            ),
            const SizedBox(height: 12),

            // JS Streaming Plugins & Providers
            _SettingsCard(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: Text('JS Streaming Plugins',
                            style: Theme.of(context).textTheme.titleMedium),
                      ),
                      _SmallActionPill(
                        label: 'Refresh All',
                        onTap: () async {
                          await controller.refreshAllProviderPacks();
                          _showStatus('Refreshed all JS provider packs');
                        },
                      ),
                      const SizedBox(width: 6),
                      _SmallActionPill(
                        label: '+ Add',
                        onTap: () => _showAddUrlDialog(
                          title: 'Add JS Plugin Pack or Script',
                          hint: 'https://.../manifest.json or .../scraper.js',
                          onSubmit: controller.addProviderPack,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 10),
                  ...providerPacks.map((pack) {
                    final expanded = _expandedPackIds.contains(pack.id);
                    final enabledCount =
                        pack.providers.where((e) => e.enabled).length;
                    return Container(
                      margin: const EdgeInsets.only(bottom: 10),
                      padding: const EdgeInsets.all(10),
                      decoration: BoxDecoration(
                        color: CineColors.surfaceElevated,
                        borderRadius: BorderRadius.circular(12),
                        border: Border.all(color: CineColors.glassBorder),
                      ),
                      child: Column(
                        children: [
                          Row(
                            children: [
                              Expanded(
                                child: InkWell(
                                  onTap: () {
                                    setState(() {
                                      if (expanded) {
                                        _expandedPackIds.remove(pack.id);
                                      } else {
                                        _expandedPackIds.add(pack.id);
                                      }
                                    });
                                  },
                                  child: Column(
                                    crossAxisAlignment:
                                        CrossAxisAlignment.start,
                                    children: [
                                      Row(
                                        children: [
                                          Flexible(
                                            child: Text(
                                              pack.name,
                                              maxLines: 1,
                                              overflow: TextOverflow.ellipsis,
                                              style: Theme.of(context)
                                                  .textTheme
                                                  .titleMedium,
                                            ),
                                          ),
                                          const SizedBox(width: 6),
                                          Icon(
                                            expanded
                                                ? Icons.expand_less_rounded
                                                : Icons.expand_more_rounded,
                                            size: 18,
                                            color: CineColors.textSecondary,
                                          ),
                                        ],
                                      ),
                                      Text(
                                        '$enabledCount/${pack.providers.length} providers enabled',
                                        style: const TextStyle(
                                          fontSize: 11,
                                          color: CineColors.skyAccent,
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                              ),
                              if (!pack.isDefault)
                                IconButton(
                                  icon: const Icon(Icons.delete_outline_rounded,
                                      size: 20, color: CineColors.coralAccent),
                                  onPressed: () =>
                                      controller.removeProviderPack(pack.id),
                                ),
                              Switch(
                                value: pack.enabled,
                                activeThumbColor: Colors.white,
                                activeTrackColor: CineColors.accent,
                                onChanged: (v) =>
                                    controller.toggleProviderPack(pack.id, v),
                              ),
                            ],
                          ),
                          if (expanded && pack.providers.isNotEmpty) ...[
                            const Divider(color: CineColors.dividerSubtle),
                            ...pack.providers.map((entry) {
                              return Padding(
                                padding:
                                    const EdgeInsets.symmetric(vertical: 4),
                                child: Row(
                                  children: [
                                    Expanded(
                                      child: Column(
                                        crossAxisAlignment:
                                            CrossAxisAlignment.start,
                                        children: [
                                          Text(
                                            entry.name,
                                            style: const TextStyle(
                                              fontSize: 13.5,
                                              fontWeight: FontWeight.w600,
                                              color: Colors.white,
                                            ),
                                          ),
                                          Text(
                                            'v${entry.version}${entry.formats.isNotEmpty ? ' • ${entry.formats.join(', ').toUpperCase()}' : ''}',
                                            style: const TextStyle(
                                              fontSize: 11,
                                              color: CineColors.textMuted,
                                            ),
                                          ),
                                        ],
                                      ),
                                    ),
                                    Switch(
                                      value: entry.enabled,
                                      activeThumbColor: Colors.white,
                                      activeTrackColor: CineColors.skyAccent,
                                      onChanged: (v) =>
                                          controller.toggleProviderEntry(
                                              pack.id, entry.id, v),
                                    ),
                                  ],
                                ),
                              );
                            }),
                          ],
                        ],
                      ),
                    );
                  }),
                ],
              ),
            ),
          ] else if (_selectedTab == 'Catalogs') ...[
            _SettingsCard(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Text('Stremio Catalog Addons',
                          style: Theme.of(context).textTheme.titleMedium),
                      _SmallActionPill(
                        label: '+ Add',
                        onTap: () => _showAddUrlDialog(
                          title: 'Add Stremio Catalog Addon',
                          hint: 'https://.../manifest.json',
                          onSubmit: controller.addCatalogAddon,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 10),
                  ...catalogAddons.map((addon) {
                    return Padding(
                      padding: const EdgeInsets.symmetric(vertical: 6),
                      child: Row(
                        children: [
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Row(
                                  children: [
                                    Flexible(
                                      child: Text(
                                        addon.name,
                                        maxLines: 1,
                                        overflow: TextOverflow.ellipsis,
                                        style: Theme.of(context)
                                            .textTheme
                                            .titleMedium,
                                      ),
                                    ),
                                    if (addon.isDefault) ...[
                                      const SizedBox(width: 6),
                                      BadgePill(
                                        text: 'PRIMARY',
                                        bgColor: CineColors.skyAccent
                                            .withValues(alpha: 0.2),
                                        textColor: CineColors.skyAccent,
                                      ),
                                    ],
                                  ],
                                ),
                                Text(
                                  addon.manifestUrl,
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
                          IconButton(
                            icon: const Icon(Icons.refresh_rounded,
                                size: 20, color: CineColors.textSecondary),
                            onPressed: () async {
                              await controller.refreshCatalogAddon(addon.id);
                              _showStatus('Refreshed ${addon.name}');
                            },
                          ),
                          if (!addon.isDefault)
                            IconButton(
                              icon: const Icon(Icons.delete_outline_rounded,
                                  size: 20, color: CineColors.coralAccent),
                              onPressed: () =>
                                  controller.removeCatalogAddon(addon.id),
                            ),
                          Switch(
                            value: addon.enabled,
                            activeThumbColor: Colors.white,
                            activeTrackColor: CineColors.accent,
                            onChanged: (v) =>
                                controller.toggleCatalogAddon(addon.id, v),
                          ),
                        ],
                      ),
                    );
                  }),
                ],
              ),
            ),
          ] else if (_selectedTab == 'Playback') ...[
            _SettingsCard(
              child: Column(
                children: [
                  _PreferenceRow(
                    title: 'Preferred Video Quality',
                    value: settings.preferredQuality.label,
                    onTap: () => _showEnumDialog<PreferredQuality>(
                      title: 'Preferred Video Quality',
                      values: PreferredQuality.values,
                      current: settings.preferredQuality,
                      labelOf: (v) => v.label,
                      onSelect: (v) => controller.updateSettings(
                          (s) => s.copyWith(preferredQuality: v)),
                    ),
                  ),
                  const Divider(color: CineColors.dividerSubtle),
                  _PreferenceRow(
                    title: 'Preferred Audio Language',
                    value: settings.preferredAudio.label,
                    onTap: () => _showEnumDialog<PreferredAudio>(
                      title: 'Preferred Audio Language',
                      values: PreferredAudio.values,
                      current: settings.preferredAudio,
                      labelOf: (v) => v.label,
                      onSelect: (v) => controller.updateSettings(
                          (s) => s.copyWith(preferredAudio: v)),
                    ),
                  ),
                  const Divider(color: CineColors.dividerSubtle),
                  _PreferenceRow(
                    title: 'Default Aspect Ratio',
                    value: settings.defaultAspectRatio.label,
                    onTap: () => _showEnumDialog<AspectRatioMode>(
                      title: 'Default Aspect Ratio',
                      values: AspectRatioMode.values,
                      current: settings.defaultAspectRatio,
                      labelOf: (v) => v.label,
                      onSelect: (v) => controller.updateSettings(
                          (s) => s.copyWith(defaultAspectRatio: v)),
                    ),
                  ),
                  const Divider(color: CineColors.dividerSubtle),
                  SwitchListTile(
                    contentPadding: EdgeInsets.zero,
                    title: const Text('Auto Landscape Fullscreen',
                        style: TextStyle(color: Colors.white, fontSize: 14)),
                    subtitle: const Text(
                      'Rotate automatically to landscape when playback begins',
                      style:
                          TextStyle(color: CineColors.textMuted, fontSize: 12),
                    ),
                    value: settings.autoLandscapeFullscreen,
                    activeThumbColor: Colors.white,
                    activeTrackColor: CineColors.accent,
                    onChanged: (v) => controller.updateSettings(
                        (s) => s.copyWith(autoLandscapeFullscreen: v)),
                  ),
                  const Divider(color: CineColors.dividerSubtle),
                  SwitchListTile(
                    contentPadding: EdgeInsets.zero,
                    title: const Text('Auto-Play Next Episode',
                        style: TextStyle(color: Colors.white, fontSize: 14)),
                    subtitle: const Text(
                      'Show countdown and load next episode automatically',
                      style:
                          TextStyle(color: CineColors.textMuted, fontSize: 12),
                    ),
                    value: settings.autoPlayNextEpisode,
                    activeThumbColor: Colors.white,
                    activeTrackColor: CineColors.accent,
                    onChanged: (v) => controller.updateSettings(
                        (s) => s.copyWith(autoPlayNextEpisode: v)),
                  ),
                ],
              ),
            ),
          ] else ...[
            _SettingsCard(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text('Storage & Cache',
                      style: Theme.of(context).textTheme.titleMedium),
                  const SizedBox(height: 12),
                  _StorageActionRow(
                    title: 'Offline Download Vault',
                    subtitle: '$vaultLabel stored privately inside app',
                    buttonLabel: 'Clear Vault',
                    buttonColor: CineColors.coralAccent,
                    onTap: () async {
                      await controller.deleteAllDownloads();
                      _showStatus('Cleared all offline downloads.');
                    },
                  ),
                  const Divider(color: CineColors.dividerSubtle),
                  _StorageActionRow(
                    title: 'JS Scraper Script Cache',
                    subtitle: '$scriptCacheLabel cached (6-hour TTL)',
                    buttonLabel: 'Clear Cache',
                    buttonColor: CineColors.skyAccent,
                    onTap: () async {
                      await controller.clearScriptCache();
                      _showStatus('Cleared cached JS scraper scripts.');
                    },
                  ),
                  const Divider(color: CineColors.dividerSubtle),
                  _StorageActionRow(
                    title: 'Poster & Artwork Memory Cache',
                    subtitle: 'Flush in-memory artwork cache',
                    buttonLabel: 'Clear Art',
                    buttonColor: CineColors.skyAccent,
                    onTap: () {
                      controller.clearImageCache();
                      _showStatus('Cleared artwork cache.');
                    },
                  ),
                ],
              ),
            ),
            const SizedBox(height: 12),
            _SettingsCard(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text('Build Information',
                      style: Theme.of(context).textTheme.titleMedium),
                  const SizedBox(height: 8),
                  Text(
                    'CineStream Flutter • v${_appInfo['versionName']} (${_appInfo['versionCode']})',
                    style: const TextStyle(color: Colors.white, fontSize: 13.5),
                  ),
                  const SizedBox(height: 4),
                  Text(
                    'Target ABI: ${_appInfo['abi']} • Media3 ExoPlayer + QuickJS + libtorrent4j',
                    style: const TextStyle(
                        color: CineColors.textMuted, fontSize: 12),
                  ),
                ],
              ),
            ),
          ],
        ],
      ),
    );
  }
}

class _StatColumn extends StatelessWidget {
  final String label;
  final String value;
  final Color color;

  const _StatColumn(this.label, this.value, this.color);

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        Text(
          value,
          style: TextStyle(
            fontSize: 18,
            fontWeight: FontWeight.w900,
            color: color,
          ),
        ),
        const SizedBox(height: 2),
        Text(
          label,
          style: const TextStyle(
            fontSize: 11.5,
            fontWeight: FontWeight.w600,
            color: CineColors.textMuted,
          ),
        ),
      ],
    );
  }
}

class _SettingsCard extends StatelessWidget {
  final Widget child;
  const _SettingsCard({required this.child});

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: CineColors.surfaceDark,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: CineColors.glassBorder),
      ),
      child: child,
    );
  }
}

class _SmallActionPill extends StatelessWidget {
  final String label;
  final VoidCallback onTap;

  const _SmallActionPill({required this.label, required this.onTap});

  @override
  Widget build(BuildContext context) {
    return InkWell(
      borderRadius: BorderRadius.circular(16),
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
        decoration: BoxDecoration(
          color: CineColors.surfaceElevated,
          borderRadius: BorderRadius.circular(16),
          border: Border.all(color: CineColors.glassBorder),
        ),
        child: Text(
          label,
          style: const TextStyle(
            fontSize: 11.5,
            fontWeight: FontWeight.w700,
            color: CineColors.skyAccent,
          ),
        ),
      ),
    );
  }
}

class _PreferenceRow extends StatelessWidget {
  final String title;
  final String value;
  final VoidCallback onTap;

  const _PreferenceRow({
    required this.title,
    required this.value,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 10),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Expanded(
              child: Text(title,
                  style: const TextStyle(color: Colors.white, fontSize: 14)),
            ),
            Text(
              value,
              style: const TextStyle(
                color: CineColors.skyAccent,
                fontSize: 13,
                fontWeight: FontWeight.w600,
              ),
            ),
            const SizedBox(width: 4),
            const Icon(Icons.chevron_right_rounded,
                size: 18, color: CineColors.textMuted),
          ],
        ),
      ),
    );
  }
}

class _StorageActionRow extends StatelessWidget {
  final String title;
  final String subtitle;
  final String buttonLabel;
  final Color buttonColor;
  final VoidCallback onTap;

  const _StorageActionRow({
    required this.title,
    required this.subtitle,
    required this.buttonLabel,
    required this.buttonColor,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 8),
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(title,
                    style: const TextStyle(
                        color: Colors.white,
                        fontSize: 13.5,
                        fontWeight: FontWeight.w600)),
                Text(subtitle,
                    style: const TextStyle(
                        color: CineColors.textMuted, fontSize: 11.5)),
              ],
            ),
          ),
          OutlinedButton(
            style: OutlinedButton.styleFrom(
              foregroundColor: buttonColor,
              side: BorderSide(color: buttonColor.withValues(alpha: 0.4)),
              shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(12)),
            ),
            onPressed: onTap,
            child: Text(buttonLabel, style: const TextStyle(fontSize: 12)),
          ),
        ],
      ),
    );
  }
}
