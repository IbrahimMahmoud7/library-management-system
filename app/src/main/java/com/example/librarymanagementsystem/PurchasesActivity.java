package com.example.librarymanagementsystem;

import android.database.Cursor;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** شراء الكتب من الموردين: بيزوّد النسخ في المخزون ويسجّل التكلفة. */
public class PurchasesActivity extends PickerListActivity {

    @Override protected int titleRes() { return R.string.dash_purchases_title; }
    @Override protected int actionRes() { return R.string.buy; }
    @Override protected int bookHintRes() { return R.string.hint_book; }
    @Override protected int listHeaderRes() { return R.string.recent_purchases; }
    @Override protected int emptyRes() { return R.string.no_purchases; }
    @Override protected int successRes() { return R.string.purchase_done; }
    @Override protected int firstHintRes() { return R.string.hint_supplier; }
    @Override protected int pickFirstRes() { return R.string.pick_supplier; }
    @Override protected boolean showQuantity() { return true; }
    @Override protected boolean showPrice() { return true; }
    @Override protected int priceHintRes() { return R.string.hint_unit_cost; }
    @Override protected int newFirstRes() { return R.string.new_supplier; }

    @Override
    protected List<Option> loadFirstOptions() {
        return Option.suppliers(db);
    }

    @Override
    protected List<Option> loadBookOptions() {
        return Option.books(this, db, false);
    }

    @Override
    protected String perform(Option supplier, Option book) {
        return db.buyBook(supplier.id, book.id, getQuantity(), getPrice(),
                Session.getLibrarianId(this));
    }

    @Override
    protected void onNewFirst() {
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        final EditText name = new EditText(this);
        name.setHint(R.string.supplier_name_hint);
        name.setSingleLine(true);
        final EditText phone = new EditText(this);
        phone.setHint(R.string.supplier_phone_hint);
        phone.setSingleLine(true);
        phone.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        box.addView(name);
        box.addView(phone);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.new_supplier)
                .setView(box)
                .setPositiveButton(R.string.add, (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) return;
                    if (db.addSupplier(n, phone.getText().toString()) == -1) {
                        Toast.makeText(this, R.string.supplier_exists, Toast.LENGTH_SHORT).show();
                    } else {
                        refresh();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    protected List<Row> loadRows() {
        List<Row> rows = new ArrayList<>();
        Cursor c = db.getRecentPurchases(30);
        int iId = c.getColumnIndexOrThrow("purchase_id");
        int iTitle = c.getColumnIndexOrThrow("title");
        int iSupplier = c.getColumnIndexOrThrow("supplier_name");
        int iQty = c.getColumnIndexOrThrow("quantity");
        int iCost = c.getColumnIndexOrThrow("unit_cost");
        int iDate = c.getColumnIndexOrThrow("purchase_date");
        while (c.moveToNext()) {
            int qty = c.getInt(iQty);
            double cost = c.getDouble(iCost);
            rows.add(Row.item("purchase", c.getInt(iId), c.getString(iTitle),
                    getString(R.string.supplier_label, c.getString(iSupplier)),
                    getString(R.string.sale_line, qty, money(cost), money(qty * cost))
                            + " • " + getString(R.string.bought_on, c.getString(iDate)),
                    false, null, null));
        }
        c.close();
        return rows;
    }

    private static String money(double v) {
        return String.format(Locale.US, "%.2f", v);
    }

    @Override
    public void onAction(Row row, int which) { }
}
