import 'dart:io';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;
import 'package:path_provider/path_provider.dart';
import 'player.dart';
import 'native.dart';

final progress = ValueNotifier<Map<String, String>>({});
void _set(String k, String v) => progress.value = {...progress.value, k: v};

Future<Directory> _dir() async =>
    Directory('${(await getApplicationDocumentsDirectory()).path}/videos').create(recursive: true);

Future<void> download(String url, String title, Map<String, String> headers) async {
  final name = '${title.replaceAll(RegExp(r'[^\w ]'), '')}_${DateTime.now().millisecondsSinceEpoch}.mp4';
  final client = http.Client();
  try {
    _set(name, 'Shuru ho raha hai');
    final res = await client.send(http.Request('GET', Uri.parse(url))..headers.addAll(headers));
    if (res.statusCode != 200) throw Exception();
    final part = File('${(await _dir()).path}/$name.part');
    final out = part.openWrite();
    var got = 0, shown = 0;
    await out.addStream(res.stream.map((b) {
      got += b.length;
      if (got - shown > 1000000) {
        shown = got;
        _set(name, '${got ~/ 1000000} MB');
      }
      return b;
    }));
    await out.close();
    await part.rename(part.path.replaceAll('.part', ''));
    _set(name, 'Poora ho gaya');
  } catch (_) {
    _set(name, 'Fail ho gaya');
  } finally {
    client.close();
  }
}

class Downloads extends StatelessWidget {
  const Downloads({super.key});
  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('Downloads')),
        body: ValueListenableBuilder(
          valueListenable: progress,
          builder: (_, Map<String, String> p, __) => FutureBuilder<List<FileSystemEntity>>(
            future: _dir().then((d) => d.list().toList()),
            builder: (_, snap) => ListView(children: [
              FutureBuilder(
                future: native.invokeMethod<String>('downloadStatus'),
                builder: (_, t) => (t.data ?? '').isEmpty ? const SizedBox() : ListTile(title: const Text('Torrent download'), subtitle: Text(t.data!)),
              ),
              for (final e in p.entries)
                if (e.value != 'Poora ho gaya') ListTile(title: Text(e.key), subtitle: Text(e.value)),
              for (final f in snap.data ?? <FileSystemEntity>[])
                if (f.path.endsWith('.mp4'))
                  ListTile(
                    leading: const Icon(Icons.play_circle),
                    title: Text(f.uri.pathSegments.last),
                    onTap: () => Navigator.push(context, MaterialPageRoute(builder: (_) => Player(f.path, 'Offline', const {}))),
                    trailing: IconButton(icon: const Icon(Icons.delete_outline), onPressed: () async {
                      await f.delete();
                      progress.value = {...progress.value}..remove(f.uri.pathSegments.last);
                    }),
                  ),
            ]),
          ),
        ),
      );
}
