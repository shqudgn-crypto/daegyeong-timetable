package kr.daegyeong.timetable;

import java.util.Calendar;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.Set;

/** build.ps1이 빌드 전에 돌리는 자체 점검. 하나라도 틀리면 빌드 중단. */
public class ScheduleCheck {
    static int[][] WEEK = {{330, 360}, {490, 520}, {510, 540}, {1500, 1530}};   // 05:30, 08:10, 08:30, 다음날 01:00
    static int[][] HOLI = {{400, 430}};                                        // 06:40
    static Schedule.Source SRC = h -> h ? HOLI : WEEK;

    static void eq(String want, String got) { if (!want.equals(got)) throw new AssertionError("want [" + want + "] got [" + got + "]"); }
    static Calendar t(int y, int mo, int d, int h, int mi) { return new GregorianCalendar(y, mo - 1, d, h, mi, 0); }

    public static void main(String[] a) {
        Set<String> none = Collections.emptySet();
        // 2026-12-02 수요일 08:00 → 08:10 열차, 다음 08:30
        Schedule.Result r = Schedule.next(SRC, none, t(2026, 12, 2, 8, 0));
        eq("08:10 → 08:40", r.time); eq("다음 08:30", r.more);
        eq(String.valueOf(t(2026, 12, 2, 8, 10).getTimeInMillis() + 1000), String.valueOf(r.refreshAt));
        // 출발 시각 정각엔 아직 보임
        eq("08:10 → 08:40", Schedule.next(SRC, none, t(2026, 12, 2, 8, 10)).time);
        // 목요일 새벽 00:30 = 수요일 운행 → 01:00 막차
        r = Schedule.next(SRC, none, t(2026, 12, 3, 0, 30));
        eq("01:00 → 01:30", r.time); eq("막차", r.more);
        // 금요일 밤 막차 뒤(새벽 02:00, 토요일) → 토요일은 휴일 시간표 첫차
        r = Schedule.next(SRC, none, t(2026, 12, 5, 2, 0));
        eq("첫차 06:40", r.time); eq("오늘 끝", r.more);
        // 평일 공휴일(2026-12-25 금) → 휴일 시간표
        eq("06:40 → 07:10", Schedule.next(SRC, Collections.singleton("2026-12-25"), t(2026, 12, 25, 5, 0)).time);
        System.out.println("ScheduleCheck OK");
    }
}
