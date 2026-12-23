package app.ourwedding;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import app.ourwedding.core.Book;
import app.ourwedding.core.Dates;
import app.ourwedding.core.Money;
import app.ourwedding.core.Rec;
import app.ourwedding.core.Schema;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/** What each screen shows. */
final class Screens {
    private static final Schema.Type SETUP = Schema.SETTINGS;
    private static final int MANY = 150;

    private final MainActivity activity;
    private final Ui ui;
    private final Book book;
    private String taskFilter = "Open", guestFilter = "All", shopFilter = "To buy", guestSearch = "";

    Screens(MainActivity activity) {
        this.activity = activity;
        this.ui = activity.ui;
        this.book = activity.book;
    }

    String addLabel(String screen) {
        if (screen.equals(MainActivity.EVENTS)) return "+ Function";
        if (screen.equals(MainActivity.TASKS)) return "+ Task";
        if (screen.equals(MainActivity.MONEY)) return "+ Payment";
        if (screen.equals(MainActivity.VENDORS)) return "+ Vendor";
        if (screen.equals(MainActivity.GUESTS)) return "+ Guest";
        if (screen.equals(MainActivity.SHOPPING)) return "+ Item";
        return null;
    }

    void add(String screen) {
        if (screen.equals(MainActivity.EVENTS)) form(Schema.EVENT, null, null);
        else if (screen.equals(MainActivity.TASKS)) form(Schema.TASK, null, null);
        else if (screen.equals(MainActivity.MONEY)) form(Schema.PAYMENT, null, preset("status", "Due"));
        else if (screen.equals(MainActivity.VENDORS)) form(Schema.VENDOR, null, preset("status", "Looking"));
        else if (screen.equals(MainActivity.GUESTS)) {
            form(Schema.GUEST, null, preset("side", guestFilter.equals("Bride") ? "Bride" : "Groom",
                    "invite", "Not sent", "rsvp", "Waiting"));
        } else if (screen.equals(MainActivity.SHOPPING)) form(Schema.ITEM, null, preset("status", "To buy"));
    }

