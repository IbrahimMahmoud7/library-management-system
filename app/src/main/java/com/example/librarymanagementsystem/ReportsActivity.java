package com.example.librarymanagementsystem;

import android.database.Cursor;
import android.widget.TextView;

import java.util.Locale;

/** التقارير (للأدمن فقط): إجماليات + أكتر الكتب استعارة + أنشط الأعضاء. */
public class ReportsActivity extends AuthedActivity {

    @Override protected int layoutId() { return R.layout.activity_reports; }
    @Override protected int rootId() { return R.id.reports_root; }
    @Override protected boolean adminOnly() { return true; }
    @Override protected void onReady() { }

    @Override
    protected void refresh() {
        String summary = getString(R.string.rep_titles, db.getTotalTitles()) + "\n"
                + getString(R.string.rep_copies, db.getTotalCopies()) + "\n"
                + getString(R.string.rep_members, db.getTotalMembers()) + "\n"
                + getString(R.string.rep_active, db.getActiveLoansCount()) + "\n"
                + getString(R.string.rep_overdue, db.getOverdueCount()) + "\n"
                + getString(R.string.rep_fines,
                String.format(Locale.US, "%.2f", db.getUnpaidFinesTotal())) + "\n"
                + getString(R.string.rep_sales,
                String.format(Locale.US, "%.2f", db.getTotalSales())) + "\n"
                + getString(R.string.rep_purchases,
                String.format(Locale.US, "%.2f", db.getTotalPurchases()));
        ((TextView) findViewById(R.id.tv_summary)).setText(summary);

        ((TextView) findViewById(R.id.tv_top_books)).setText(
                topList(db.getMostBorrowedBooks(5), "title", "times_borrowed"));
        ((TextView) findViewById(R.id.tv_top_members)).setText(
                topList(db.getMostActiveMembers(5), "name", "loans_count"));
    }

    private String topList(Cursor c, String nameCol, String countCol) {
        StringBuilder sb = new StringBuilder();
        int iName = c.getColumnIndexOrThrow(nameCol);
        int iCount = c.getColumnIndexOrThrow(countCol);
        int n = 0;
        while (c.moveToNext()) {
            n++;
            if (n > 1) sb.append("\n");
            sb.append(n).append(". ").append(c.getString(iName))
                    .append(" — ").append(getString(R.string.times, c.getInt(iCount)));
        }
        c.close();
        return n == 0 ? getString(R.string.no_loans_yet) : sb.toString();
    }
}
