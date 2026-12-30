package ir.translator;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.print.*;
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
  private ValueCallback<Uri[]> callback;
  private WebView web, printer;

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    web = new WebView(this);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setDomStorageEnabled(true);
    web.addJavascriptInterface(this, "Android");
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        callback = cb;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT).setType("*/*");
        startActivityForResult(i, 1);
        return true;
      }
    });
    setContentView(web);
    try (InputStream in = getAssets().open("index.html")) {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
      web.loadDataWithBaseURL("https://localhost/", new String(out.toByteArray(), StandardCharsets.UTF_8), "text/html", "utf-8", null);
    } catch (IOException e) { throw new RuntimeException(e); }
  }

  @Override protected void onActivityResult(int req, int res, Intent data) {
    if (req == 2) {
      if (res != RESULT_OK || data == null || pending == null) return;
      String msg = "ذخیره شد";
      try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
        out.write(pending);
      } catch (Exception e) { msg = "ذخیره نشد: " + e.getMessage(); }
      Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
      return;
    }
    if (callback == null) return;
    callback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
    callback = null;
  }

  private byte[] pending;

  @JavascriptInterface public void save(String name, String mime, String base64) {
    pending = Base64.decode(base64, Base64.DEFAULT);
    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
        .setType(mime).putExtra(Intent.EXTRA_TITLE, name);
    runOnUiThread(() -> startActivityForResult(i, 2));
  }

  @JavascriptInterface public void print(String html) {
    runOnUiThread(() -> {
      printer = new WebView(this);
      printer.setWebViewClient(new WebViewClient() {
        @Override public void onPageFinished(WebView v, String url) {
          ((PrintManager) getSystemService(PRINT_SERVICE)).print("translation",
              v.createPrintDocumentAdapter("translation"), new PrintAttributes.Builder().build());
        }
      });
      printer.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
    });
  }
}
