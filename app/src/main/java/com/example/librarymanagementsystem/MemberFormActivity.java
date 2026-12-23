package com.example.librarymanagementsystem;

import android.database.Cursor;
import android.graphics.Typeface;
import android.util.Patterns;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.function.Function;

/** إضافة عضو جديد، أو تعديل/حذف عضو موجود (للأدمن فقط). */
public class MemberFormActivity extends AuthedActivity {

    public static final String EXTRA_MEMBER_ID = "member_id";

    private int memberId = -1;
    private TextInputLayout tilName, tilPhone, tilEmail;
    private TextInputEditText etName, etPhone, etEmail;

    @Override protected int layoutId() { return R.layout.activity_member_form; }
    @Override protected int rootId() { return R.id.member_form_root; }
    @Override protected boolean adminOnly() { return true; }
    @Override protected void refresh() { showHistory(); }

    @Override
    protected void onReady() {
        memberId = getIntent().getIntExtra(EXTRA_MEMBER_ID, -1);

        tilName = findViewById(R.id.til_name);
        tilPhone = findViewById(R.id.til_phone);
        tilEmail = findViewById(R.id.til_email);
        etName = findViewById(R.id.et_name);
        etPhone = findViewById(R.id.et_phone);
        etEmail = findViewById(R.id.et_email);

        TextView tvMemberId = findViewById(R.id.tv_member_id);
        if (memberId != -1) {
            tvMemberId.setText(getString(R.string.member_id_display, memberId));
            tvMemberId.setVisibility(View.VISIBLE);
            Cursor c = db.getMember(memberId);
            if (!c.moveToFirst()) {
                c.close();
                finish();
                return;
            }
            ((TextView) findViewById(R.id.tv_form_title)).setText(R.string.edit_member);
            etName.setText(c.getString(0));
            etEmail.setText(c.isNull(1) ? "" : c.getString(1));
            etPhone.setText(c.isNull(2) ? "" : c.getString(2));
            c.close();
            findViewById(R.id.btn_delete).setVisibility(View.VISIBLE);
        }

        findViewById(R.id.btn_save).setOnClickListener(v -> save());
        findViewById(R.id.btn_delete).setOnClickListener(v -> confirmDelete());
    }

    private LinearLayout history;

    /** معاملات العضو: الاستعارات والحجوزات والمشتريات والغرامات. */
    private void showHistory() {
        if (memberId == -1) return;
        if (history == null) {
            history = new LinearLayout(this);
            history.setOrientation(LinearLayout.VERTICAL);
            ((ViewGroup) findViewById(R.id.btn_delete).getParent()).addView(history);
        }
        history.removeAllViews();
        boolean ar = "ar".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());

        section(ar ? "الاستعارات" : "Loans", ar,
                "SELECT b.title, l.loan_date, l.due_date, l.return_date FROM loan l " +
                "JOIN book b ON b.book_id=l.book_id WHERE l.member_id=? ORDER BY l.loan_id DESC",
                c -> c.getString(0)
                        + (ar ? "\nتاريخ الاستعارة: " : "\nBorrowed: ") + c.getString(1)
                        + (c.isNull(3)
                        ? (ar ? "\nلم يُرجع، الاستحقاق: " : "\nNot returned, due: ") + c.getString(2)
                        : (ar ? "\nرجع يوم: " : "\nReturned: ") + c.getString(3)));

        section(ar ? "الحجوزات" : "Reservations", ar,
                "SELECT b.title, r.reserved_at, r.status FROM reservation r " +
                "JOIN book b ON b.book_id=r.book_id WHERE r.member_id=? ORDER BY r.reservation_id DESC",
                c -> {
                    String st = c.getString(2);
                    int label = "pending".equals(st) ? R.string.status_pending
                            : "fulfilled".equals(st) ? R.string.status_fulfilled : R.string.status_cancelled;
                    return c.getString(0) + "\n" + c.getString(1) + " — " + getString(label);
                });

        section(ar ? "المشتريات" : "Purchases", ar,
                "SELECT b.title, s.quantity, s.unit_price, s.sale_date FROM sale s " +
                "JOIN book b ON b.book_id=s.book_id WHERE s.member_id=? ORDER BY s.sale_id DESC",
                c -> c.getString(0) + " × " + c.getInt(1) + "\n"
                        + getString(R.string.price_label, c.getInt(1) * c.getDouble(2)) + " — " + c.getString(3));

        section(ar ? "الغرامات" : "Fines", ar,
                "SELECT b.title, f.amount, f.is_paid FROM fine f JOIN loan l ON l.loan_id=f.loan_id " +
                "JOIN book b ON b.book_id=l.book_id WHERE l.member_id=? ORDER BY f.fine_id DESC",
                c -> c.getString(0) + "\n" + getString(R.string.price_label, c.getDouble(1)) + " — "
                        + (c.getInt(2) == 1 ? (ar ? "مدفوعة" : "Paid") : (ar ? "غير مدفوعة" : "Unpaid")));
    }

    private void section(String title, boolean ar, String sql, Function<Cursor, String> row) {
        Cursor c = db.getReadableDatabase().rawQuery(sql, new String[]{String.valueOf(memberId)});
        line(title + " (" + c.getCount() + ")", 18, true);
        if (c.getCount() == 0) line(ar ? "لا يوجد" : "None", 14, false);
        while (c.moveToNext()) line(row.apply(c), 14, false);
        c.close();
    }

    private void line(String value, int sp, boolean heading) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        if (heading) t.setTypeface(null, Typeface.BOLD);
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        int d = Math.round(getResources().getDisplayMetrics().density * 8);
        t.setPadding(0, heading ? d * 2 : d / 2, 0, d / 2);
        history.addView(t);
    }

    private void save() {
        tilName.setError(null);
        tilPhone.setError(null);
        tilEmail.setError(null);

        String name = text(etName);
        String phone = text(etPhone);
        String email = text(etEmail);
        boolean valid = true;

        if (name.isEmpty()) {
            tilName.setError(getString(R.string.error_name_required));
            valid = false;
        }
        if (!phone.isEmpty() && !Patterns.PHONE.matcher(phone).matches()) {
            tilPhone.setError(getString(R.string.error_phone_invalid));
            valid = false;
        }
        if (!email.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError(getString(R.string.error_email_invalid));
            valid = false;
        }
        if (!valid) return;

        boolean ok;
        if (memberId == -1) {
            ok = db.addMember(name, email, phone) != -1;
        } else {
            ok = db.updateMember(memberId, name, email, phone) > 0;
        }
        if (!ok) {
            Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_member)
                .setMessage(R.string.delete_member_confirm)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    if (db.deleteMember(memberId)) {
                        Toast.makeText(this, R.string.deleted, Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, R.string.error_member_has_history,
                                Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private static String text(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }
}
