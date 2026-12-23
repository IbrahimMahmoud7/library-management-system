package com.example.librarymanagementsystem;

import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** بيع الكتب: لعضو أو لعميل عادي، بسعر وكمية. البيع بيقلّل المخزون. */
public class SalesActivity extends PickerListActivity {

    @Override protected int titleRes() { return R.string.dash_sales_title; }
    @Override protected int actionRes() { return R.string.sell; }
    @Override protected int bookHintRes() { return R.string.hint_book_available; }
    @Override protected int listHeaderRes() { return R.string.recent_sales; }
    @Override protected int emptyRes() { return R.string.no_sales; }
    @Override protected int successRes() { return R.string.sale_done; }
    @Override protected int firstHintRes() { return R.string.hint_customer; }
    @Override protected int pickFirstRes() { return R.string.pick_customer; }
    @Override protected boolean showQuantity() { return true; }
    @Override protected boolean showPrice() { return true; }

    @Override
    protected List<Option> loadFirstOptions() {
        return Option.customers(this, db);
    }

    @Override
    protected List<Option> loadBookOptions() {
        return Option.books(this, db, true);
    }

    @Override
    protected void onBookPicked(Option book) {
        setPrice(db.getBookPrice(book.id)); // السعر المسجّل للكتاب (ممكن تعدّله)
    }

    @Override
    protected String perform(Option customer, Option book) {
        return db.sellBook(customer.id, book.id, getQuantity(), getPrice(),
                Session.getLibrarianId(this));
    }

    @Override
    protected List<Row> loadRows() {
        List<Row> rows = new ArrayList<>();
        Cursor c = db.getRecentSales(30);
        int iId = c.getColumnIndexOrThrow("sale_id");
        int iTitle = c.getColumnIndexOrThrow("title");
        int iCustomer = c.getColumnIndexOrThrow("customer");
        int iQty = c.getColumnIndexOrThrow("quantity");
        int iPrice = c.getColumnIndexOrThrow("unit_price");
        int iDate = c.getColumnIndexOrThrow("sale_date");
        while (c.moveToNext()) {
            int qty = c.getInt(iQty);
            double price = c.getDouble(iPrice);
            String customer = c.getString(iCustomer);
            if (customer == null || customer.isEmpty()) customer = getString(R.string.walk_in);
            rows.add(Row.item("sale", c.getInt(iId), c.getString(iTitle),
                    getString(R.string.customer_label, customer),
                    getString(R.string.sale_line, qty, money(price), money(qty * price))
                            + " • " + getString(R.string.sold_on, c.getString(iDate)),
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
