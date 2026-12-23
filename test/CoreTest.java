import app.ourwedding.core.*;
import org.json.*;

/** Plain-JVM checks of the logic, then a two-phone round trip through the real sheet script. */
public class CoreTest {
    static int checks;

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError(what);
    }

    static JSONObject o(Object... kv) throws JSONException {
        JSONObject j = new JSONObject();
        for (int i = 0; i < kv.length; i += 2) j.put((String) kv[i], kv[i + 1]);
        return j;
    }

    public static void main(String[] args) throws Exception {
        check(Money.format(1234567).equals("₹12,34,567"), "indian grouping " + Money.format(1234567));
        check(Money.format(100000).equals("₹1,00,000"), "lakh");
        check(Money.format(999).equals("₹999") && Money.format(-1500).equals("-₹1,500"), "small and negative");
        check(Money.parse("1.5 lakh") == 150000 && Money.parse("20k") == 20000 && Money.parse("₹2,500") == 2500, "parse");
        check(Money.parse("soon") == 0 && Money.parse("") == 0, "bad money");
        check(Dates.between("2027-04-20", "2027-04-24") == 4, "days");
        check(Dates.between("", "2027-04-24") == null, "no date");
        check(Dates.nice("2027-04-24").equals("Sat, 24 Apr"), Dates.nice("2027-04-24"));
        check(Dates.time("00:05").equals("12:05 am") && Dates.time("20:00").equals("8:00 pm"), "time");

        Store a = new Store();
        Book book = new Book(a);
        JSONArray seed = new JSONArray().put(o("id", "event:x", "type", "event", "updatedAt", 1, "data", o("name", "Mandap", "date", "2027-04-24")));
        check(a.seed(seed) == 1 && a.seed(seed) == 0, "seed once");
        a.delete("event:x");
        check(a.seed(seed) == 0 && a.get("event:x") == null, "a deleted starter stays deleted");

        String venue = a.put(null, "budget", o("name", "Venue", "planned", 500000));
        a.put(null, "payment", o("name", "Advance", "amount", 100000, "status", "Paid", "budget", venue));
        a.put(null, "payment", o("name", "Balance", "amount", 150000, "status", "Due", "budget", venue));
        a.put(null, "payment", o("name", "Loose", "amount", 1000));
        Book.Totals t = book.totals(null);
        check(t.planned == 500000 && t.paid == 100000 && t.due == 151000 && t.left() == 249000, "totals");
        check(book.totals(venue).due == 150000, "per head");

        a.put("g1", "guest", o("name", "Sharma family", "side", "Groom", "count", 4, "stay", true, "rsvp", "Coming"));
        a.put("g2", "guest", o("name", "Riya", "side", "Bride", "events", new JSONArray().put("event:y")));
        a.put("g3", "guest", o("name", "Away", "side", "Bride", "count", 3, "rsvp", "Not coming"));
        Book.Heads h = book.heads(null);
        check(h.people == 5 && h.groom == 4 && h.bride == 1 && h.coming == 4 && h.waiting == 1 && h.rooms == 4, "heads");
        check(h.entries == 3 && h.invitesToSend == 3, "invites");
        check(book.heads("event:z").people == 4, "only those invited");

        check(book.role("groom").equals("Groom") && book.role("").equals(""), "default names");
        book.saveSettings(o("groom", "A", "bride", "S"));
        check(book.role("brideFamily").equals("S's family"), "names");

        java.util.List<Book.Guest> g = Book.parseGuests("Sharma family, 4\n\n Riya \nRao, Meera\n");
        check(g.size() == 3 && g.get(0).count == 4 && g.get(0).name.equals("Sharma family") && g.get(1).count == 1
                && g.get(2).name.equals("Rao, Meera"), "guest lines");

        Book plan = new Book(new Store());
        plan.store.put("b", "event", o("name", "Haldi", "date", "2027-04-24", "sort", "15:00"));
        plan.store.put("a", "event", o("name", "Mandap", "date", "2027-04-24", "sort", "09:00"));
        plan.store.put("c", "event", o("name", "Added later", "date", "2027-04-24"));
        plan.store.put("d", "event", o("name", "Reception", "date", "2027-04-24", "sort", "20:00", "time", "07:00"));
        String order = "";
        for (Rec r : plan.events()) order += r.id;
        check(order.equals("dabc"), "function order " + order);

        Store copy = new Store();
        copy.load(a.save());
        check(copy.save().equals(a.save()), "round trip");
        try {
            copy.load("{\"records\":[{\"id\":\"q\"}]}");
            check(false, "bad file accepted");
        } catch (JSONException e) {
            check(copy.get("g1") != null, "bad file changes nothing");
        }

        sync();
        updates();
        System.out.println("ok: " + checks + " checks");
    }

    static void updates() throws Exception {
        String repo = "owner/app", at = "https://raw.githubusercontent.com/owner/app/main/release/";
        Update u = Update.parse(repo, o("versionCode", 7, "versionName", "1.0.7", "apkUrl", at + "a-7.apk",
                "sha256", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad").toString());
        check(u.newerThan(6) && !u.newerThan(7), "newer only");
        u.verify("abc".getBytes("UTF-8"));
        try {
            u.verify("abd".getBytes("UTF-8"));
            check(false, "tampered download accepted");
        } catch (java.io.IOException e) {
            check(true, "hash");
        }
        for (String bad : new String[] {"https://example.com/a.apk", at + "../../x.apk",
                "https://raw.githubusercontent.com/other/app/main/release/a.apk"}) {
            try {
                Update.parse(repo, o("versionCode", 9, "versionName", "x", "apkUrl", bad, "sha256", "00").toString());
                check(false, "stranger's address accepted");
            } catch (java.io.IOException e) {
                check(true, "address");
            }
        }
    }

    /** A shared file as a string; a device reads it, merges, and writes back if it must. */
    static String file = "";

    static SyncFile.Result round(Store s) throws Exception {
        SyncFile.Result r = SyncFile.merge(s, file);
        if (r.write != null) file = r.write;
        return r;
    }

    static void sync() throws Exception {
        Store one = new Store(), two = new Store();
        String task = one.put(null, "task", o("name", "Book pandit", "owner", "groom"));
        check(round(one).write != null, "first write fills an empty file");
        check(round(two).changed == 1 && two.get(task) != null, "second phone gets it");
        SyncFile.Result quiet = round(one);
        check(quiet.changed == 0 && quiet.write == null, "nothing new, nothing written");

        two.put(task, "task", o("name", "Book pandit", "done", true));
        String mine = one.put(null, "vendor", o("name", "Caterer"));
        round(two);
        round(one);
        round(two);
        check(one.get(task).data.optBoolean("done") && two.get(mine) != null, "both ways");
        two.delete(mine);
        round(two);
        round(one);
        check(one.get(mine) == null, "delete travels");

        // Both read the same old file, then write: the second overwrites the first.
        String a = one.put(null, "guest", o("name", "A")), b = two.put(null, "guest", o("name", "B"));
        SyncFile.Result x = SyncFile.merge(one, file), y = SyncFile.merge(two, file);
        file = x.write;
        file = y.write;
        check(!file.contains(a), "first write was lost from the file");
        round(one);
        round(two);
        check(two.get(a) != null && one.get(b) != null, "and comes back");

        // A stale copy of the file, as a cache might serve, must not undo anything.
        String old = file;
        two.put(task, "task", o("name", "Renamed"));
        round(two);
        round(one);
        SyncFile.merge(one, old);
        check(one.get(task).data.optString("name").equals("Renamed"), "stale read undoes nothing");

        for (String junk : new String[] {"not json", "{\"records\":[]}", "{\"app\":\"other\",\"records\":[]}", "\u0089PNG"}) {
            try {
                SyncFile.merge(one, junk);
                check(false, "wrote over a stranger's file");
            } catch (SyncFile.NotOurs e) {
                check(one.get(task) != null, "refused");
            }
        }
        Store fresh = new Store();
        fresh.seed(new JSONArray().put(o("id", task, "type", "task", "updatedAt", 1, "data", o("name", "Starter"))));
        round(fresh);
        check(fresh.get(task).data.optString("name").equals("Renamed"), "starter never beats a real edit");
    }
}