    private static JSONObject preset(String... pairs) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i < pairs.length; i += 2) o.put(pairs[i], pairs[i + 1]);
        } catch (JSONException e) {
            throw new AssertionError(e);
        }
        return o;
    }

    private void form(Schema.Type type, String id, JSONObject preset) {
        new Form(activity).open(type, id, preset);
    }

    private View.OnClickListener edit(final Schema.Type type, final String id) {
        return new View.OnClickListener() {
            public void onClick(View v) { form(type, id, null); }
        };
    }

    private View.OnClickListener go(final String screen) {
        return new View.OnClickListener() {
            public void onClick(View v) { activity.show(screen); }
        };
    }

    void draw(String screen, LinearLayout body) {
        if (screen.equals(MainActivity.HOME)) home(body);
        else if (screen.equals(MainActivity.EVENTS)) events(body);
        else if (screen.equals(MainActivity.TASKS)) tasks(body);
        else if (screen.equals(MainActivity.MONEY)) money(body);
        else if (screen.equals(MainActivity.MORE)) more(body);
        else if (screen.equals(MainActivity.VENDORS)) vendors(body);
        else if (screen.equals(MainActivity.GUESTS)) guests(body);
        else if (screen.equals(MainActivity.SHOPPING)) shopping(body);
        else settings(body);
    }

    // ---- shared pieces ----

    private void heading(LinearLayout body, String s) {
        TextView t = ui.serif(s, 17, Ui.TEXT);
        t.setPadding(ui.dp(4), 0, 0, 0);
        body.addView(t, ui.spaced(18));
    }

    private void empty(LinearLayout body, String s) {
        TextView t = ui.text(s, 14, Ui.MUTED);
        t.setPadding(ui.dp(4), ui.dp(12), ui.dp(4), ui.dp(4));
        body.addView(t, Ui.match());
    }

    /** Cards one under another, or two across on a wide screen. */
    private void cards(LinearLayout body, List<View> cards) {
        if (!activity.two) {
            for (View c : cards) body.addView(c, ui.spaced(8));
            return;
        }
        for (int i = 0; i < cards.size(); i += 2) {
            LinearLayout row = ui.row();
            row.setGravity(Gravity.TOP);
            row.setBaselineAligned(false);
            row.addView(cards.get(i), Ui.weight());
            LinearLayout.LayoutParams p = Ui.weight();
            p.leftMargin = ui.dp(8);
            row.addView(i + 1 < cards.size() ? cards.get(i + 1) : new View(activity), p);
            body.addView(row, ui.spaced(8));
        }
    }

    private void line(LinearLayout card, String s, int color) {
        if (s.isEmpty()) return;
        card.addView(ui.text(s, 13, color), ui.spaced(3));
    }

    private static String join(String... parts) {
        StringBuilder b = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isEmpty()) continue;
            if (b.length() > 0) b.append("  ·  ");
            b.append(p);
        }
        return b.toString();
    }

    private interface Pick {
        void picked(String value);
    }

    private void chips(LinearLayout body, String[] values, String current, final Pick pick) {
        LinearLayout row = ui.row();
        for (final String v : values) {
            TextView c = ui.chip(v, v.equals(current), new View.OnClickListener() {
                public void onClick(View view) {
                    pick.picked(v);
                    activity.show(activity.screen);
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.rightMargin = ui.dp(8);
            row.addView(c, p);
        }
        HorizontalScrollView h = new HorizontalScrollView(activity);
        h.setHorizontalScrollBarEnabled(false);
        h.addView(row);
        body.addView(h, ui.spaced(4));
    }

    private String daysLeft(String date) {
        Integer n = Dates.between(Dates.today(), date);
        if (n == null) return "";
        if (n == 0) return "today";
        if (n == 1) return "tomorrow";
        return n > 0 ? "in " + n + " days" : -n + (n == -1 ? " day ago" : " days ago");
    }

    // ---- home ----

    private void home(LinearLayout body) {
        LinearLayout hero = ui.column();
        hero.setBackground(ui.shape(Ui.MAROON, 18, 0));
        hero.setPadding(ui.dp(20), ui.dp(18), ui.dp(20), ui.dp(18));
        String groom = book.setting("groom", ""), bride = book.setting("bride", "");
        hero.addView(ui.serif(groom.isEmpty() || bride.isEmpty() ? "Your wedding" : groom + " & " + bride, 24, Ui.CREAM));
        String start = book.setting("date", ""), end = book.setting("endDate", "");
        String when = start.isEmpty() ? "" : Dates.nice(start)
                + (end.isEmpty() || end.equals(start) ? "" : " and " + Dates.nice(end)) + " " + start.substring(0, 4);
        line(hero, join(when, book.setting("venue", "")), Ui.CREAM);
        Integer days = Dates.between(Dates.today(), start);
        if (days != null) {
            String big = days > 1 ? days + " days to go" : days == 1 ? "1 day to go"
                    : Dates.today().compareTo(end.isEmpty() ? start : end) <= 0 ? "It's happening" : "Congratulations";
            hero.addView(ui.serif(big, 34, Ui.GOLD), ui.spaced(10));
        } else {
            hero.addView(ui.button("Add your date and names", false, edit(SETUP, Book.SETTINGS)), ui.spaced(10));
        }
        body.addView(hero, Ui.match());

        String today = Dates.today();
        List<View> cards = new ArrayList<View>();

        LinearLayout todo = ui.card(null);
        todo.addView(ui.serif("Needs doing", 17, Ui.TEXT));
        int overdue = 0, shown = 0, open = 0;
        for (Rec t : book.sorted("task", "due", "name")) {
            if (t.data.optBoolean("done")) continue;
            open++;
            if (Book.overdue(t, today)) overdue++;
            if (shown < 5) {
                todo.addView(taskRow(t, today), ui.spaced(4));
                shown++;
            }
        }
        if (open == 0) line(todo, "Nothing open.", Ui.MUTED);
        else {
            line(todo, open + " open" + (overdue > 0 ? ", " + overdue + " overdue" : ""),
                    overdue > 0 ? Ui.RED : Ui.MUTED);
            todo.addView(ui.button("All tasks", false, go(MainActivity.TASKS)), ui.spaced(8));
        }
        cards.add(todo);

        LinearLayout next = ui.card(go(MainActivity.EVENTS));
        next.addView(ui.serif("Coming up", 17, Ui.TEXT));
        int n = 0;
        for (Rec e : book.events()) {
            String date = e.data.optString("date");
            if (date.compareTo(today) < 0 || n >= 5) continue;
            next.addView(ui.bold(e.data.optString("name"), 14, Ui.TEXT), ui.spaced(10));
            line(next, join(Dates.nice(date), Dates.time(e.data.optString("time")), daysLeft(date)), Ui.MUTED);
            n++;
        }
        if (n == 0) line(next, "No functions ahead.", Ui.MUTED);
        cards.add(next);

        Book.Totals money = book.totals(null);
        LinearLayout cash = ui.card(go(MainActivity.MONEY));
        cash.addView(ui.serif("Money", 17, Ui.TEXT));
        figures(cash, money);
        cards.add(cash);

        Book.Heads heads = book.heads(null);
        int booked = 0, vendors = 0, buy = 0;
        for (Rec v : book.store.live("vendor")) {
            vendors++;
            if ("Booked".equals(v.data.optString("status"))) booked++;
        }
        for (Rec i : book.store.live("item")) if (!"Bought".equals(i.data.optString("status"))) buy++;
        cards.add(tile("Guests", heads.people + " people", heads.coming + " have said yes", MainActivity.GUESTS));
        cards.add(tile("Vendors", booked + " booked", vendors + " on the list", MainActivity.VENDORS));
        cards.add(tile("Shopping", buy + " to get", "Outfits, jewellery, gifts", MainActivity.SHOPPING));
        if (!activity.sync.on()) {
            cards.add(tile("Sync", "Only on this device", "Pick the shared file to see each other's changes",
                    MainActivity.SETTINGS));
        }
        LinearLayout spacer = ui.column();
        body.addView(spacer, ui.spaced(4));
        cards(body, cards);
    }

    private View tile(String title, String big, String small, String screen) {
        LinearLayout c = ui.card(go(screen));
        c.addView(ui.text(title, 12, Ui.MUTED));
        c.addView(ui.serif(big, 20, Ui.MAROON), ui.spaced(2));
        line(c, small, Ui.MUTED);
        return c;
    }

    private void figures(LinearLayout card, Book.Totals t) {
        LinearLayout row = ui.row();
        row.addView(figure("Planned", t.planned, Ui.TEXT), Ui.weight());
        row.addView(figure("Paid", t.paid, Ui.GREEN), Ui.weight());
        row.addView(figure("Still due", t.due, t.due > 0 ? Ui.MARIGOLD : Ui.TEXT), Ui.weight());
        card.addView(row, ui.spaced(8));
        if (t.planned > 0) {
            card.addView(ui.bar(t.paid + t.due, t.planned), ui.spaced(10));
            line(card, t.left() >= 0 ? Money.format(t.left()) + " of the plan still free"
                    : Money.format(-t.left()) + " over the plan", t.left() >= 0 ? Ui.MUTED : Ui.RED);
        }
    }

    private View figure(String label, long amount, int color) {
        LinearLayout c = ui.column();
        c.addView(ui.text(label, 12, Ui.MUTED));
        c.addView(ui.bold(Money.format(amount), 16, color), ui.spaced(2));
        return c;
    }

    // ---- functions ----

    private void events(LinearLayout body) {
        List<Rec> all = book.events();
        if (all.isEmpty()) empty(body, "No functions yet. Add the first one.");
        String day = null;
        List<View> cards = new ArrayList<View>();
        for (Rec e : all) {
            String date = e.data.optString("date");
            if (!date.equals(day)) {
                cards(body, cards);
                cards = new ArrayList<View>();
                day = date;
                heading(body, date.isEmpty() ? "No date yet" : join(Dates.nice(date), daysLeft(date)));
            }
            LinearLayout c = ui.card(edit(Schema.EVENT, e.id));
            c.addView(ui.bold(e.data.optString("name"), 16, Ui.TEXT));
            line(c, join(Dates.time(e.data.optString("time")), e.data.optString("place")), Ui.MARIGOLD);
            line(c, e.data.optString("notes"), Ui.MUTED);
            if (!e.data.optString("menu").isEmpty()) {
                c.addView(ui.bold("Menu", 12, Ui.MAROON), ui.spaced(8));
                line(c, e.data.optString("menu"), Ui.TEXT);
            }
            int tasks = 0;
            for (Rec t : book.store.live("task")) {
                if (e.id.equals(t.data.optString("event")) && !t.data.optBoolean("done")) tasks++;
            }
            Book.Heads h = book.heads(e.id);
            line(c, join(tasks > 0 ? tasks + (tasks == 1 ? " open task" : " open tasks") : "",
                    h.people > 0 ? h.people + " guests" : ""), Ui.MUTED);
            cards.add(c);
        }
        cards(body, cards);
    }

    // ---- tasks ----

    private View taskRow(final Rec t, String today) {
        LinearLayout row = ui.row();
        CheckBox box = new CheckBox(activity);
        box.setChecked(t.data.optBoolean("done"));
        box.setContentDescription("Done: " + t.data.optString("name"));
        box.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean done) {
                Rec now = book.store.get(t.id);
                if (now == null) return;
                try {
                    book.store.put(t.id, "task", new JSONObject(now.data.toString()).put("done", done));
                } catch (JSONException e) {
                    throw new AssertionError(e);
                }
                activity.changed();
            }
        });
        row.addView(box, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout words = ui.column();
        words.setPadding(ui.dp(4), ui.dp(6), 0, ui.dp(6));
        boolean done = t.data.optBoolean("done");
        words.addView(ui.text(t.data.optString("name"), 15, done ? Ui.MUTED : Ui.TEXT));
        String due = t.data.optString("due");
        line(words, join(book.role(t.data.optString("owner")), due.isEmpty() ? "" : "due " + Dates.nice(due),
                book.name(t.data.optString("event"))), Book.overdue(t, today) ? Ui.RED : Ui.MUTED);
        words.setOnClickListener(edit(Schema.TASK, t.id));
        row.addView(words, Ui.weight());
        return row;
    }

    private void tasks(LinearLayout body) {
        final String me = activity.prefs.getString("me", "");
        chips(body, me.isEmpty() ? new String[] {"Open", "Overdue", "Done"}
                : new String[] {"Open", "Mine", "Overdue", "Done"}, taskFilter, new Pick() {
            public void picked(String v) { taskFilter = v; }
        });
        String today = Dates.today();
        List<View> cards = new ArrayList<View>();
        for (Rec t : book.sorted("task", "due", "name")) {
            boolean done = t.data.optBoolean("done");
            if (done != taskFilter.equals("Done")) continue;
            if (taskFilter.equals("Overdue") && !Book.overdue(t, today)) continue;
            String owner = t.data.optString("owner");
            if (taskFilter.equals("Mine") && !owner.equals(me) && !owner.equals("both")) continue;
            LinearLayout c = ui.card(null);
            c.setPadding(ui.dp(8), ui.dp(6), ui.dp(12), ui.dp(6));
            c.addView(taskRow(t, today), Ui.match());
            cards.add(c);
        }
        if (cards.isEmpty()) empty(body, "Nothing here.");
        cards(body, cards);
    }

    // ---- money ----

    private void money(LinearLayout body) {
        LinearLayout sum = ui.card(null);
        figures(sum, book.totals(null));
        body.addView(sum, ui.spaced(4));

        heading(body, "Payments");
        List<View> cards = new ArrayList<View>();
        for (String status : new String[] {"Due", "Paid"}) {
            for (Rec p : book.sorted("payment", "date", "name")) {
                boolean paid = "Paid".equals(p.data.optString("status"));
                if (paid != status.equals("Paid")) continue;
                LinearLayout c = ui.card(edit(Schema.PAYMENT, p.id));
                LinearLayout top = ui.row();
                top.addView(ui.bold(p.data.optString("name"), 15, Ui.TEXT), Ui.weight());
                top.addView(ui.bold(Money.format(p.data.optLong("amount")), 15, paid ? Ui.GREEN : Ui.MARIGOLD));
                c.addView(top, Ui.match());
                String date = p.data.optString("date");
                line(c, join(paid ? "Paid" : "Due", date.isEmpty() ? "" : Dates.nice(date),
                        book.name(p.data.optString("vendor")), book.name(p.data.optString("budget"))),
                        !paid && !date.isEmpty() && date.compareTo(Dates.today()) < 0 ? Ui.RED : Ui.MUTED);
                String by = book.role(p.data.optString("by"));
                line(c, by.isEmpty() ? "" : "Paid by: " + by, Ui.MUTED);
                cards.add(c);
            }
        }
        if (cards.isEmpty()) empty(body, "No payments yet. Add an advance you have paid or one that's coming.");
        cards(body, cards);

        heading(body, "Budget heads");
        body.addView(ui.button("+ Budget head", false, new View.OnClickListener() {
            public void onClick(View v) { form(Schema.BUDGET, null, null); }
        }), ui.spaced(6));
        cards = new ArrayList<View>();
        for (Rec b : book.sorted("budget", "name")) {
            Book.Totals t = book.totals(b.id);
            LinearLayout c = ui.card(edit(Schema.BUDGET, b.id));
            LinearLayout top = ui.row();
            top.addView(ui.bold(b.data.optString("name"), 15, Ui.TEXT), Ui.weight());
            top.addView(ui.text(t.planned == 0 ? "Set amount" : Money.format(t.planned), 14, Ui.MUTED));
            c.addView(top, Ui.match());
            if (t.paid + t.due > 0 || t.planned > 0) {
                c.addView(ui.bar(t.paid + t.due, t.planned), ui.spaced(8));
                line(c, join("Paid " + Money.format(t.paid), t.due > 0 ? "due " + Money.format(t.due) : ""), Ui.MUTED);
            }
            cards.add(c);
        }
        cards(body, cards);
    }

    // ---- more ----

    private void more(LinearLayout body) {
        String[][] rows = {{MainActivity.VENDORS, "Caterer, decor, photos and the rest"},
                {MainActivity.GUESTS, "Who's coming, invites and rooms"},
                {MainActivity.SHOPPING, "Outfits, jewellery and gifts"},
                {MainActivity.SETTINGS, "Shared file, names and dates"}};
        List<View> cards = new ArrayList<View>();
        for (String[] r : rows) {
            LinearLayout c = ui.card(go(r[0]));
            c.addView(ui.serif(r[0], 18, Ui.MAROON));
            line(c, r[1], Ui.MUTED);
            cards.add(c);
        }
        cards(body, cards);
    }

    // ---- vendors ----

    private void vendors(LinearLayout body) {
        List<View> cards = new ArrayList<View>();
        for (String status : new String[] {"Booked", "Shortlisted", "Looking", "", "Dropped"}) {
            for (final Rec v : book.sorted("vendor", "category", "name")) {
                if (!status.equals(v.data.optString("status"))) continue;
                LinearLayout c = ui.card(edit(Schema.VENDOR, v.id));
                c.addView(ui.bold(v.data.optString("name"), 16, Ui.TEXT));
                line(c, join(v.data.optString("category"), status),
                        status.equals("Booked") ? Ui.GREEN : Ui.MARIGOLD);
                long quote = v.data.optLong("quote");
                line(c, join(v.data.optString("contact"), v.data.optString("phone"),
                        quote > 0 ? "quote " + Money.format(quote) : ""), Ui.MUTED);
                line(c, v.data.optString("notes"), Ui.MUTED);
                final String phone = v.data.optString("phone");
                if (!phone.isEmpty()) c.addView(ui.button("Call", false, dial(phone)), ui.spaced(8));
                cards.add(c);
            }
        }
        if (cards.isEmpty()) empty(body, "No vendors yet.");
        cards(body, cards);
    }

    private View.OnClickListener dial(final String phone) {
        return new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    // Opens the dialler with the number filled in; you press call.
                    activity.startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)));
                } catch (Exception e) {
                    activity.toast("This device cannot make calls");
                }
            }
        };
    }

    // ---- guests ----

    private void guests(LinearLayout body) {
        Book.Heads h = book.heads(null);
        LinearLayout sum = ui.card(null);
        sum.addView(ui.serif(h.people + " people", 22, Ui.MAROON));
        line(sum, join(h.groom + " groom's side", h.bride + " bride's side"), Ui.TEXT);
        line(sum, join(h.coming + " said yes", h.waiting + " yet to reply", h.rooms + " need rooms",
                h.invitesToSend + " invites to send"), Ui.MUTED);
        body.addView(sum, ui.spaced(4));
        body.addView(ui.button("Add several at once", false, new View.OnClickListener() {
            public void onClick(View v) { bulkGuests(); }
        }), ui.spaced(8));
        chips(body, new String[] {"All", "Groom", "Bride", "Rooms", "To invite"}, guestFilter, new Pick() {
            public void picked(String v) { guestFilter = v; }
        });
        final LinearLayout list = ui.column();
        EditText search = new EditText(activity);
        search.setHint("Search by name");
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setText(guestSearch);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                // Only the list is redrawn, so the keyboard stays up while typing.
                guestSearch = s.toString();
                guestList(list);
            }
        });
        body.addView(search, ui.spaced(4));
        body.addView(list, Ui.match());
        guestList(list);
    }

    private void guestList(LinearLayout list) {
        list.removeAllViews();
        List<View> cards = new ArrayList<View>();
        String find = guestSearch.trim().toLowerCase(Locale.getDefault());
        int hidden = 0;
        for (Rec g : book.sorted("guest", "name")) {
            String side = g.data.optString("side");
            if ((guestFilter.equals("Groom") || guestFilter.equals("Bride")) && !guestFilter.equals(side)) continue;
            if (guestFilter.equals("Rooms") && !g.data.optBoolean("stay")) continue;
            if (guestFilter.equals("To invite") && "Sent".equals(g.data.optString("invite"))) continue;
            if (!g.data.optString("name").toLowerCase(Locale.getDefault()).contains(find)) continue;
            if (cards.size() >= MANY) {
                hidden++;
                continue;
            }
            LinearLayout c = ui.card(edit(Schema.GUEST, g.id));
            c.addView(ui.bold(g.data.optString("name"), 15, Ui.TEXT));
            int n = Math.max(1, g.data.optInt("count", 1));
            line(c, join(n + (n == 1 ? " person" : " people"), side.isEmpty() ? "" : side + "'s side",
                    g.data.optString("rsvp"), "Sent".equals(g.data.optString("invite")) ? "invited" : "not invited yet",
                    g.data.optBoolean("stay") ? "needs a room" : ""), Ui.MUTED);
            cards.add(c);
        }
        if (cards.isEmpty()) empty(list, "No one here yet.");
        cards(list, cards);
        if (hidden > 0) empty(list, hidden + " more. Search by name to find them.");
    }

    private void bulkGuests() {
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(22), ui.dp(4), ui.dp(22), ui.dp(8));
        box.addView(ui.text("One family per line. Add a number after a comma for how many people.", 13, Ui.MUTED));
        final EditText lines = new EditText(activity);
        lines.setHint("Sharma family, 4\nRiya");
        lines.setMinLines(5);
        lines.setGravity(Gravity.TOP);
        lines.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        box.addView(lines, Ui.match());
        final RadioGroup side = new RadioGroup(activity);
        side.setOrientation(LinearLayout.HORIZONTAL);
        final RadioButton groom = new RadioButton(activity);
        groom.setId(View.generateViewId());
        groom.setText("Groom's side");
        RadioButton bride = new RadioButton(activity);
        bride.setId(View.generateViewId());
        bride.setText("Bride's side");
        side.addView(groom);
        side.addView(bride);
        side.check(guestFilter.equals("Bride") ? bride.getId() : groom.getId());
        box.addView(side, Ui.match());
        new AlertDialog.Builder(activity)
                .setTitle("Add several guests")
                .setView(box)
                .setPositiveButton("Add", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        int added = 0;
                        String who = side.getCheckedRadioButtonId() == groom.getId() ? "Groom" : "Bride";
                        for (Book.Guest g : Book.parseGuests(lines.getText().toString())) {
                            JSONObject o = preset("name", g.name, "side", who, "invite", "Not sent", "rsvp", "Waiting");
                            try {
                                o.put("count", g.count);
                            } catch (JSONException e) {
                                throw new AssertionError(e);
                            }
                            book.store.put(null, "guest", o);
                            added++;
                        }
                        activity.toast(added + " added");
                        if (added > 0) activity.changed();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---- shopping ----

    private void shopping(LinearLayout body) {
        chips(body, new String[] {"To buy", "All"}, shopFilter, new Pick() {
            public void picked(String v) { shopFilter = v; }
        });
        long total = 0;
        List<View> cards = new ArrayList<View>();
        for (Rec i : book.sorted("item", "status", "name")) {
            String status = i.data.optString("status");
            total += i.data.optLong("cost");
            if (shopFilter.equals("To buy") && status.equals("Bought")) continue;
            LinearLayout c = ui.card(edit(Schema.ITEM, i.id));
            c.addView(ui.bold(i.data.optString("name"), 15, Ui.TEXT));
            long cost = i.data.optLong("cost");
            line(c, join(status, book.role(i.data.optString("owner")), cost > 0 ? Money.format(cost) : "",
                    i.data.optString("shop")), status.equals("Bought") ? Ui.GREEN : Ui.MUTED);
            line(c, i.data.optString("notes"), Ui.MUTED);
            cards.add(c);
        }
        if (cards.isEmpty()) empty(body, "Nothing on the list.");
        cards(body, cards);
        if (total > 0) {
            empty(body, "Costs listed here add up to " + Money.format(total)
                    + ". Money only counts what you enter as payments.");
        }
    }

    // ---- sync and settings ----

    private void settings(LinearLayout body) {
        final Sync sync = activity.sync;
        heading(body, "Shared file");
        LinearLayout card = ui.card(null);
        card.addView(ui.text(sync.status(), 14, Ui.TEXT));
        if (sync.on()) {
            card.addView(ui.button("Sync now", true, new View.OnClickListener() {
                public void onClick(View v) { sync.now(true); }
            }), ui.spaced(10));
            card.addView(ui.button("Pick a different file", false, new View.OnClickListener() {
                public void onClick(View v) { sync.choose(false); }
            }), ui.spaced(8));
            card.addView(ui.button("Stop syncing on this device", false, new View.OnClickListener() {
                public void onClick(View v) {
                    sync.forget();
                    activity.show(activity.screen);
                }
            }), ui.spaced(8));
        } else {
            line(card, "Choose " + Sync.FILE_NAME + " from Google Drive. Every device picks the same file; "
                    + "on the second phone look under Shared with me.", Ui.MUTED);
            card.addView(ui.button("Pick the shared file", true, new View.OnClickListener() {
                public void onClick(View v) { sync.choose(false); }
            }), ui.spaced(10));
            card.addView(ui.button("Make a new one instead", false, new View.OnClickListener() {
                public void onClick(View v) { sync.choose(true); }
            }), ui.spaced(8));
        }
        body.addView(card, ui.spaced(8));

        heading(body, "This device is used by");
        final String me = activity.prefs.getString("me", "");
        LinearLayout who = ui.row();
        for (final String role : new String[] {"groom", "bride", ""}) {
            TextView c = ui.chip(role.isEmpty() ? "Shared" : book.role(role), role.equals(me), new View.OnClickListener() {
                public void onClick(View v) {
                    activity.prefs.edit().putString("me", role).apply();
                    activity.show(activity.screen);
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.rightMargin = ui.dp(8);
            who.addView(c, p);
        }
        body.addView(who, ui.spaced(8));

        heading(body, "The wedding");
        LinearLayout w = ui.card(edit(SETUP, Book.SETTINGS));
        for (Schema.Field f : SETUP.fields) {
            String value = book.settings().optString(f.key);
            if (f.kind == Schema.Kind.DATE && !value.isEmpty()) value = Dates.nice(value) + " " + value.substring(0, 4);
            line(w, f.label + ": " + (value.isEmpty() ? "not set" : value), Ui.TEXT);
        }
        line(w, "Tap to change", Ui.MAROON);
        body.addView(w, ui.spaced(8));

        String version = "";
        try {
            version = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            version = "unknown";
        }
        empty(body, "Version " + version);
        if (activity.updater.enabled()) {
            body.addView(ui.button("Check for an update", false, new View.OnClickListener() {
                public void onClick(View v) { activity.updater.check(true); }
            }), ui.spaced(8));
        }
    }
}
