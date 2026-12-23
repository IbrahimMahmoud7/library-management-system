package com.example.librarymanagementsystem;

import android.database.Cursor;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** المتأخرات والغرامات: قايمة المتأخرين (مع إرجاع) + الغرامات غير المدفوعة (مع تسجيل الدفع). */
public class OverdueActivity extends AuthedActivity implements RowAdapter.Listener {

    private RowAdapter adapter;

    @Override protected int layoutId() { return R.layout.activity_list; }
    @Override protected int rootId() { return R.id.list_root; }

    @Override
    protected void onReady() {
        ((TextView) findViewById(R.id.tv_screen_title)).setText(R.string.btn_overdue);
        findViewById(R.id.til_search).setVisibility(View.GONE);
        findViewById(R.id.fab_add).setVisibility(View.GONE);
        findViewById(R.id.tv_empty).setVisibility(View.GONE);

        RecyclerView rv = findViewById(R.id.rv_list);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RowAdapter(this);
        rv.setAdapter(adapter);
    }

    @Override
    protected void refresh() {
        List<Row> rows = new ArrayList<>();
        double perDay = db.getFinePerDay();

        rows.add(Row.header(getString(R.string.overdue_header)));
        Cursor c = db.getOverdueLoans();
        int iId = c.getColumnIndexOrThrow("loan_id");
        int iTitle = c.getColumnIndexOrThrow("title");
        int iMember = c.getColumnIndexOrThrow("member_name");
        int iPhone = c.getColumnIndexOrThrow("phone");
        int iDays = c.getColumnIndexOrThrow("days_late");
        boolean any = false;
        while (c.moveToNext()) {
            any = true;
            int days = c.getInt(iDays);
            String phone = c.getString(iPhone);
            String who = getString(R.string.member_label, c.getString(iMember))
                    + (phone != null && !phone.isEmpty() ? " • " + phone : "");
            rows.add(Row.item("loan", c.getInt(iId), c.getString(iTitle), who,
                    getString(R.string.days_late_fine, days,
                            String.format(Locale.US, "%.2f", days * perDay)),
                    true, getString(R.string.return_book), null));
        }
        c.close();
        if (!any) rows.add(Row.item("none", 0, getString(R.string.no_overdue), null, null,
                false, null, null));

        rows.add(Row.header(getString(R.string.fines_header,
                String.format(Locale.US, "%.2f", db.getUnpaidFinesTotal()))));
        Cursor f = db.getUnpaidFines();
        int fId = f.getColumnIndexOrThrow("fine_id");
        int fAmount = f.getColumnIndexOrThrow("amount");
        int fMember = f.getColumnIndexOrThrow("member_name");
        int fTitle = f.getColumnIndexOrThrow("title");
        boolean anyFine = false;
        while (f.moveToNext()) {
            anyFine = true;
            rows.add(Row.item("fine", f.getInt(fId),
                    getString(R.string.fine_amount, String.format(Locale.US, "%.2f", f.getDouble(fAmount))),
                    getString(R.string.member_label, f.getString(fMember)) + " • " + f.getString(fTitle),
                    null, false, getString(R.string.mark_paid), null));
        }
        f.close();
        if (!anyFine) rows.add(Row.item("none", 0, getString(R.string.no_fines), null, null,
                false, null, null));

        adapter.setRows(rows);
    }

    @Override
    public void onAction(Row row, int which) {
        if ("loan".equals(row.tag)) {
            Dialogs.returnResult(this, db.returnBook(row.id));
        } else if ("fine".equals(row.tag)) {
            db.markFinePaid(row.id);
            Toast.makeText(this, R.string.fine_paid, Toast.LENGTH_SHORT).show();
        }
        refresh();
    }

    @Override
    public void onRowClick(Row row) { }
}
