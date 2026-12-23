package app.ourwedding;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.provider.OpenableColumns;
import app.ourwedding.core.SyncFile;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Syncs through one file that every device picks with Android's file picker, normally in Google
 * Drive. The app itself has no internet permission; the Drive app moves the file. It runs on
 * opening, shortly after a change, and every five minutes while open.
 */
final class Sync {
    static final int PICK = 41, CREATE = 42;
    static final String FILE_NAME = "wedding-sync.json";
    private static final long EVERY = 5 * 60 * 1000, AFTER_CHANGE = 3000;

    private final MainActivity activity;
    private final Handler handler = new Handler();
    private boolean running, again, announce, pending;
    private final Runnable tick = new Runnable() {
        public void run() {
            now(false);
            handler.postDelayed(this, EVERY);
        }
    };
    private final Runnable once = new Runnable() {
        public void run() { now(false); }
    };

    Sync(MainActivity activity) {
        this.activity = activity;
    }

    private String pref(String key) {
        return activity.prefs.getString(key, "");
    }

    boolean on() {
        return !pref("file").isEmpty();
    }

    String status() {
        if (!on()) return "Not set up: this device keeps its own copy.";
        String error = pref("error"), last = pref("last"), name = pref("fileName");
        String when = last.isEmpty() ? "Not synced yet." : "Last synced " + last + ".";
        return (name.isEmpty() ? "" : "File: " + name + "\n") + when
                + (error.isEmpty() ? "" : "\nLast try failed: " + error);
    }

    /** Opens Android's file picker, to pick the shared file or to make a new one. */
    void choose(boolean create) {
        Intent i = new Intent(create ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                // Drive does not always label a .json file as one, so anything can be picked;
                // a file that is not ours is refused and left as it was.
                .setType(create ? "application/json" : "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        if (create) i.putExtra(Intent.EXTRA_TITLE, FILE_NAME);
        try {
            activity.startActivityForResult(i, create ? CREATE : PICK);
        } catch (Exception e) {
            activity.toast("No file picker on this device");
        }
    }

    void picked(int request, int result, Intent data) {
        if ((request != PICK && request != CREATE) || result != Activity.RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        ContentResolver resolver = activity.getContentResolver();
        try {
            // Without this the access ends when the phone restarts.
            resolver.takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (SecurityException e) {
            activity.toast("This place will not let the app keep access. Pick the file from Google Drive.");
            return;
        }
        String name = "";
        try {
            Cursor c = resolver.query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null) {
                try {
                    if (c.moveToFirst()) name = c.getString(0);
                } finally {
                    c.close();
                }
            }
        } catch (Exception e) {
            name = "";
        }
        forget();
        activity.prefs.edit().putString("file", uri.toString()).putString("fileName", name == null ? "" : name).apply();
        activity.refresh();
        now(true);
    }

    void forget() {
        activity.prefs.edit().remove("file").remove("fileName").remove("error").remove("last").apply();
    }

    void start() {
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    void stop() {
        handler.removeCallbacks(tick);
        // A change still waiting its few seconds goes now, before the app is left.
        handler.removeCallbacks(once);
        if (pending) now(false);
    }

    void soon() {
        pending = true;
        handler.removeCallbacks(once);
        handler.postDelayed(once, AFTER_CHANGE);
    }

    private static String read(ContentResolver resolver, Uri uri) throws IOException {
        try {
            // Asks the provider for a fresh copy (Android 8+); not every provider answers.
            ContentResolver.class.getMethod("refresh", Uri.class, Bundle.class, CancellationSignal.class)
                    .invoke(resolver, uri, null, null);
        } catch (Exception e) {
            // Read what it has.
        }
        InputStream in = resolver.openInputStream(uri);
        if (in == null) throw new IOException("Could not open the file");
        try {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            for (int n; (n = in.read(chunk)) > 0; ) buf.write(chunk, 0, n);
            return buf.toString("UTF-8");
        } finally {
            in.close();
        }
    }

    private static void write(ContentResolver resolver, Uri uri, String text) throws IOException {
        // "wt" empties the file first; a plain "w" can leave the old tail behind.
        OutputStream out = resolver.openOutputStream(uri, "wt");
        if (out == null) throw new IOException("Could not write the file");
        try {
            out.write(text.getBytes("UTF-8"));
        } finally {
            out.close();
        }
    }

    private static String why(Exception e) {
        if (e instanceof SecurityException) return "Access to the file was lost. Pick it again.";
        if (e instanceof java.io.FileNotFoundException) return "The file could not be opened. Are you online?";
        return e.getMessage() == null ? "Could not reach the file" : e.getMessage();
    }

    /** asked = the person tapped the button, so say how it went. */
    void now(boolean asked) {
        if (!on()) return;
        announce |= asked;
        if (running) {
            again = true;
            return;
        }
        running = true;
        pending = false;
        final String file = pref("file");
        final Uri uri = Uri.parse(file);
        final ContentResolver resolver = activity.getContentResolver();
        new Thread(new Runnable() {
            public void run() {
                try {
                    final String text = read(resolver, uri);
                    handler.post(new Runnable() {
                        public void run() { merge(file, uri, text); }
                    });
                } catch (Exception e) {
                    fail(why(e));
                }
            }
        }).start();
    }

    /** Runs on the UI thread, where the store lives. */
    private void merge(String file, final Uri uri, String text) {
        // The file may have been changed while this was being read.
        if (!file.equals(pref("file"))) {
            finish(null, 0);
            return;
        }
        final SyncFile.Result result;
        try {
            result = SyncFile.merge(activity.book.store, text);
        } catch (Exception e) {
            finish(why(e), 0);
            return;
        }
        if (result.changed > 0) activity.save();
        if (result.write == null) {
            finish(null, result.changed);
            return;
        }
        final ContentResolver resolver = activity.getContentResolver();
        new Thread(new Runnable() {
            public void run() {
                String error = null;
                try {
                    write(resolver, uri, result.write);
                } catch (Exception e) {
                    error = why(e);
                }
                final String failed = error;
                handler.post(new Runnable() {
                    public void run() { finish(failed, result.changed); }
                });
            }
        }).start();
    }

    private void fail(final String error) {
        handler.post(new Runnable() {
            public void run() { finish(error, 0); }
        });
    }

    private void finish(String error, int changes) {
        running = false;
        if (error == null) {
            activity.prefs.edit().remove("error").putString("last",
                    new SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(new Date())).apply();
        } else {
            activity.prefs.edit().putString("error", error).apply();
        }
        if (changes > 0 || activity.screen.equals(MainActivity.SETTINGS)) activity.refresh();
        if (announce) activity.toast(error == null ? "Synced" : "Sync failed: " + error);
        announce = false;
        if (again) {
            again = false;
            now(false);
        }
    }
}
