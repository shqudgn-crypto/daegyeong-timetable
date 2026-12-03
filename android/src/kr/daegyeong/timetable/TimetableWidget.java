package kr.daegyeong.timetable;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

/** 위젯 공통. 실제 위젯은 중간(구간 2개 나란히)·작은(첫 구간 하나) 두 가지. */
public class TimetableWidget extends AppWidgetProvider {
    public static class Medium extends TimetableWidget {}
    public static class Small extends TimetableWidget {}

    static final String REFRESH = "kr.daegyeong.timetable.REFRESH";
    private static final int[] SLOT = {R.id.slot0, R.id.slot1};
    private static final int[] NAME = {R.id.name0, R.id.name1};
    private static final int[] TIME = {R.id.time0, R.id.time1};
    private static final int[] LEFT = {R.id.left0, R.id.left1};
    private static final int[] MORE = {R.id.more0, R.id.more1};
    private static final int WHITE = 0xffffffff, SOON = 0xffffc24a;

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { updateAll(c); }

    @Override public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        String a = i.getAction();
        if (REFRESH.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a)) updateAll(c);
    }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        JSONObject data;
        try { data = new JSONObject(c.getSharedPreferences("widget", Context.MODE_PRIVATE).getString("data", "{}")); }
        catch (Exception e) { data = new JSONObject(); }   // 깨졌으면 빈 안내(앱을 열면 다시 저장됨)
        boolean any = false;
        any |= draw(c, m, data, Medium.class, R.layout.widget_medium, 2);
        any |= draw(c, m, data, Small.class, R.layout.widget_small, 1);
        if (any) scheduleNextMinute(c);
    }

    private static boolean draw(Context c, AppWidgetManager m, JSONObject data, Class<?> kind, int layout, int slots) {
        int[] ids = m.getAppWidgetIds(new ComponentName(c, kind));
        if (ids.length == 0) return false;
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));

        Set<String> holidays = new HashSet<>();
        JSONArray hs = data.optJSONArray("holidays");
        for (int i = 0; hs != null && i < hs.length(); i++) holidays.add(hs.optString(i));
        JSONArray routes = data.optJSONArray("routes");
        Calendar now = Calendar.getInstance();
        long nowMs = now.getTimeInMillis();

        int shown = 0;
        Boolean holidayShown = null;
        for (int i = 0; routes != null && i < routes.length() && shown < slots; i++) {
            final JSONObject r = routes.optJSONObject(i);
            if (r == null) continue;
            Schedule.Result res = Schedule.next(new Schedule.Source() {   // 람다는 android.jar로 컴파일 안 돼서 익명 클래스
                @Override public int[][] trains(boolean hol) { return toArray(r.optJSONArray(hol ? "holiday" : "weekday")); }
            }, holidays, now);

            String left, time, more;
            if (res.depAt == 0) { left = "–"; time = "열차 없음"; more = ""; }
            else {
                left = res.tomorrow ? "첫차" : Schedule.until(res.depAt, nowMs);
                time = Schedule.fmt(res.dep) + " → " + Schedule.fmt(res.arr) + " · " + (res.arr - res.dep) + "분";
                StringBuilder sb = new StringBuilder(res.tomorrow ? "오늘 운행 끝" : res.after.length == 0 ? "막차" : "다음");
                if (!res.tomorrow) for (int k = 0; k < res.after.length; k++) sb.append(k == 0 ? " " : " · ").append(Schedule.fmt(res.after[k]));
                more = sb.toString();
                if (holidayShown == null && !res.tomorrow) holidayShown = res.holiday;
            }
            v.setViewVisibility(SLOT[shown], View.VISIBLE);
            v.setTextViewText(NAME[shown], r.optString("from") + " → " + r.optString("to"));
            v.setTextViewText(TIME[shown], time);
            v.setTextViewText(MORE[shown], more);
            v.setTextViewText(LEFT[shown], smallUnits(left));
            v.setTextColor(LEFT[shown], res.depAt != 0 && !res.tomorrow && Schedule.soon(res.depAt, nowMs) ? SOON : WHITE);
            shown++;
        }
        for (int i = shown; i < slots; i++) v.setViewVisibility(SLOT[i], View.GONE);
        v.setViewVisibility(R.id.empty, shown == 0 ? View.VISIBLE : View.GONE);
        if (slots > 1) v.setTextViewText(R.id.head, holidayShown == null ? "대경선" : holidayShown ? "대경선 · 주말·휴일 시간표" : "대경선 · 평일 시간표");
        m.updateAppWidget(ids, v);
        return true;
    }

    /** "12분 후"에서 숫자만 크게: 숫자 아닌 글자는 55% 크기. "곧 출발"·"첫차"처럼 숫자 없으면 그대로 크게 */
    private static CharSequence smallUnits(String s) {
        SpannableString out = new SpannableString(s);
        if (!s.matches(".*\\d.*")) return out;
        for (int i = 0; i < s.length(); i++)
            if (!Character.isDigit(s.charAt(i)) && s.charAt(i) != '–')
                out.setSpan(new RelativeSizeSpan(0.55f), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return out;
    }

    /** 매분 0초 직후 다시 그림. RTC(깨우지 않음)라 화면 꺼져 있으면 안 돌고, 켤 때 한 번 갱신 → 배터리 거의 안 씀 */
    private static void scheduleNextMinute(Context c) {
        long at = (System.currentTimeMillis() / 60_000L + 1) * 60_000L + 1000;
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, new Intent(c, Small.class).setAction(REFRESH),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExact(AlarmManager.RTC, at, pi);
        else am.setWindow(AlarmManager.RTC, at, 60_000L, pi);   // 정확 알람 권한이 없으면 몇 분 늦을 수 있음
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
