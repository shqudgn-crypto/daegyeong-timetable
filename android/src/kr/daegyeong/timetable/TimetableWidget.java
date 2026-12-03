package kr.daegyeong.timetable;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

public class TimetableWidget extends AppWidgetProvider {
    static final String REFRESH = "kr.daegyeong.timetable.REFRESH";
    private static final int[] ROW = {R.id.row0, R.id.row1, R.id.row2};
    private static final int[] NAME = {R.id.name0, R.id.name1, R.id.name2};
    private static final int[] TIME = {R.id.time0, R.id.time1, R.id.time2};
    private static final int[] MORE = {R.id.more0, R.id.more1, R.id.more2};

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { updateAll(c); }

    @Override public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        String a = i.getAction();
        if (REFRESH.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a)) updateAll(c);
    }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, TimetableWidget.class));
        if (ids.length == 0) return;

        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));

        long refreshAt = System.currentTimeMillis() + 30 * 60_000L;
        int shown = 0;
        try {
            JSONObject data = new JSONObject(c.getSharedPreferences("widget", Context.MODE_PRIVATE).getString("data", "{}"));
            Set<String> holidays = new HashSet<>();
            JSONArray hs = data.optJSONArray("holidays");
            for (int i = 0; hs != null && i < hs.length(); i++) holidays.add(hs.optString(i));
            JSONArray routes = data.optJSONArray("routes");
            Calendar now = Calendar.getInstance();
            // shortcut: 저장 구간 앞 3개만 보임. 더 필요하면 ListView(RemoteViewsService)로 교체
            for (int i = 0; routes != null && i < routes.length() && shown < ROW.length; i++) {
                final JSONObject r = routes.getJSONObject(i);
                Schedule.Result res = Schedule.next(new Schedule.Source() {   // 람다는 android.jar로 컴파일 안 돼서 익명 클래스
                    @Override public int[][] trains(boolean hol) { return toArray(r.optJSONArray(hol ? "holiday" : "weekday")); }
                }, holidays, now);
                v.setViewVisibility(ROW[shown], View.VISIBLE);
                v.setTextViewText(NAME[shown], r.optString("from") + " → " + r.optString("to"));
                v.setTextViewText(TIME[shown], res.time);
                v.setTextViewText(MORE[shown], res.more);
                refreshAt = Math.min(refreshAt, res.refreshAt);
                shown++;
            }
        } catch (Exception e) {
            shown = 0;   // 저장값이 깨졌으면 빈 안내만 띄운다(앱을 열면 다시 저장됨)
        }
        for (int i = shown; i < ROW.length; i++) v.setViewVisibility(ROW[i], View.GONE);
        v.setViewVisibility(R.id.empty, shown == 0 ? View.VISIBLE : View.GONE);
        m.updateAppWidget(ids, v);

        // 다음 열차가 떠나는 순간 다시 그림. RTC(깨우지 않음): 화면 꺼져 있으면 켜질 때 갱신 → 배터리 거의 안 씀
        Intent ri = new Intent(c, TimetableWidget.class).setAction(REFRESH);
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, ri, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).setWindow(AlarmManager.RTC, refreshAt, 30_000L, pi);
    }

    private static int[][] toArray(JSONArray a) {
        if (a == null) return new int[0][];
        int[][] out = new int[a.length()][];
        for (int i = 0; i < a.length(); i++) {
            JSONArray t = a.optJSONArray(i);
            out[i] = new int[]{t == null ? 0 : t.optInt(0), t == null ? 0 : t.optInt(1)};
        }
        return out;
    }
}
