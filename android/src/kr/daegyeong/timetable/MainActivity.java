package kr.daegyeong.timetable;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

/** 웹 앱(index.html)을 그대로 띄우고, 저장 구간이 바뀌면 위젯에 넘겨준다. */
public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        WebView w = new WebView(this);
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setDomStorageEnabled(true);   // 저장 구간(localStorage)
        // 앱 안의 로컬 파일만 열고 외부 페이지로 나가지 않으므로 브리지 노출 범위는 이 페이지뿐
        w.addJavascriptInterface(new Bridge(getApplicationContext()), "Widget");
        w.loadUrl("file:///android_asset/index.html");
        setContentView(w);
    }

    static final class Bridge {
        private final Context c;
        Bridge(Context c) { this.c = c; }

        @JavascriptInterface public void save(String json) {
            if (json == null || json.length() > 2_000_000) return;
            c.getSharedPreferences("widget", Context.MODE_PRIVATE).edit().putString("data", json).apply();
            TimetableWidget.updateAll(c);
        }
    }
}
