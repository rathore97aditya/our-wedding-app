package app.ourwedding.core;

/**
 * What each kind of record holds. The forms, the lists and the sheet tabs are all built from
 * this, much as a JPA entity drives its table: add a field here and it shows up everywhere.
 */
public final class Schema {
    private Schema() { }

    public enum Kind { TEXT, LONG, DATE, TIME, NUMBER, MONEY, CHOICE, ROLE, REF, REFS, FLAG, PHONE }

    public static final class Field {
        public final String key, label;
        public final Kind kind;
        /** For CHOICE: the values, stored as shown. For REF and REFS: the one target type. */
        public final String[] options;

        Field(String key, String label, Kind kind, String... options) {
            this.key = key;
            this.label = label;
            this.kind = kind;
            this.options = options;
        }
    }

    public static final class Type {
        public final String id, one, many;
        public final Field[] fields;

        Type(String id, String one, String many, Field... fields) {
            this.id = id;
            this.one = one;
            this.many = many;
            this.fields = fields;
        }

        public Field field(String key) {
            for (Field f : fields) if (f.key.equals(key)) return f;
            return null;
        }
    }

    public static final Type EVENT = new Type("event", "function", "Functions",
            new Field("name", "Function", Kind.TEXT),
            new Field("date", "Date", Kind.DATE),
            new Field("time", "Time", Kind.TIME),
            new Field("place", "Place", Kind.TEXT),
            new Field("menu", "Menu", Kind.LONG),
            new Field("notes", "Notes", Kind.LONG));

    public static final Type TASK = new Type("task", "task", "Tasks",
            new Field("name", "What needs doing", Kind.TEXT),
            new Field("owner", "Who", Kind.ROLE),
            new Field("due", "Due", Kind.DATE),
            new Field("done", "Done", Kind.FLAG),
            new Field("event", "For function", Kind.REF, "event"),
            new Field("notes", "Notes", Kind.LONG));

    public static final Type VENDOR = new Type("vendor", "vendor", "Vendors",
            new Field("name", "Name", Kind.TEXT),
            new Field("category", "Service", Kind.CHOICE, "Venue", "Caterer", "Decor", "Photo and video",
                    "Makeup", "Mehndi", "Music", "Pandit", "Transport", "Stay", "Invitations", "Outfits",
                    "Jewellery", "Other"),
            new Field("status", "Status", Kind.CHOICE, "Looking", "Shortlisted", "Booked", "Dropped"),
            new Field("contact", "Contact person", Kind.TEXT),
            new Field("phone", "Phone", Kind.PHONE),
            new Field("quote", "Quote", Kind.MONEY),
            new Field("notes", "Notes", Kind.LONG));

    public static final Type BUDGET = new Type("budget", "budget head", "Budget",
            new Field("name", "Head", Kind.TEXT),
            new Field("planned", "Planned amount", Kind.MONEY),
            new Field("notes", "Notes", Kind.LONG));

    public static final Type PAYMENT = new Type("payment", "payment", "Payments",
            new Field("name", "What for", Kind.TEXT),
            new Field("amount", "Amount", Kind.MONEY),
            new Field("status", "Status", Kind.CHOICE, "Due", "Paid"),
            new Field("date", "Due or paid on", Kind.DATE),
            new Field("budget", "Budget head", Kind.REF, "budget"),
            new Field("vendor", "Vendor", Kind.REF, "vendor"),
            new Field("by", "Paid by", Kind.ROLE),
            new Field("notes", "Notes", Kind.LONG));

    public static final Type GUEST = new Type("guest", "guest", "Guests",
            new Field("name", "Name or family", Kind.TEXT),
            new Field("side", "Side", Kind.CHOICE, "Groom", "Bride"),
            new Field("count", "How many people", Kind.NUMBER),
            new Field("phone", "Phone", Kind.PHONE),
            new Field("invite", "Invite", Kind.CHOICE, "Not sent", "Sent"),
            new Field("rsvp", "Reply", Kind.CHOICE, "Waiting", "Coming", "Not coming"),
            new Field("events", "Invited to (none ticked means all)", Kind.REFS, "event"),
            new Field("stay", "Needs a room", Kind.FLAG),
            new Field("arrival", "Arrival", Kind.TEXT),
            new Field("notes", "Notes", Kind.LONG));

    public static final Type ITEM = new Type("item", "item", "Shopping",
            new Field("name", "Item", Kind.TEXT),
            new Field("owner", "For or by", Kind.ROLE),
            new Field("status", "Status", Kind.CHOICE, "To buy", "Ordered", "Bought"),
            new Field("cost", "Cost", Kind.MONEY),
            new Field("shop", "Shop", Kind.TEXT),
            new Field("notes", "Notes", Kind.LONG));

    /** One record, "settings:main": the wedding itself. */
    public static final Type SETTINGS = new Type("settings", "wedding details", "Wedding",
            new Field("groom", "Groom's name", Kind.TEXT),
            new Field("bride", "Bride's name", Kind.TEXT),
            new Field("date", "First wedding day", Kind.DATE),
            new Field("endDate", "Last wedding day", Kind.DATE),
            new Field("venue", "Venue", Kind.TEXT));

    public static final Type[] ALL = {EVENT, TASK, BUDGET, PAYMENT, VENDOR, GUEST, ITEM};
}
