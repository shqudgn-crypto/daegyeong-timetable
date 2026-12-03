package kr.daegyeong.timetable;

import java.util.Calendar;
import java.util.Locale;
import java.util.Set;

/** 앱(index.html)의 plan()과 같은 규칙. 안드로이드 의존 없음 → 테스트에서 그대로 돌린다. */
final class Schedule {
    private Schedule() {}

    /** 시각 목록 trains[i] = {출발분, 도착분}(운행일 0시 기준, 새벽 3시 전은 +1440), 출발순 정렬. */
    interface Source { int[][] trains(boolean holiday); }

    static final class Result {
        final String time, more;   // 위젯에 보일 두 칸
        final long refreshAt;      // 이 시각이 지나면 다시 그려야 함(epoch ms)
        Result(String time, String more, long refreshAt) { this.time = time; this.more = more; this.refreshAt = refreshAt; }
    }

    static Result next(Source src, Set<String> holidays, Calendar now) {
        Calendar sd = (Calendar) now.clone();
        int h = now.get(Calendar.HOUR_OF_DAY);
        if (h < 3) sd.add(Calendar.DATE, -1);   // 새벽 3시 전은 전날 운행
        midnight(sd);
        double nowMin = h * 60 + now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60.0 + (h < 3 ? 1440 : 0);

        int[][] list = src.trains(isHoliday(sd, holidays));
        for (int i = 0; i < list.length; i++) {
            if (list[i][0] < nowMin) continue;
            String more = i + 1 < list.length ? "다음 " + fmt(list[i + 1][0]) : "막차";
            // 출발 1초 뒤 다음 열차로 넘김
            return new Result(fmt(list[i][0]) + " → " + fmt(list[i][1]), more, at(sd, list[i][0]) + 1000);
        }
        Calendar nd = (Calendar) sd.clone();
        nd.add(Calendar.DATE, 1);
        int[][] nl = src.trains(isHoliday(nd, holidays));
        if (nl.length == 0) return new Result("열차 없음", "", at(nd, 24 * 60 + 3 * 60));
        return new Result("첫차 " + fmt(nl[0][0]), "오늘 끝", at(nd, nl[0][0]) + 1000);
    }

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
