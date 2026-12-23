package app.ourwedding;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.TimePicker;
import app.ourwedding.core.Book;
import app.ourwedding.core.Dates;
import app.ourwedding.core.Money;
import app.ourwedding.core.Rec;
import app.ourwedding.core.Schema;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** One dialog that adds or edits any kind of record, built from its Schema type. */
final class Form {
    /** Reads one input back into the record. Returns a complaint, or null if it is fine. */
    private interface Input {
        String write(JSONObject into) throws JSONException;
    }

    private final MainActivity activity;
    private final Ui ui;
    private final Book book;

    Form(MainActivity activity) {
        this.activity = activity;
        this.ui = activity.ui;
        this.book = activity.book;
    }

    /** id null adds a new record; preset fills a new one. */
    void open(final Schema.Type type, final String id, JSONObject preset) {
        final Rec old = id == null ? null : book.store.get(id);
        final JSONObject start = old != null ? old.data : preset != null ? preset : new JSONObject();
        final List<Input> inputs = new ArrayList<Input>();
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(22), ui.dp(4), ui.dp(22), ui.dp(12));
        for (Schema.Field f : type.fields) add(body, f, start, inputs);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);

        AlertDialog.Builder b = new AlertDialog.Builder(activity)
                .setTitle((old == null && type != Schema.SETTINGS ? "Add " : "Edit ") + type.one)
                .setView(scroll)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null);
        if (old != null && type != Schema.SETTINGS) {
            b.setNeutralButton("Delete", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) { confirmDelete(type, old); }
            });
        }
        final AlertDialog dialog = b.create();
        dialog.show();
        // Set after show, so a refused save leaves the form open.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    // Read what is stored now, so keys this version does not know survive an edit.
                    Rec now = id == null ? null : book.store.get(id);
                    JSONObject data = new JSONObject((now != null ? now.data : start).toString());
                    for (Input input : inputs) {
                        String complaint = input.write(data);
                        if (complaint != null) {
                            activity.toast(complaint);
                            return;
                        }
                    }
                    book.store.put(id, type.id, data);
                    dialog.dismiss();
                    activity.changed();
                } catch (JSONException e) {
                    activity.toast("Could not save: " + e.getMessage());
                }
            }
        });
    }

    private void confirmDelete(Schema.Type type, final Rec old) {
        new AlertDialog.Builder(activity)
                .setTitle("Delete " + type.one + "?")
                .setMessage(old.data.optString("name") + " is removed from both phones.")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        book.store.delete(old.id);
                        activity.changed();
                    }
                })
                .setNegativeButton("Keep", null)
                .show();
    }

    private void add(LinearLayout body, final Schema.Field f, JSONObject start, List<Input> inputs) {
        if (f.kind == Schema.Kind.FLAG) {
            final CheckBox box = new CheckBox(activity);
            box.setText(f.label);
            box.setTextColor(Ui.TEXT);
            box.setChecked(start.optBoolean(f.key));
            body.addView(box, ui.spaced(8));
            inputs.add(new Input() {
                public String write(JSONObject into) throws JSONException {
                    into.put(f.key, box.isChecked());
                    return null;
                }
            });
            return;
        }
        body.addView(ui.text(f.label, 12, Ui.MUTED), ui.spaced(10));
        switch (f.kind) {
            case DATE: date(body, f, start, inputs); break;
            case TIME: time(body, f, start, inputs); break;
            case CHOICE: {
                List<String> values = new ArrayList<String>();
                List<String> shown = new ArrayList<String>();
                for (String o : f.options) { values.add(o); shown.add(o); }
                pick(body, f, start, inputs, values, shown);
                break;
            }
            case ROLE: {
                List<String> values = new ArrayList<String>();
                List<String> shown = new ArrayList<String>();
                for (String r : Book.ROLES) { values.add(r); shown.add(book.role(r)); }
                pick(body, f, start, inputs, values, shown);
                break;
            }
            case REF: {
                List<String> values = new ArrayList<String>();
                List<String> shown = new ArrayList<String>();
                for (Rec r : options(f.options[0])) {
                    values.add(r.id);
                    shown.add(r.data.optString("name"));
                }
                pick(body, f, start, inputs, values, shown);
                break;
            }
            case REFS: many(body, f, start, inputs); break;
            default: typed(body, f, start, inputs);
        }
    }

    private List<Rec> options(String type) {
        return type.equals("event") ? book.events() : book.sorted(type, "name");
    }

    private void typed(LinearLayout body, final Schema.Field f, JSONObject start, List<Input> inputs) {
        final EditText edit = new EditText(activity);
        edit.setTextSize(15);
        edit.setTextColor(Ui.TEXT);
        edit.setContentDescription(f.label);
        String value = start.optString(f.key);
        int kind = InputType.TYPE_CLASS_TEXT;
        if (f.kind == Schema.Kind.LONG) {
            kind |= InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        } else if (f.kind == Schema.Kind.NUMBER) {
            kind = InputType.TYPE_CLASS_NUMBER;
        } else if (f.kind == Schema.Kind.PHONE) {
            kind = InputType.TYPE_CLASS_PHONE;
        } else if (f.kind == Schema.Kind.MONEY) {
            if (start.optLong(f.key) == 0) value = "";
            edit.setHint("25000 or 1.5 lakh");
        } else {
            kind |= InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        }
        edit.setInputType(kind);
        edit.setText(value);
        body.addView(edit, Ui.match());
        inputs.add(new Input() {
            public String write(JSONObject into) throws JSONException {
                String s = edit.getText().toString().trim();
                if (f.key.equals("name") && s.isEmpty()) return f.label + " is empty";
                if (f.kind == Schema.Kind.MONEY) {
                    long v = Money.parse(s);
                    if (v == 0 && !s.isEmpty() && !s.equals("0")) return f.label + ": type a number";
                    into.put(f.key, v);
                } else if (f.kind == Schema.Kind.NUMBER) {
                    int v = 0;
                    try {
                        v = s.isEmpty() ? 0 : Integer.parseInt(s);
                    } catch (NumberFormatException e) {
                        return f.label + ": type a number";
                    }
                    into.put(f.key, v);
                } else {
                    into.put(f.key, s);
                }
                return null;
            }
        });
    }

    private void pick(LinearLayout body, final Schema.Field f, JSONObject start, List<Input> inputs,
            final List<String> values, List<String> shown) {
        String current = start.optString(f.key);
        values.add(0, "");
        shown.add(0, "Not set");
        // Something another version or a deleted record left behind is kept, not silently changed.
        if (!current.isEmpty() && !values.contains(current)) {
            values.add(current);
            shown.add(f.kind == Schema.Kind.REF ? "(deleted)" : current);
        }
        final Spinner spinner = new Spinner(activity);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(activity,
                android.R.layout.simple_spinner_item, shown);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setContentDescription(f.label);
        spinner.setSelection(Math.max(0, values.indexOf(current)));
        body.addView(spinner, Ui.match());
        inputs.add(new Input() {
            public String write(JSONObject into) throws JSONException {
                into.put(f.key, values.get(spinner.getSelectedItemPosition()));
                return null;
            }
        });
    }

    private void many(LinearLayout body, final Schema.Field f, JSONObject start, List<Input> inputs) {
        final List<CheckBox> boxes = new ArrayList<CheckBox>();
        final List<String> ids = new ArrayList<String>();
        JSONArray a = start.optJSONArray(f.key);
        List<String> on = new ArrayList<String>();
        for (int i = 0; a != null && i < a.length(); i++) on.add(a.optString(i));
        for (Rec r : options(f.options[0])) {
            CheckBox box = new CheckBox(activity);
            String day = r.data.optString("date");
            box.setText(r.data.optString("name") + (day.isEmpty() ? "" : " · " + Dates.nice(day)));
            box.setTextColor(Ui.TEXT);
            box.setChecked(on.contains(r.id));
            body.addView(box, Ui.match());
            boxes.add(box);
            ids.add(r.id);
        }
        inputs.add(new Input() {
            public String write(JSONObject into) throws JSONException {
                JSONArray out = new JSONArray();
                for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isChecked()) out.put(ids.get(i));
                into.put(f.key, out);
                return null;
            }
        });
    }

    private void date(LinearLayout body, final Schema.Field f, JSONObject start, List<Input> inputs) {
        final String[] value = {start.optString(f.key)};
        final TextView show = ui.button("", false, null);
        final Runnable paint = new Runnable() {
            public void run() {
                show.setText(value[0].isEmpty() ? "Pick a date"
                        : Dates.nice(value[0]) + " " + value[0].substring(0, Math.min(4, value[0].length())));
            }
        };
        paint.run();
        show.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // An empty date opens on the wedding, which is what most dates here are near.
                String from = value[0].isEmpty() ? book.setting("date", Dates.today()) : value[0];
                int y = 2027, m = 4, d = 1;
                String[] p = from.split("-");
                if (p.length == 3) {
                    y = Integer.parseInt(p[0]);
                    m = Integer.parseInt(p[1]);
                    d = Integer.parseInt(p[2]);
                }
                new DatePickerDialog(activity, new DatePickerDialog.OnDateSetListener() {
                    public void onDateSet(DatePicker picker, int year, int month, int day) {
                        value[0] = Dates.of(year, month, day);
                        paint.run();
                    }
                }, y, m - 1, d).show();
            }
        });
        clearable(body, show, value, paint);
        inputs.add(new Input() {
            public String write(JSONObject into) throws JSONException {
                into.put(f.key, value[0]);
                return null;
            }
        });
    }

    private void time(LinearLayout body, final Schema.Field f, JSONObject start, List<Input> inputs) {
        final String[] value = {start.optString(f.key)};
        final TextView show = ui.button("", false, null);
        final Runnable paint = new Runnable() {
            public void run() {
                show.setText(value[0].isEmpty() ? "Pick a time" : Dates.time(value[0]));
            }
        };
        paint.run();
        show.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int h = 12, m = 0;
                String[] p = value[0].split(":");
                if (p.length == 2) {
                    h = Integer.parseInt(p[0]);
                    m = Integer.parseInt(p[1]);
                }
                new TimePickerDialog(activity, new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker picker, int hour, int minute) {
                        value[0] = String.format(Locale.US, "%02d:%02d", hour, minute);
                        paint.run();
                    }
                }, h, m, false).show();
            }
        });
        clearable(body, show, value, paint);
        inputs.add(new Input() {
            public String write(JSONObject into) throws JSONException {
                into.put(f.key, value[0]);
                return null;
            }
        });
    }

    private void clearable(LinearLayout body, TextView show, final String[] value, final Runnable paint) {
        LinearLayout row = ui.row();
        row.addView(show, Ui.weight());
        TextView clear = ui.button("Clear", false, new View.OnClickListener() {
            public void onClick(View v) {
                value[0] = "";
                paint.run();
            }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.leftMargin = ui.dp(8);
        row.addView(clear, p);
        body.addView(row, ui.spaced(4));
    }
}
