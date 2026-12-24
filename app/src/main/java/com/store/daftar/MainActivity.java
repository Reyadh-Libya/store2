package com.store.daftar;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.*;
import android.widget.Toast;
import java.io.OutputStream;

public class MainActivity extends Activity {
  private WebView web;
  private String target;
  @JavascriptInterface public void scan(String to) {
    target = to;
    runOnUiThread(() -> startActivityForResult(new Intent(this, ScanActivity.class), 2));
  }
  private ValueCallback<Uri[]> picker;
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    WebView w = new WebView(this);
    web = w;
    w.getSettings().setJavaScriptEnabled(true);
    w.getSettings().setDomStorageEnabled(true);
    w.getSettings().setSupportMultipleWindows(false);
    w.addJavascriptInterface(this, "Android");
    w.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (Exception e) {}
        return true;
      }
    });
    w.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (picker != null) picker.onReceiveValue(null);
        picker = cb;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        startActivityForResult(i, 1);
        return true;
      }
    });
    setContentView(w);
    w.loadUrl("file:///android_asset/index.html");
  }
  @Override protected void onActivityResult(int q, int r, Intent d) {
    if (q == 2) {
      if (r == RESULT_OK && d != null) web.evaluateJavascript("onScan(" + org.json.JSONObject.quote(target) + "," + org.json.JSONObject.quote(d.getStringExtra("code")) + ")", null);
      return;
    }
    if (picker != null) picker.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r, d));
    picker = null;
  }
  @JavascriptInterface public boolean save(String name, String data) {
    try {
      ContentValues v = new ContentValues();
      v.put(MediaStore.Downloads.DISPLAY_NAME, name);
      Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
      try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(Base64.decode(data, Base64.DEFAULT)); }
      runOnUiThread(() -> Toast.makeText(this, "حُفظ في التنزيلات: " + name, Toast.LENGTH_LONG).show());
      return true;
    } catch (Exception e) { return false; }
  }
}
