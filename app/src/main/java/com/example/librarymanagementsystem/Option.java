package com.example.librarymanagementsystem;

import android.content.Context;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** اختيار في قايمة منسدلة (id + النص اللي بيظهر). */
public class Option {
    public final int id;
    public final String label;

    public Option(int id, String label) {
        this.id = id;
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }

    public static List<Option> members(DatabaseHelper db) {
        List<Option> list = new ArrayList<>();
        Cursor c = db.getAllMembers();
        int iId = c.getColumnIndexOrThrow("member_id");
        int iName = c.getColumnIndexOrThrow("name");
        int iPhone = c.getColumnIndexOrThrow("phone");
        while (c.moveToNext()) {
            String phone = c.getString(iPhone);
            String label = c.getString(iName)
                    + (phone != null && !phone.isEmpty() ? " (" + phone + ")" : "");
            list.add(new Option(c.getInt(iId), label));
        }
        c.close();
        return list;
    }

    public static List<Option> books(Context context, DatabaseHelper db, boolean onlyAvailable) {
        List<Option> list = new ArrayList<>();
        Cursor c = db.getAllBooks();
        int iId = c.getColumnIndexOrThrow("book_id");
        int iTitle = c.getColumnIndexOrThrow("title");
        int iAvail = c.getColumnIndexOrThrow("copies_available");
        while (c.moveToNext()) {
            int avail = c.getInt(iAvail);
            if (onlyAvailable && avail <= 0) continue;
            String label = c.getString(iTitle)
                    + (onlyAvailable ? "  " + context.getString(R.string.option_available, avail) : "");
            list.add(new Option(c.getInt(iId), label));
        }
        c.close();
        return list;
    }

    /** عملاء البيع: أول اختيار "عميل عادي" (id=0) وبعده الأعضاء */
    public static List<Option> customers(Context context, DatabaseHelper db) {
        List<Option> list = new ArrayList<>();
        list.add(new Option(0, context.getString(R.string.walk_in)));
        list.addAll(members(db));
        return list;
    }

    public static List<Option> suppliers(DatabaseHelper db) {
        List<Option> list = new ArrayList<>();
        Cursor c = db.getAllSuppliers();
        int iId = c.getColumnIndexOrThrow("supplier_id");
        int iName = c.getColumnIndexOrThrow("name");
        while (c.moveToNext()) list.add(new Option(c.getInt(iId), c.getString(iName)));
        c.close();
        return list;
    }
}
