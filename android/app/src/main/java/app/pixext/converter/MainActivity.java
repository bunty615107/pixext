package app.pixext.converter;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebViewAssetLoader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
    private static final String START = "https://appassets.androidplatform.net/index.html";
    private WebView webView;
    private ValueCallback<Uri[]> fileCallback;
    private final Map<String, Transfer> transfers = new HashMap<>();

    private final ActivityResultLauncher<Intent> filePicker =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            ValueCallback<Uri[]> callback = fileCallback;
            fileCallback = null;
            if (callback == null) return;
            Uri[] uris = null;
            if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                Intent data = result.getData();
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    uris = new Uri[count];
                    for (int i = 0; i < count; i++) uris[i] = data.getClipData().getItemAt(i).getUri();
                } else if (data.getData() != null) {
                    uris = new Uri[] { data.getData() };
                }
            }
            callback.onReceiveValue(uris);
        });

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WebViewAssetLoader assets = new WebViewAssetLoader.Builder()
            .addPathHandler("/", new WebViewAssetLoader.AssetsPathHandler(this))
            .build();

        webView = new WebView(this);
        setContentView(webView);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(false);
        settings.setDatabaseEnabled(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.setSafeBrowsingEnabled(false);
        }
        webView.setBackgroundColor(0xFF0E0E0C);
        webView.addJavascriptInterface(new Bridge(), "PixExtNative");
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent intent = params.createIntent();
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try {
                    filePicker.launch(intent);
                } catch (Exception error) {
                    fileCallback = null;
                    callback.onReceiveValue(null);
                    return false;
                }
                return true;
            }
        });
        webView.setWebViewClient(new android.webkit.WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return assets.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(BRIDGE, null);
            }
        });
        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) ->
            webView.evaluateJavascript(BRIDGE, null));
        if (savedInstanceState != null) webView.restoreState(savedInstanceState);
        else webView.loadUrl(START);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        webView.saveState(outState);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    private void saveBytes(String name, byte[] bytes) {
        String safe = name.replaceAll("[\\\\/:*?\"<>|]", "-");
        if (safe.isBlank()) safe = "pixext.bin";
        try {
            OutputStream out;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, safe);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/PixExt");
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) throw new IllegalStateException("Downloads is unavailable");
                out = getContentResolver().openOutputStream(uri);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "PixExt");
                if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Could not create Downloads/PixExt");
                out = new FileOutputStream(new File(dir, safe));
            }
            if (out == null) throw new IllegalStateException("Could not open the download");
            out.write(bytes);
            out.close();
            String saved = safe;
            runOnUiThread(() -> Toast.makeText(this, "Saved " + saved, Toast.LENGTH_SHORT).show());
        } catch (Exception error) {
            runOnUiThread(() -> Toast.makeText(this, "Could not save the file", Toast.LENGTH_SHORT).show());
        }
    }

    private static final class Transfer {
        final String name;
        final File file;
        Transfer(String name, File file) {
            this.name = name;
            this.file = file;
        }
    }

    private final class Bridge {
        @JavascriptInterface
        public void begin(String id, String name) {
            try {
                transfers.put(id, new Transfer(name, File.createTempFile("pixext-", ".part", getCacheDir())));
            } catch (Exception ignored) {
                transfers.remove(id);
            }
        }

        @JavascriptInterface
        public void chunk(String id, String base64) {
            Transfer transfer = transfers.get(id);
            if (transfer == null) return;
            try (FileOutputStream out = new FileOutputStream(transfer.file, true)) {
                out.write(Base64.decode(base64, Base64.DEFAULT));
            } catch (Exception ignored) {
                transfers.remove(id);
            }
        }

        @JavascriptInterface
        public void end(String id) {
            Transfer transfer = transfers.remove(id);
            if (transfer == null) return;
            try {
                byte[] bytes = java.nio.file.Files.readAllBytes(transfer.file.toPath());
                transfer.file.delete();
                saveBytes(transfer.name, bytes);
            } catch (Exception error) {
                transfer.file.delete();
            }
        }
    }

    private static final String BRIDGE = """
        (function(){
          if (window.__pixextNative) return;
          window.__pixextNative = true;
          document.addEventListener('click', function(event){
            var node = event.target;
            var link = node && node.closest ? node.closest('a[download]') : null;
            if (!link || !link.href || link.href.indexOf('blob:') !== 0) return;
            event.preventDefault();
            event.stopPropagation();
            var name = link.getAttribute('download') || 'pixext.bin';
            fetch(link.href).then(function(res){ return res.arrayBuffer(); }).then(function(buffer){
              var id = String(Date.now()) + Math.random().toString(16).slice(2);
              PixExtNative.begin(id, name);
              var bytes = new Uint8Array(buffer);
              var size = 48000;
              var i = 0;
              function next(){
                if (i >= bytes.length) { PixExtNative.end(id); return; }
                var end = Math.min(bytes.length, i + size);
                var slice = bytes.subarray(i, end);
                var bin = '';
                for (var j = 0; j < slice.length; j++) bin += String.fromCharCode(slice[j]);
                PixExtNative.chunk(id, btoa(bin));
                i = end;
                setTimeout(next, 0);
              }
              next();
            }).catch(function(){});
          }, true);
        })();
        """;
}
