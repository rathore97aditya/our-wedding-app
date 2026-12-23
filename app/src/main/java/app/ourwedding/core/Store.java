package app.ourwedding.core;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The whole app database: a map of records saved as one JSON document, a repository layer
 * with last-write-wins versioning. Only touched from the UI thread.
 */
public final class Store {
    private final Map<String, Rec> records = new LinkedHashMap<String, Rec>();

    /** Overridable so tests can control time. */
    long now() {
        return System.currentTimeMillis();
    }

    /** Parses everything before touching what is held, so a bad file changes nothing. */
    public void load(String json) throws JSONException {
        List<Rec> parsed = parse(new JSONObject(json).getJSONArray("records"));
        records.clear();
        for (Rec r : parsed) records.put(r.id, r);
    }

    public String save() throws JSONException {
        return new JSONObject().put("records", toArray()).toString();
    }

    public JSONArray toArray() throws JSONException {
        JSONArray a = new JSONArray();
        for (Rec r : records.values()) a.put(r.toJson());
        return a;
    }

    private static List<Rec> parse(JSONArray a) throws JSONException {
        List<Rec> out = new ArrayList<Rec>();
        for (int i = 0; i < a.length(); i++) out.add(Rec.fromJson(a.getJSONObject(i)));
        return out;
    }

    /**
     * Newer version wins, per record. On a tie a delete beats an edit, then the incoming copy
     * (the sheet is the referee). Returns how many records changed here.
     */
    public int merge(JSONArray incoming) throws JSONException {
        int changed = 0;
        for (Rec r : parse(incoming)) {
            Rec mine = records.get(r.id);
            boolean take = mine == null || r.updatedAt > mine.updatedAt
                    || (r.updatedAt == mine.updatedAt && (r.deleted && !mine.deleted
                    || r.deleted == mine.deleted && !same(mine.data, r.data)));
            if (take) {
                records.put(r.id, r);
                changed++;
            }
        }
        return changed;
    }

    static boolean same(Object a, Object b) throws JSONException {
        if (a instanceof JSONObject && b instanceof JSONObject) {
            JSONObject x = (JSONObject) a, y = (JSONObject) b;
            if (x.length() != y.length()) return false;
            Iterator<?> keys = x.keys();
            while (keys.hasNext()) {
                String k = (String) keys.next();
                if (!y.has(k) || !same(x.get(k), y.get(k))) return false;
            }
            return true;
        }
        if (a instanceof JSONArray && b instanceof JSONArray) {
            JSONArray x = (JSONArray) a, y = (JSONArray) b;
            if (x.length() != y.length()) return false;
            for (int i = 0; i < x.length(); i++) if (!same(x.get(i), y.get(i))) return false;
            return true;
        }
        if (a instanceof Number && b instanceof Number) {
            return ((Number) a).doubleValue() == ((Number) b).doubleValue();
        }
        return a.equals(b);
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    /** Creates (id null) or replaces a record. Returns its id. */
    public String put(String id, String type, JSONObject data) {
        if (id == null) id = newId();
        Rec old = records.get(id);
        // Always move forward, even if the other phone's clock is ahead of ours.
        long at = old == null ? now() : Math.max(now(), old.updatedAt + 1);
        records.put(id, new Rec(id, type, at, false, data));
        return id;
    }

    /** Starter content: a fixed id and the oldest version, so phones never duplicate it. */
    public int seed(JSONArray starter) throws JSONException {
        int added = 0;
        for (Rec r : parse(starter)) {
            if (records.containsKey(r.id)) continue;
            records.put(r.id, new Rec(r.id, r.type, 1, false, r.data));
            added++;
        }
        return added;
    }

    public void delete(String id) {
        Rec r = records.get(id);
        if (r == null || r.deleted) return;
        // The content goes too; only the mark travels to the other phone.
        records.put(id, new Rec(id, r.type, Math.max(now(), r.updatedAt + 1), true, new JSONObject()));
    }

    /** A record that exists and is not deleted, else null. */
    public Rec get(String id) {
        Rec r = records.get(id);
        return r == null || r.deleted ? null : r;
    }

    public List<Rec> live(String type) {
        List<Rec> out = new ArrayList<Rec>();
        for (Rec r : records.values()) if (!r.deleted && r.type.equals(type)) out.add(r);
        return out;
    }
}
