# LaterBox

A minimalistic, fast, ad-free personal Android app inspired by SnapTube — built to sync your **YouTube Watch Later** queue, browse your **playlists**, watch videos **without ads**, and **download in multiple resolutions** (360p–4K MP4 or M4A audio).

## Highlights

- **Real Watch Later sync** — Sign in with your Gmail/YouTube account inside a private on-device WebView (or import a Netscape `cookies.txt` file). Cookies stay strictly inside app-private storage (`filesDir`) and never touch external servers.
- **Your Playlists & Saved List** — Browse your YouTube playlists, keep a local LaterBox Saved list, paste any YouTube URL, or **Share** straight from the YouTube app into LaterBox.
- **Ad-Free Player** — Built-in Media3 ExoPlayer with speed control (`1x`–`2x`), fullscreen landscape mode, and offline playback.
- **Multi-Resolution Downloads (Zero-FFmpeg)** — Uses `yt-dlp` (`youtubedl-android`) paired with Android's native `MediaExtractor` + `MediaMuxer` to losslessly merge 1080p/1440p/4K H.264 video + AAC audio without bundling a heavy FFmpeg binary (also avoids the missing `libc++_shared.so` issue in `ffmpeg:0.18.1`).
- **One-Tap Engine Updates** — Update `yt-dlp` nightly right from **Settings** whenever YouTube changes its player format.
- **Clean OLED UI** — Material 3 with Dark (OLED), Light, and System themes. Zero ads, zero trackers, zero clutter.

## Where files are saved

All completed downloads are published via Android `MediaStore` to:

```text
Downloads/LaterBox/
```

So they show up immediately in your phone's Files, Gallery, and Music apps.

## Build APK

Built automatically via **GitHub Actions** ([build-apk.yml](.github/workflows/build-apk.yml)) on every push to `main` and published as a GitHub Release on `v*` tags.

Locally (requires JDK 17+, Android SDK 35, Gradle 8.8):

```bash
gradle testDebugUnitTest assembleRelease
```

The release APK targets `arm64-v8a` for modern Android phones and is signed with the default debug key so it installs directly after downloading.
