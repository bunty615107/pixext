# PixExt

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**PixExt is an on-device file converter for images, documents, spreadsheets, audio, video, archives, and data files. Nothing is uploaded.**

It is an Android-style web app (also packaged as an Android APK): pick one or more files, choose an output format, and download the result.

## Why it matters

Most online converters ask you to upload your files to someone else's server. PixExt does the conversion in the browser (or inside the Android app's WebView), so documents, photos, and recordings stay on your device. Recent conversions are kept locally in IndexedDB.

## Features

- **Images**: PNG, JPEG, WebP, GIF, BMP, ICO, AVIF, and SVG (an SVG wrapper with the image embedded)
- **Documents**: PDF, TXT, Markdown, HTML, DOCX, RTF, and EPUB
- **Spreadsheets and data**: CSV, TSV, XLSX, JSON, YAML, and XML
- **Audio / video**: WAV, MP3, OGG, and WebM output where the browser supports it (encoding uses the browser's `MediaRecorder`, so availability depends on the browser)
- **Archives and encodings**: ZIP pack/unpack, Base64, and hex dumps
- **Batch conversion**: select multiple files at once, then use **Download all** (results are bundled into a ZIP)
- **Merge to PDF**: combine two or more converted images/PDFs into a single PDF
- **Image options**: lossy quality, resize presets (4K, 1080p, 720p, 512px, 256px), and flattening transparency to white or black
- **Recents**: the last 40 conversions are stored locally on the device and can be deleted or cleared
- **Settings**: preferred output format, default lossy quality, and transparency flattening
- **Installable**: can be added to the home screen from the browser menu as a full-screen app

Which output formats are offered depends on the detected input type (image, PDF, document, spreadsheet, data, audio, video, archive, or binary).

## Tech stack

- TypeScript, React 19, TanStack Start / TanStack Router
- Vite, Tailwind CSS 4, Zustand, Radix UI primitives, lucide-react
- Conversion libraries: pdf-lib, pdfjs-dist, docx, mammoth, marked, turndown, SheetJS (`xlsx`), fflate, gifenc, lamejs
- Android wrapper: Java `WebView` app (`android/`) that serves the bundled web app from local assets via `WebViewAssetLoader`

## Run locally

Requires Node.js (developed with Node 24) and npm.

```bash
git clone https://github.com/bunty615107/pixext.git
cd pixext
npm install
npm run dev
```

The dev server listens on port 8080 (`http://localhost:8080`).

Other scripts from `package.json`:

| Command | Purpose |
| --- | --- |
| `npm run build` | Production build (`vite build`) followed by `npm run db:migrate` |
| `npm run preview` | Preview the production build |
| `npm run typecheck` | TypeScript type check |
| `npm run lint` | ESLint |
| `npm test` | Node test runner for `scripts/` and library tests |
| `npm run format` | Prettier |

### Known issues

On the current `main` branch, the `escapeHtml` helper in `src/lib/converters/pdf.ts` (around line 193) contains HTML-escaped text: the five-character sequences for ampersand, less-than, greater-than, and the six-character sequence for a double quote appear literally instead of the plain characters. Because of this, `npm run build` fails with an "Unterminated string" parse error, and the converter code that imports this module does not load in the dev server. This needs a small source fix before the web build works again.

## Android app

- A prebuilt APK is included at [`apk/PixExt-1.0.0.apk`](apk/PixExt-1.0.0.apk).
- The wrapper project lives in [`android/`](android/) (application ID `app.pixext.converter`, minSdk 24, targetSdk/compileSdk 35). It does not include a Gradle wrapper, so build it with a local Gradle/Android Studio installation.
- The web build output has to be placed in the Android assets folder before building the APK; those assets are not committed to the repository.

## Project layout

```
src/components/        UI: app shell, convert, recents, and settings views
src/lib/converters/    Format detection and per-type converters
src/lib/history.ts     Local IndexedDB storage for Recents
src/store/converter.ts App state
android/               Android WebView wrapper
apk/                   Prebuilt Android APK
```

## Contributing

Contributions are welcome. Please open an issue to discuss bugs or ideas, then:

1. Fork the repository and create a branch.
2. Make your change, and run `npm run lint` and `npm run typecheck`.
3. Open a pull request describing what changed and how you tested it.

## License

PixExt is released under the [MIT License](LICENSE).
