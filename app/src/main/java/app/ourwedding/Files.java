package app.ourwedding;

import android.content.res.AssetManager;
import app.ourwedding.core.Store;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import org.json.JSONException;
import org.json.JSONObject;

/** The one file the app keeps, written beside itself first so a crash cannot leave half a file. */
final class Files {
    private final File file;

    Files(File file) {
        this.file = file;
    }

    private static String read(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            for (int n; (n = in.read(chunk)) > 0; ) buf.write(chunk, 0, n);
            return buf.toString("UTF-8");
        } finally {
            in.close();
        }
    }

    /**
     * Loads what was saved, then adds any starter records not seen before. The starter file is put
     * into a private build only and is not part of the source. Returns a message if something was wrong.
     */
    String load(Store store, AssetManager assets) {
        String problem = null;
        if (file.exists()) {
            try {
                store.load(read(new FileInputStream(file)));
            } catch (Exception e) {
                // Keep the unreadable file; never write over the only copy.
                File aside = new File(file.getPath() + ".unreadable-" + System.currentTimeMillis());
                file.renameTo(aside);
                problem = "Saved data could not be read, so it was set aside. Sync to get it back.";
            }
        }
        try {
            String starter = read(assets.open("seed.json"));
            if (store.seed(new JSONObject(starter).getJSONArray("records")) > 0) save(store);
        } catch (FileNotFoundException e) {
            // A build without starter records.
        } catch (IOException e) {
            problem = "Could not read the starter list: " + e.getMessage();
        } catch (JSONException e) {
            problem = "Could not read the starter list: " + e.getMessage();
        }
        return problem;
    }

    String save(Store store) {
        File tmp = new File(file.getPath() + ".tmp");
        try {
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                out.write(store.save().getBytes("UTF-8"));
                out.getFD().sync();
            } finally {
                out.close();
            }
            if (!tmp.renameTo(file)) return "Could not save";
            return null;
        } catch (IOException e) {
            return "Could not save: " + e.getMessage();
        } catch (JSONException e) {
            return "Could not save: " + e.getMessage();
        }
    }
}
