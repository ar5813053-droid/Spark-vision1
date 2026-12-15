# SK Vision — keep JS bridge names
-keepclassmembers class com.skvision.app.SKVisionBridge {
    @android.webkit.JavascriptInterface <methods>;
}
