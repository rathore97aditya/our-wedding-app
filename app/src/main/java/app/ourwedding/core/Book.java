package app.ourwedding.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The service layer: names, sorting and totals over the store. No Android code. */
public final class Book {
    public static final String SETTINGS = "settings:main";
    public static final String[] ROLES = {"both", "groom", "bride", "groomFamily", "brideFamily"};

    public final Store store;

    public Book(Store store) {
        this.store = store;
    }

    public JSONObject settings() {
        Rec r = store.get(SETTINGS);
        return r == null ? new JSONObject() : r.data;
    }

    public String setting(String key, String fallback) {
        String v = settings().optString(key, "");
        return v.isEmpty() ? fallback : v;
    }

    public void saveSettings(JSONObject data) {
        store.put(SETTINGS, "settings", data);
    }

    public String role(String role) {
        String groom = setting("groom", "Groom"), bride = setting("bride", "Bride");
        if ("both".equals(role)) return "Both of you";
        if ("groom".equals(role)) return groom;
        if ("bride".equals(role)) return bride;
        if ("groomFamily".equals(role)) return groom + "'s family";
        if ("brideFamily".equals(role)) return bride + "'s family";
        return "";
    }

    /** The name a record shows, or "" if it is gone. */
    public String name(String id) {
        Rec r = id == null || id.isEmpty() ? null : store.get(id);
        return r == null ? "" : r.data.optString("name");
    }

    private static String key(Rec r, String field) {
        String v = r.data.optString(field);
        return v.isEmpty() ? "~" : v;
    }

    /** Records of a type ordered by the given fields; blank values go last. */
    public List<Rec> sorted(String type, final String... fields) {
        List<Rec> out = store.live(type);
        Collections.sort(out, new Comparator<Rec>() {
            public int compare(Rec a, Rec b) {
                for (String f : fields) {
                    int c = key(a, f).compareToIgnoreCase(key(b, f));
                    if (c != 0) return c;
                }
                return a.id.compareTo(b.id);
            }
        });
        return out;
    }

    /**
     * Functions in the order they happen. A starter function with no set time has a hidden
     * "sort" time that keeps the family's order; a real time, once entered, takes its place.
     */
    public List<Rec> events() {
        List<Rec> out = store.live("event");
        Collections.sort(out, new Comparator<Rec>() {
            public int compare(Rec a, Rec b) {
                int c = key(a, "date").compareTo(key(b, "date"));
                if (c != 0) return c;
                c = when(a).compareTo(when(b));
                if (c != 0) return c;
                c = a.data.optString("name").compareToIgnoreCase(b.data.optString("name"));
                return c != 0 ? c : a.id.compareTo(b.id);
            }
        });
        return out;
    }

    private static String when(Rec e) {
        String t = e.data.optString("time");
        if (t.isEmpty()) t = e.data.optString("sort");
        return t.isEmpty() ? "~" : t;
    }

    public static boolean overdue(Rec task, String today) {
        String due = task.data.optString("due");
        return !task.data.optBoolean("done") && !due.isEmpty() && due.compareTo(today) < 0;
    }

    public static final class Totals {
        public long planned, paid, due;

        /** What is still free in the plan after everything paid and owed. */
        public long left() {
            return planned - paid - due;
        }
    }

    /** Totals for one budget head, or for everything when the id is null. */
    public Totals totals(String budgetId) {
        Totals t = new Totals();
        for (Rec b : store.live("budget")) {
            if (budgetId == null || budgetId.equals(b.id)) t.planned += b.data.optLong("planned");
        }
        for (Rec p : store.live("payment")) {
            if (budgetId != null && !budgetId.equals(p.data.optString("budget"))) continue;
            if ("Paid".equals(p.data.optString("status"))) t.paid += p.data.optLong("amount");
            else t.due += p.data.optLong("amount");
        }
        return t;
    }

    public static final class Heads {
        public int entries, people, groom, bride, coming, waiting, rooms, invitesToSend;
    }

