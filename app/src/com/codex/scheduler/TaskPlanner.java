package com.codex.localscheduler;

import java.util.Calendar;

public final class TaskPlanner {
    private TaskPlanner() {
    }

    public static long nextTrigger(Task task, long now) {
        Calendar candidate = Calendar.getInstance();
        candidate.setTimeInMillis(now);
        candidate.set(Calendar.SECOND, 0);
        candidate.set(Calendar.MILLISECOND, 0);
        candidate.set(Calendar.HOUR_OF_DAY, task.timeMinutes / 60);
        candidate.set(Calendar.MINUTE, task.timeMinutes % 60);

        if (candidate.getTimeInMillis() <= now + 1000L) {
            candidate.add(Calendar.DAY_OF_YEAR, 1);
        }

        if (task.dayMask == 0) {
            return candidate.getTimeInMillis();
        }

        for (int offset = 0; offset < 8; offset++) {
            if ((task.dayMask & dayBit(candidate.get(Calendar.DAY_OF_WEEK))) != 0) {
                return candidate.getTimeInMillis();
            }
            candidate.add(Calendar.DAY_OF_YEAR, 1);
        }
        return now + 24L * 60L * 60L * 1000L;
    }

    public static int dayBit(int calendarDay) {
        switch (calendarDay) {
            case Calendar.MONDAY:
                return 1;
            case Calendar.TUESDAY:
                return 1 << 1;
            case Calendar.WEDNESDAY:
                return 1 << 2;
            case Calendar.THURSDAY:
                return 1 << 3;
            case Calendar.FRIDAY:
                return 1 << 4;
            case Calendar.SATURDAY:
                return 1 << 5;
            case Calendar.SUNDAY:
            default:
                return 1 << 6;
        }
    }
}
