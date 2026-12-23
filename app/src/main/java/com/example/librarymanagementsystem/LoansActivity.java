package com.example.librarymanagementsystem;

import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** الاستعارة والإرجاع: تسجيل استعارة جديدة + قايمة الاستعارات الجارية مع زر إرجاع. */
public class LoansActivity extends PickerListActivity {

    @Override protected int titleRes() { return R.string.btn_loans; }
    @Override protected int actionRes() { return R.string.issue_loan; }
    @Override protected int bookHintRes() { return R.string.hint_book_available; }
    @Override protected int listHeaderRes() { return R.string.active_loans; }
    @Override protected int emptyRes() { return R.string.no_active_loans; }
    @Override protected int successRes() { return R.string.loan_issued; }

    @Override
    protected List<Option> loadBookOptions() {
        return Option.books(this, db, true);
    }

    @Override
    protected String perform(Option member, Option book) {
        return db.issueLoan(member.id, book.id, Session.getLibrarianId(this));
    }

    @Override
    protected List<Row> loadRows() {
        List<Row> rows = new ArrayList<>();
        String today = db.todayString();
        Cursor c = db.getActiveLoans();
        int iId = c.getColumnIndexOrThrow("loan_id");
        int iTitle = c.getColumnIndexOrThrow("title");
        int iMember = c.getColumnIndexOrThrow("member_name");
        int iDue = c.getColumnIndexOrThrow("due_date");
        while (c.moveToNext()) {
            String due = c.getString(iDue);
            boolean late = due.compareTo(today) < 0;
            rows.add(Row.item("loan", c.getInt(iId), c.getString(iTitle),
                    getString(R.string.member_label, c.getString(iMember)),
                    getString(late ? R.string.due_late : R.string.due_on, due),
                    late, getString(R.string.return_book), null));
        }
        c.close();
        return rows;
    }

    @Override
    public void onAction(Row row, int which) {
        double fine = db.returnBook(row.id);
        Dialogs.returnResult(this, fine);
        refresh();
    }
}
