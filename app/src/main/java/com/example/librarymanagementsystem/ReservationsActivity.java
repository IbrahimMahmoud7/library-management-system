package com.example.librarymanagementsystem;

import android.database.Cursor;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** الحجوزات: حجز كتاب مش متاح + قايمة الحجوزات المعلّقة (تنفيذ أو إلغاء). */
public class ReservationsActivity extends PickerListActivity {

    @Override protected int titleRes() { return R.string.btn_reservations; }
    @Override protected int actionRes() { return R.string.reserve; }
    @Override protected int bookHintRes() { return R.string.hint_book; }
    @Override protected int listHeaderRes() { return R.string.pending_reservations; }
    @Override protected int emptyRes() { return R.string.no_reservations; }
    @Override protected int successRes() { return R.string.reserved; }

    @Override
    protected List<Option> loadBookOptions() {
        return Option.books(this, db, false);
    }

    @Override
    protected String perform(Option member, Option book) {
        return db.reserveBookChecked(member.id, book.id);
    }

    @Override
    protected List<Row> loadRows() {
        List<Row> rows = new ArrayList<>();
        Cursor c = db.getPendingReservations();
        int iId = c.getColumnIndexOrThrow("reservation_id");
        int iTitle = c.getColumnIndexOrThrow("title");
        int iMember = c.getColumnIndexOrThrow("member_name");
        int iDate = c.getColumnIndexOrThrow("reserved_at");
        int iAvail = c.getColumnIndexOrThrow("copies_available");
        while (c.moveToNext()) {
            boolean available = c.getInt(iAvail) > 0;
            rows.add(Row.item("reservation", c.getInt(iId), c.getString(iTitle),
                    getString(R.string.member_label, c.getString(iMember)),
                    getString(R.string.reserved_on, c.getString(iDate))
                            + " • " + getString(available ? R.string.book_available_now
                            : R.string.book_not_yet),
                    false, getString(R.string.fulfill), getString(R.string.cancel_reservation)));
        }
        c.close();
        return rows;
    }

    @Override
    public void onAction(Row row, int which) {
        if (which == 1) {
            String error = db.fulfillReservation(row.id, Session.getLibrarianId(this));
            Toast.makeText(this, error == null ? getString(R.string.loan_issued) : Errors.localize(this, error),
                    error == null ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
        } else {
            db.cancelReservation(row.id);
            Toast.makeText(this, R.string.reservation_cancelled, Toast.LENGTH_SHORT).show();
        }
        refresh();
    }
}
