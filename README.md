<p align="center">
  <img src="icon.png" width="96" alt="Webins icon">
</p>

# Webins

A browser inside an Xed-Editor tab. Search docs, preview your local web project, and upload or download files without leaving the editor.

**Version 0.1.7**

## What's new in 0.1.7

- Search engine menu with five engines
- File downloads with a destination folder
- File uploads with a built-in file picker
- English interface and a new icon
- Fixed the address bar being hidden behind the page

## Features

- **Browser tabs** next to your code. Open as many as you need (Web 1, Web 2, ...).
- **Navigation:** back, forward, reload, and a loading progress bar.
- **Search engines:** Google, DuckDuckGo, Bing, Brave, and Startpage. Your choice is remembered.
- **Local preview:** open `localhost`, `127.0.0.1`, or `192.168.x.x` addresses.
- **Uploads:** built-in picker to choose files from internal storage.
- **Downloads:** choose the file name and destination folder. Existing files are never overwritten.

## Requirements

- Xed-Editor with version code 115 or newer (3.5.2 works).
- Storage permission for Xed-Editor, to upload or download files.

## Installation

1. Open the **Actions** tab of this repository and pick the latest successful **Build Webins** run.
2. Download the `Webins` artifact and extract it to get the `.xed` file.
3. Install the `.xed` file from the extensions screen in Xed-Editor.
4. Restart Xed-Editor.

## Usage

1. Open any file so the editor toolbar is visible.
2. Tap the **magnifier** icon added by Webins.
3. Type in the address bar and press **Go**.

| You type | Result |
| --- | --- |
| `github.com` | Opens `https://github.com` |
| `kotlin tutorial` | Searches with the selected engine |
| `localhost:3000` | Opens your local server |

Tap **▼** next to the address bar to change the search engine.

### Previewing your project

Webins cannot open files from storage directly. Start a local server in the Xed terminal (requires Python):

```sh
cd your-project
python3 -m http.server 3000
```

Then open `localhost:3000` in a Webins tab.

### Uploading files

Tap the upload button on a web page. Browse to your file, tick it, then tap **Upload**. You can pick several files when the site allows it. The picker is only for choosing files; it cannot rename, move, or delete them.

### Downloading files

Tap a download link, check the file name and folder, then tap **Download**. The default folder is `/storage/emulated/0/Download`, and the last folder you used is remembered.

## Limitations

- `blob:` and `data:` downloads are not supported.
- Uploading from the camera or cloud storage apps is not supported.
- Downloads have no progress bar and stop if Xed-Editor is killed.
- Links such as `mailto:` or `intent:` are blocked.

## Building

Requires JDK 21 and the Android SDK.

```sh
sh ./compileDebug     # debug build
sh ./compileRelease   # release build
```

The `.xed` file is written to the `output/` folder. Every push to `main` also builds it with GitHub Actions.

## License

[Apache License 2.0](LICENSE)
