package app.ourwedding;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import app.ourwedding.core.Book;
import app.ourwedding.core.Store;
import java.io.File;
import java.util.Arrays;
import java.util.List;

/** Holds the data, the navigation and the sync timer; Screens draws what is in between. */
public final class MainActivity extends Activity {
    static final String HOME = "Home", EVENTS = "Events", TASKS = "Tasks", MONEY = "Money",
            MORE = "More", VENDORS = "Vendors", GUESTS = "Guests", SHOPPING = "Shopping",
            SETTINGS = "Sync and settings";

    Ui ui;
    Book book;
    Files files;
    Sync sync;
    Updater updater;
    private static final long LOOK = 5 * 60 * 1000;
    SharedPreferences prefs;
    String screen = HOME;
    boolean wide;
    /** Content is wide enough for two columns of cards. */
    boolean two;

    private Screens screens;
    private ScrollView scroll;
    private final Handler handler = new Handler();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = new Ui(this);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        book = new Book(new Store());
        files = new Files(new File(getFilesDir(), "wedding.json"));
        String problem = files.load(book.store, getAssets());
        sync = new Sync(this);
        screens = new Screens(this);
        updater = new Updater(this);
        if (state != null) screen = state.getString("screen", HOME);
        render();
        if (problem != null) toast(problem);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("screen", screen);
    }

    @Override
    protected void onResume() {
        super.onResume();
        sync.start();
        updater.resume();
        handler.postDelayed(look, LOOK);
    }

    @Override
    protected void onPause() {
        sync.stop();
        updater.pause();
        handler.removeCallbacks(look);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        updater.close();
        super.onDestroy();
    }

    /** A new version published while the app is open is offered too, not only on opening it. */
    private final Runnable look = new Runnable() {
        public void run() {
            updater.check(false);
            handler.postDelayed(this, LOOK);
        }
    };

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        // An update found while a form was open is offered once it is closed.
        if (focused && updater != null) updater.offer();
    }

    @Override
    protected void onActivityResult(int request, int result, android.content.Intent data) {
        super.onActivityResult(request, result, data);
        sync.picked(request, result, data);
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        // Unfolding or turning the screen changes how much fits.
        ui = new Ui(this);
        screens = new Screens(this);
        render();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (screen.equals(HOME)) super.onBackPressed();
        else if (!wide && (screen.equals(VENDORS) || screen.equals(GUESTS) || screen.equals(SHOPPING)
                || screen.equals(SETTINGS))) show(MORE);
        else show(HOME);
    }

    void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    /** Something the user did: keep it, draw it, and tell the other phone soon. */
    void changed() {
        save();
        refresh();
        sync.soon();
    }

    void save() {
        String problem = files.save(book.store);
        if (problem != null) toast(problem);
    }

    /** Redraws without losing the scroll position. */
    void refresh() {
        final int y = scroll == null ? 0 : scroll.getScrollY();
        render();
        final ScrollView now = scroll;
        handler.post(new Runnable() {
            public void run() { now.scrollTo(0, y); }
        });
    }

    void show(String name) {
        screen = name;
        render();
    }

    public List<String> screenNames() {
        return Arrays.asList(HOME, EVENTS, TASKS, MONEY, MORE, VENDORS, GUESTS, SHOPPING, SETTINGS);
    }

    public void showScreen(String name) {
        show(name);
    }

    private void render() {
        Configuration c = getResources().getConfiguration();
        wide = c.screenWidthDp >= 600;
        two = c.screenWidthDp - (wide ? 104 : 0) >= 640;

        LinearLayout page = ui.column();
        TextView title = ui.serif(screen.equals(HOME) ? "Our Wedding" : screen, 22, Ui.MAROON);
        title.setPadding(ui.dp(18), ui.dp(14), ui.dp(18), ui.dp(10));
        page.addView(title, Ui.match());

        FrameLayout middle = new FrameLayout(this);
        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(14), 0, ui.dp(14), ui.dp(screens.addLabel(screen) == null ? 24 : 90));
        screens.draw(screen, body);
        scroll.addView(body);
        middle.addView(scroll);
        String add = screens.addLabel(screen);
        if (add != null) {
            TextView button = ui.button(add, true, new View.OnClickListener() {
                public void onClick(View v) { screens.add(screen); }
            });
            button.setElevation(ui.dp(6));
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, ui.dp(52), Gravity.BOTTOM | Gravity.END);
            p.setMargins(0, 0, ui.dp(16), ui.dp(16));
            middle.addView(button, p);
        }
        page.addView(middle, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout root = ui.row();
        root.setGravity(Gravity.NO_GRAVITY);
        root.setBackgroundColor(Ui.BG);
        if (wide) {
            LinearLayout rail = ui.column();
            rail.setPadding(ui.dp(8), ui.dp(12), ui.dp(8), ui.dp(8));
            rail.setBackgroundColor(Ui.CARD);
            for (String s : new String[] {HOME, EVENTS, TASKS, MONEY, VENDORS, GUESTS, SHOPPING, SETTINGS}) {
                rail.addView(tab(s, s.equals(SETTINGS) ? "Sync" : s), ui.spaced(4));
            }
            ScrollView side = new ScrollView(this);
            side.setBackgroundColor(Ui.CARD);
            side.addView(rail);
            root.addView(side, new LinearLayout.LayoutParams(ui.dp(104), -1));
            root.addView(page, new LinearLayout.LayoutParams(0, -1, 1));
            setContentView(root);
        } else {
            LinearLayout whole = ui.column();
            whole.setBackgroundColor(Ui.BG);
            whole.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
            LinearLayout bar = ui.row();
            bar.setBackgroundColor(Ui.CARD);
            bar.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(6));
            for (String s : new String[] {HOME, EVENTS, TASKS, MONEY, MORE}) bar.addView(tab(s, s), Ui.weight());
            View line = new View(this);
            line.setBackgroundColor(Ui.LINE);
            whole.addView(line, new LinearLayout.LayoutParams(-1, ui.dp(1)));
            whole.addView(bar, Ui.match());
            setContentView(whole);
        }
    }

    private View tab(final String name, String label) {
        boolean on = screen.equals(name) || (name.equals(MORE) && !wide && (screen.equals(VENDORS)
                || screen.equals(GUESTS) || screen.equals(SHOPPING) || screen.equals(SETTINGS)));
        TextView t = ui.text(label, 13, on ? Ui.MAROON : Ui.MUTED);
        if (on) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setMinHeight(ui.dp(48));
        t.setBackground(ui.shape(on ? Ui.TINT : Ui.CARD, 16, 0));
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { show(name); }
        });
        return t;
    }
}
