# PixExt keeps the JavaScript bridge.
-keepclassmembers class app.pixext.converter.MainActivity$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}
