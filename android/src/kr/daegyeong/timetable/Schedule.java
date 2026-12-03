package kr.daegyeong.timetable;

import java.util.Calendar;
import java.util.Locale;
import java.util.Set;

/** 앱(index.html)의 plan()·until()과 같은 규칙. 안드로이드 의존 없음 → 테스트에서 그대로 돌린다. */
final class Schedule {
    private Schedule() {}

    /** 시각 목록 trains[i] = {출발분, 도착분}(운행일 0시 기준, 새벽 3시 전은 +1440), 출발순 정렬. */
    interface Source { int[][] trains(boolean holiday); }

    static final class Result {
        final long depAt;        // 다음 열차(오늘 끝났으면 다음 운행일 첫차) 출발 시각 epoch ms. 열차 없으면 0
        final int dep, arr;      // 같은 열차의 출발·도착(분)
        final int[] after;       // 그다음 열차들 출발(분), 최대 2개
        final boolean tomorrow;  // 오늘 끝, 다음 운행일 첫차
        final boolean holiday;   // 위 열차가 주말·휴일 시간표인지
        Result(long depAt, int dep, int arr, int[] after, boolean tomorrow, boolean holiday) {
            this.depAt = depAt; this.dep = dep; this.arr = arr; this.after = after; this.tomorrow = tomorrow; this.holiday = holiday;
        }
    }

    static Result next(Source src, Set<String> holidays, Calendar now) {
        Calendar sd = (Calendar) now.clone();
        int h = now.get(Calendar.HOUR_OF_DAY);
        if (h < 3) sd.add(Calendar.DATE, -1);   // 새벽 3시 전은 전날 운행
        midnight(sd);
        double nowMin = h * 60 + now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60.0 + (h < 3 ? 1440 : 0);

        boolean hol = isHoliday(sd, holidays);
        int[][] list = src.trains(hol);
        for (int i = 0; i < list.length; i++) {
            if (list[i][0] < nowMin) continue;
            return new Result(at(sd, list[i][0]), list[i][0], list[i][1], following(list, i), false, hol);
        }
        Calendar nd = (Calendar) sd.clone();
        nd.add(Calendar.DATE, 1);
        boolean nhol = isHoliday(nd, holidays);
        int[][] nl = src.trains(nhol);
        if (nl.length == 0) return new Result(0, 0, 0, new int[0], true, nhol);
        return new Result(at(nd, nl[0][0]), nl[0][0], nl[0][1], following(nl, 0), true, nhol);
    }

    private static int[] following(int[][] list, int i) {
        int n = Math.min(2, list.length - i - 1);
        int[] out = new int[n];
        for (int k = 0; k < n; k++) out[k] = list[i + 1 + k][0];
        return out;
    }

    /** 남은 시간 문구. 앱과 같음: 1분 미만 "곧 출발", 1시간 미만 "N분 후", 그 이상 "H시간 M분 후" */
    static String until(long depAt, long nowMs) {
        long s = Math.max(0, (depAt - nowMs) / 1000);
        if (s < 60) return "곧 출발";
        long m = s / 60;
        return m < 60 ? m + "분 후" : (m / 60) + "시간 " + (m % 60) + "분 후";
    }

    static boolean soon(long depAt, long nowMs) { return depAt - nowMs < 4 * 60_000L; }   // 3분 이하 강조

    static boolean isHoliday(Calendar d, Set<String> holidays) {
        int w = d.get(Calendar.DAY_OF_WEEK);
        return w == Calendar.SATURDAY || w == Calendar.SUNDAY || holidays.contains(String.format(Locale.ROOT, "%04d-%02d-%02d",
                d.get(Calendar.YEAR), d.get(Calendar.MONTH) + 1, d.get(Calendar.DATE)));
    }

    static String fmt(int m) { return String.format(Locale.ROOT, "%02d:%02d", (m / 60) % 24, m % 60); }

    private static void midnight(Calendar c) {
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
    }

    private static long at(Calendar serviceDay, int minutes) {
        Calendar c = (Calendar) serviceDay.clone();
        c.add(Calendar.MINUTE, minutes);   // 1440 넘는 값(자정 넘는 열차)도 다음 날로 넘어간다
        return c.getTimeInMillis();
    }
}
