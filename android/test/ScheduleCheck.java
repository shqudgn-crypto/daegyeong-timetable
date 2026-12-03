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

    static void eq(Object want, Object got) { if (!want.equals(got)) throw new AssertionError("want [" + want + "] got [" + got + "]"); }
    static Calendar t(int y, int mo, int d, int h, int mi, int s) { return new GregorianCalendar(y, mo - 1, d, h, mi, s); }
    static long ms(Calendar c) { return c.getTimeInMillis(); }

    public static void main(String[] a) {
        Set<String> none = Collections.emptySet();
        // 2026-12-02 수요일 08:00 → 08:10 열차, 다음 08:30, 10분 후
        Calendar now = t(2026, 12, 2, 8, 0, 0);
        Schedule.Result r = Schedule.next(SRC, none, now);
        eq(490, r.dep); eq(520, r.arr); eq("[510, 1500]", java.util.Arrays.toString(r.after)); eq(false, r.tomorrow); eq(false, r.holiday);
        eq(ms(t(2026, 12, 2, 8, 10, 0)), r.depAt);
        eq("10분 후", Schedule.until(r.depAt, ms(now)));
        eq("9분 후", Schedule.until(r.depAt, ms(t(2026, 12, 2, 8, 0, 1))));
        eq("곧 출발", Schedule.until(r.depAt, ms(t(2026, 12, 2, 8, 9, 30))));
        eq("1시간 5분 후", Schedule.until(r.depAt, ms(t(2026, 12, 2, 7, 5, 0))));
        eq(true, Schedule.soon(r.depAt, ms(t(2026, 12, 2, 8, 6, 30))));
        eq(false, Schedule.soon(r.depAt, ms(t(2026, 12, 2, 8, 6, 0))));
        // 출발 시각 정각엔 아직 그 열차, 1초 뒤엔 다음 열차
        eq(490, Schedule.next(SRC, none, t(2026, 12, 2, 8, 10, 0)).dep);
        eq(510, Schedule.next(SRC, none, t(2026, 12, 2, 8, 10, 1)).dep);
        // 목요일 새벽 00:30 = 수요일 운행 → 01:00 막차(다음 없음)
        r = Schedule.next(SRC, none, t(2026, 12, 3, 0, 30, 0));
        eq(1500, r.dep); eq(0, r.after.length); eq(ms(t(2026, 12, 3, 1, 0, 0)), r.depAt);
        // 토요일 새벽 02:00(금요일 운행 끝) → 토요일은 휴일 시간표 첫차 06:40
        r = Schedule.next(SRC, none, t(2026, 12, 5, 2, 0, 0));
        eq(true, r.tomorrow); eq(true, r.holiday); eq(400, r.dep); eq(ms(t(2026, 12, 5, 6, 40, 0)), r.depAt);
        // 평일 공휴일(2026-12-25 금) → 휴일 시간표
        eq(400, Schedule.next(SRC, Collections.singleton("2026-12-25"), t(2026, 12, 25, 5, 0, 0)).dep);
        System.out.println("ScheduleCheck OK");
    }
}
