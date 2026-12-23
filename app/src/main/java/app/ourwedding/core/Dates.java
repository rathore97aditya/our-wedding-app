package app.ourwedding.core;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

/** Dates are stored as yyyy-MM-dd and times as HH:mm, so they sort as text. */
public final class Dates {
    private Dates() { }

    private static Calendar parse(String date) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            f.setLenient(false);
            Calendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US);
            c.setTime(f.parse(date));
            return c;
        } catch (ParseException e) {
            return null;
        }
    }

    public static String of(int year, int month0, int day) {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month0 + 1, day);
    }

    public static String today() {
        Calendar c = Calendar.getInstance();
        return of(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
    }

    /** Whole days from one date to another, or null if either is not a date. */
    public static Integer between(String from, String to) {
        Calendar a = parse(from), b = parse(to);
        if (a == null || b == null) return null;
        return (int) ((b.getTimeInMillis() - a.getTimeInMillis()) / 86400000L);
    }

    /** "Sat, 24 Apr"; the input back if it is not a date. */
    public static String nice(String date) {
        Calendar c = parse(date);
        if (c == null) return date;
        SimpleDateFormat f = new SimpleDateFormat("EEE, d MMM", Locale.ENGLISH);
        f.setTimeZone(c.getTimeZone());
        return f.format(c.getTime());
    }

    /** "19:30" to "7:30 pm"; the input back if it is not a time. */
    public static String time(String hhmm) {
        if (!hhmm.matches("\\d{1,2}:\\d{2}")) return hhmm;
        String[] p = hhmm.split(":");
        int h = Integer.parseInt(p[0]);
        if (h > 23) return hhmm;
        return (h % 12 == 0 ? 12 : h % 12) + ":" + p[1] + (h < 12 ? " am" : " pm");
    }
}
