package com.example.librarymanagementsystem;

/** صف عام في القوايم (أعضاء، استعارات، حجوزات، متأخرات، غرامات) أو عنوان قسم. */
public class Row {
    public static final int ITEM = 0, HEADER = 1;

    public final int type;
    public final String tag;     // نوع الصف: "loan" / "fine" / "member" ...
    public final int id;
    public final String line1, line2, line3;
    public final boolean warn;   // السطر الثالث بلون التحذير
    public final String action1, action2;

    private Row(int type, String tag, int id, String l1, String l2, String l3,
                boolean warn, String a1, String a2) {
        this.type = type;
        this.tag = tag;
        this.id = id;
        this.line1 = l1;
        this.line2 = l2;
        this.line3 = l3;
        this.warn = warn;
        this.action1 = a1;
        this.action2 = a2;
    }

    public static Row header(String text) {
        return new Row(HEADER, "header", 0, text, null, null, false, null, null);
    }

    public static Row item(String tag, int id, String l1, String l2, String l3,
                           boolean warn, String a1, String a2) {
        return new Row(ITEM, tag, id, l1, l2, l3, warn, a1, a2);
    }
}
