package app.ourwedding.core;

/** Whole rupees, grouped the Indian way: 12,34,567. */
public final class Money {
    private Money() { }

    public static String format(long rupees) {
        String s = Long.toString(Math.abs(rupees));
        if (s.length() > 3) {
            String head = s.substring(0, s.length() - 3);
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < head.length(); i++) {
                if (i > 0 && (head.length() - i) % 2 == 0) b.append(',');
                b.append(head.charAt(i));
            }
            s = b.append(',').append(s.substring(s.length() - 3)).toString();
        }
        return (rupees < 0 ? "-₹" : "₹") + s;
    }

    /** Reads "1,50,000", "₹2500", "1.5 lakh", "20k". Returns 0 for anything else. */
    public static long parse(String text) {
        String t = text.toLowerCase(java.util.Locale.US).replace(",", "").replace("₹", "").trim();
        long times = 1;
        if (t.endsWith("lakhs")) { times = 100000; t = t.substring(0, t.length() - 5); }
        else if (t.endsWith("lakh")) { times = 100000; t = t.substring(0, t.length() - 4); }
        else if (t.endsWith("l")) { times = 100000; t = t.substring(0, t.length() - 1); }
        else if (t.endsWith("k")) { times = 1000; t = t.substring(0, t.length() - 1); }
        try {
            double v = Double.parseDouble(t.trim()) * times;
            return v > 0 && v < 1e12 ? Math.round(v) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
