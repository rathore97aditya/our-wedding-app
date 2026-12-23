package app.ourwedding.core;

import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Sync through one shared file. Each device keeps its own full copy and the file is only a
 * meeting point: read it, merge it in, and write back if this device knows something it lacks.
 * Should two devices overwrite each other, the loser still holds its records and puts them back
 * on its next sync. Think of it as an at-least-once queue with an idempotent consumer: applying
 * the same records again changes nothing.
 */
public final class SyncFile {
    private static final String APP = "ourwedding";

    private SyncFile() { }

    public static final class Result {
        /** Records that changed on this device. */
        public int changed;
        /** What the file should now hold, or null if it is already up to date. */
        public String write;
    }

    /** Thrown for a file that is not ours, which must never be written over. */
    public static final class NotOurs extends Exception {
        NotOurs() {
            super("That is not the wedding sync file, so nothing was written to it");
        }
    }

    public static Result merge(Store store, String text) throws NotOurs, JSONException {
        JSONArray theirs = new JSONArray();
        String t = text.replace("\uFEFF", "").trim();
        if (!t.isEmpty()) {
            JSONObject o;
            try {
                o = new JSONObject(t);
            } catch (JSONException e) {
                throw new NotOurs();
            }
            if (!APP.equals(o.optString("app")) || o.optJSONArray("records") == null) throw new NotOurs();
            theirs = o.getJSONArray("records");
        }
        Result result = new Result();
        result.changed = store.merge(theirs);
        if (!covers(theirs, store.toArray())) result.write = text(store);
        return result;
    }

    public static String text(Store store) throws JSONException {
        return new JSONObject().put("app", APP).put("v", 1).put("records", store.toArray()).toString();
    }

    /** Whether the file already holds every record here, at the same version and content. */
    private static boolean covers(JSONArray file, JSONArray mine) throws JSONException {
        Map<String, JSONObject> held = new HashMap<String, JSONObject>();
        for (int i = 0; i < file.length(); i++) held.put(file.getJSONObject(i).getString("id"), file.getJSONObject(i));
        for (int i = 0; i < mine.length(); i++) {
            JSONObject m = mine.getJSONObject(i), f = held.get(m.getString("id"));
            if (f == null || f.getLong("updatedAt") != m.getLong("updatedAt")
                    || f.optBoolean("deleted") != m.optBoolean("deleted")
                    || !Store.same(f.optJSONObject("data") == null ? new JSONObject() : f.getJSONObject("data"),
                            m.getJSONObject("data"))) {
                return false;
            }
        }
        return true;
    }
}
