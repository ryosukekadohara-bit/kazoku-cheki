package jp.family.cheki;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private ValueCallback<Uri[]> callback;
    private Uri cameraUri;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WebView web = new WebView(this);
        setContentView(web);
        web.setFitsSystemWindows(true);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.addJavascriptInterface(this, "AndroidApp");
        web.setWebViewClient(new WebViewClient() {
            // 組み込んだ画面を読み込む。それ以外の通信は行わない
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (HOST.equals(r.getUrl().getHost()) && "/index.html".equals(r.getUrl().getPath())) {
                    try {
                        return new WebResourceResponse("text/html", "UTF-8", getAssets().open("index.html"));
                    } catch (IOException e) {
                        return null;
                    }
                }
                return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !HOST.equals(r.getUrl().getHost());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (callback != null) callback.onReceiveValue(null);
                callback = cb;
                cameraUri = null;
                Intent intent;
                if (p.isCaptureEnabled()) {
                    cameraUri = newImage("photo");
                    intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                            .putExtra(MediaStore.EXTRA_OUTPUT, cameraUri)
                            .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                } else {
                    intent = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*");
                }
                try {
                    startActivityForResult(intent, 1);
                } catch (Exception e) {
                    callback.onReceiveValue(null);
                    callback = null;
                    toast("カメラまたはアルバムを開けませんでした");
                }
                return true;
            }
        });
        web.loadUrl("https://" + HOST + "/index.html");
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (callback == null) return;
        Uri uri = null;
        if (result == RESULT_OK) {
            uri = cameraUri != null ? cameraUri : (data != null ? data.getData() : null);
        } else if (cameraUri != null) {
            getContentResolver().delete(cameraUri, null, null);
        }
        callback.onReceiveValue(uri == null ? null : new Uri[]{uri});
        callback = null;
    }

    private Uri newImage(String kind) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, "cheki-" + kind + "-" + System.currentTimeMillis() + ".jpg");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/KazokuCheki");
        return getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
    }

    private void toast(String text) {
        runOnUiThread(() -> Toast.makeText(this, text, Toast.LENGTH_LONG).show());
    }

    @JavascriptInterface
    public void save(String base64) {
        try {
            byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
            try (OutputStream out = getContentResolver().openOutputStream(newImage("card"))) {
                out.write(bytes);
            }
            toast("写真アプリに保存しました");
        } catch (Exception e) {
            toast("保存できませんでした");
        }
    }
}