    /** People count; an entry with no number is one person, and "Not coming" drops out. */
    public Heads heads(String eventId) {
        Heads h = new Heads();
        for (Rec g : store.live("guest")) {
            if (eventId != null && !invited(g, eventId)) continue;
            int n = Math.max(1, g.data.optInt("count", 1));
            h.entries++;
            if (!"Sent".equals(g.data.optString("invite"))) h.invitesToSend++;
            String rsvp = g.data.optString("rsvp");
            if ("Not coming".equals(rsvp)) continue;
            h.people += n;
            if ("Bride".equals(g.data.optString("side"))) h.bride += n;
            else if ("Groom".equals(g.data.optString("side"))) h.groom += n;
            if ("Coming".equals(rsvp)) h.coming += n;
            else h.waiting += n;
            if (g.data.optBoolean("stay")) h.rooms += n;
        }
        return h;
    }

    public static final class Guest {
        public final String name;
        public final int count;

        Guest(String name, int count) {
            this.name = name;
            this.count = count;
        }
    }

    /** "Sharma family, 4" per line; a line without a number is one person. */
    public static List<Guest> parseGuests(String text) {
        List<Guest> out = new ArrayList<Guest>();
        for (String line : text.split("\n")) {
            String name = line.trim();
            int count = 1;
            int comma = name.lastIndexOf(',');
            if (comma >= 0) {
                String tail = name.substring(comma + 1).trim();
                if (tail.matches("\\d{1,3}")) {
                    count = Math.max(1, Integer.parseInt(tail));
                    name = name.substring(0, comma).trim();
                }
            }
            if (!name.isEmpty()) out.add(new Guest(name, count));
        }
        return out;
    }

    public static boolean invited(Rec guest, String eventId) {
        JSONArray a = guest.data.optJSONArray("events");
        if (a == null || a.length() == 0) return true;
        for (int i = 0; i < a.length(); i++) if (eventId.equals(a.optString(i))) return true;
        return false;
    }

    /** One field as a person would read it. */
    public String show(Rec r, Schema.Field f) {
        JSONObject d = r.data;
        switch (f.kind) {
            case DATE: return d.optString(f.key).isEmpty() ? "" : Dates.nice(d.optString(f.key));
            case TIME: return Dates.time(d.optString(f.key));
            case MONEY: return d.optLong(f.key) == 0 ? "" : Money.format(d.optLong(f.key));
            case NUMBER: return d.optInt(f.key) == 0 ? "" : String.valueOf(d.optInt(f.key));
            case ROLE: return role(d.optString(f.key));
            case REF: return name(d.optString(f.key));
            case REFS: {
                StringBuilder b = new StringBuilder();
                JSONArray a = d.optJSONArray(f.key);
                for (int i = 0; a != null && i < a.length(); i++) {
                    String n = name(a.optString(i));
                    if (!n.isEmpty()) b.append(b.length() > 0 ? ", " : "").append(n);
                }
                return b.toString();
            }
            case FLAG: return d.optBoolean(f.key) ? "Yes" : "";
            default: return d.optString(f.key);
        }
    }

    /** Every list as a readable table, for a copy a person can open as a sheet. */
    public JSONArray tables() throws JSONException {
        JSONArray out = new JSONArray();
        for (Schema.Type type : Schema.ALL) {
            JSONArray header = new JSONArray();
            for (Schema.Field f : type.fields) header.put(f.label);
            JSONArray rows = new JSONArray();
            for (Rec r : sorted(type.id, "date", "due", "name")) {
                JSONArray row = new JSONArray();
                for (Schema.Field f : type.fields) {
                    // Plain yyyy-MM-dd and plain numbers, so the sheet can be sorted and summed.
                    if (f.kind == Schema.Kind.DATE || f.kind == Schema.Kind.MONEY) row.put(r.data.optString(f.key));
                    else row.put(show(r, f));
                }
                rows.put(row);
            }
            out.put(new JSONObject().put("name", type.many).put("header", header).put("rows", rows));
        }
        return out;
    }
}
