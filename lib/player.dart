import 'dart:io';
import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:flutter/services.dart';
import 'package:video_player/video_player.dart';

class Player extends StatefulWidget {
  const Player(this.url, this.title, this.headers, {super.key});
  final String url, title;
  final Map<String, String> headers;
  @override
  State<Player> createState() => _PlayerState();
}

class _PlayerState extends State<Player> {
  late final c = widget.url.startsWith('/')
      ? VideoPlayerController.file(File(widget.url))
      : VideoPlayerController.networkUrl(Uri.parse(widget.url), httpHeaders: widget.headers);
  SharedPreferences? store;
  String? error;
  @override
  void initState() {
    super.initState();
    SystemChrome.setPreferredOrientations([DeviceOrientation.landscapeLeft, DeviceOrientation.landscapeRight]);
    c.initialize().then((_) async {
      store = await SharedPreferences.getInstance();
      if (mounted) {
        await c.seekTo(Duration(seconds: store!.getInt('pos:${widget.url}') ?? 0));
        c.addListener(() {
          if (mounted) setState(() {});
        });
        setState(() {});
        c.play();
      }
    }).catchError((e) {
      if (mounted) setState(() => error = 'Video play nahi hua');
    });
  }

  @override
  void dispose() {
    SystemChrome.setPreferredOrientations([]);
    if (c.value.isInitialized) {
      final done = c.value.position >= c.value.duration - const Duration(seconds: 30);
      store?.setInt('pos:${widget.url}', done ? 0 : c.value.position.inSeconds);
    }
    c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        backgroundColor: Colors.black,
        appBar: AppBar(title: Text(widget.title), backgroundColor: Colors.black),
        body: Center(
          child: error != null
              ? Text(error!)
              : !c.value.isInitialized
                  ? const CircularProgressIndicator()
                  : Column(children: [
                      Expanded(child: GestureDetector(
                          onTap: () => c.value.isPlaying ? c.pause() : c.play(),
                          child: Center(child: AspectRatio(aspectRatio: c.value.aspectRatio, child: VideoPlayer(c))))),
                      VideoProgressIndicator(c, allowScrubbing: true, padding: const EdgeInsets.all(16)),
                      Row(mainAxisAlignment: MainAxisAlignment.center, children: [
                        IconButton(icon: const Icon(Icons.replay_10), onPressed: () => c.seekTo(c.value.position - const Duration(seconds: 10))),
                        IconButton(iconSize: 40, icon: Icon(c.value.isPlaying ? Icons.pause : Icons.play_arrow),
                            onPressed: () => c.value.isPlaying ? c.pause() : c.play()),
                        IconButton(icon: const Icon(Icons.forward_10), onPressed: () => c.seekTo(c.value.position + const Duration(seconds: 10))),
                        PopupMenuButton<double>(icon: const Icon(Icons.speed), onSelected: c.setPlaybackSpeed,
                            itemBuilder: (_) => [for (final x in [0.5, 1.0, 1.25, 1.5, 2.0]) PopupMenuItem(value: x, child: Text('${x}x'))]),
                      ]),
                    ]),
        ),
      );
}
