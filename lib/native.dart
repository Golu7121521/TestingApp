import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'player.dart';

const native = MethodChannel('native');

String magnet(Map s) {
  final trackers = [for (final t in s['sources'] ?? []) '$t'.replaceFirst('tracker:', '')]
      .where((t) => t.startsWith('udp') || t.startsWith('http'))
      .toList();
  if (trackers.isEmpty) trackers.add('udp://tracker.opentrackr.org:1337/announce');
  return 'magnet:?xt=urn:btih:${s['infoHash']}${trackers.map((t) => '&tr=${Uri.encodeComponent(t)}').join()}';
}

Future<List<Map<String, dynamic>>> scrape(String repos, int tmdb, String type, String id) async {
  final p = id.split(':');
  try {
    final r = await native.invokeListMethod('scrape', {
      'repos': repos, 'tmdb': tmdb, 'type': type,
      'season': type == 'series' && p.length >= 3 ? int.tryParse(p[p.length - 2]) : null,
      'episode': type == 'series' && p.length >= 3 ? int.tryParse(p.last) : null,
    });
    return [for (final x in r ?? []) {...jsonDecode(x['json']) as Map<String, dynamic>, 'addon': x['addon']}];
  } catch (_) {
    return [];
  }
}

class TorrentPage extends StatefulWidget {
  const TorrentPage(this.stream, this.title, {super.key});
  final Map stream;
  final String title;
  @override
  State<TorrentPage> createState() => _TorrentPageState();
}

class _TorrentPageState extends State<TorrentPage> {
  String text = 'Torrent shuru ho raha hai…';
  String? url;
  Timer? timer;
  @override
  void initState() {
    super.initState();
    native.invokeMethod('start', {'magnet': magnet(widget.stream), 'idx': widget.stream['fileIdx']});
    timer = Timer.periodic(const Duration(seconds: 1), (_) async {
      final s = await native.invokeMapMethod('status');
      if (!mounted || s == null) return;
      final ready = url == null && s['url'] != null;
      setState(() {
        text = s['error'] ?? s['text'];
        url = s['url'] ?? url;
      });
      if (ready) play();
    });
  }

  void play() => Navigator.push(context, MaterialPageRoute(builder: (_) => Player(url!, widget.title, const {})));

  @override
  void dispose() {
    timer?.cancel();
    native.invokeMethod('stop');
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: Text(widget.title)),
        body: Center(child: Column(mainAxisSize: MainAxisSize.min, children: [
          Text(text, textAlign: TextAlign.center),
          const SizedBox(height: 20),
          if (url != null) FilledButton(onPressed: play, child: const Text('Play')),
        ])),
      );
}
