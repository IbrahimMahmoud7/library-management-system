package com.example.librarymanagementsystem;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.ImageView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import androidx.appcompat.app.AppCompatActivity;

/** Read-only member area: catalog plus only this member's loans and reservations. */
public class MemberHomeActivity extends AppCompatActivity {
    private DatabaseHelper db;
    private LinearLayout books;
    private TextView loans, reservations, purchases;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!Session.isLoggedIn(this) || !Session.isMember(this)) {
            goToLogin(); return;
        }
        setContentView(R.layout.activity_member_home);
        db = DatabaseHelper.getInstance(this);
        android.content.SharedPreferences sp = getSharedPreferences("catalog", MODE_PRIVATE);
        if (!sp.getBoolean("twelve_books", false)) {
            db.ensureTwelveBooks();
            sp.edit().putBoolean("twelve_books", true).apply();
        }
        ((TextView)findViewById(R.id.tv_member_welcome)).setText(getString(R.string.welcome, Session.getName(this)));
        ((TextView)findViewById(R.id.tv_member_id)).setText(
                getString(R.string.member_id_display, Session.getMemberId(this)));
        books = findViewById(R.id.list_member_books);
        loans = findViewById(R.id.tv_member_loans);
        reservations = findViewById(R.id.tv_member_reservations);
        purchases = findViewById(R.id.tv_member_purchases);
        findViewById(R.id.btn_member_logout).setOnClickListener(v -> { Session.end(this); goToLogin(); });
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.member_home_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        addSearchBox();
        refreshData();
    }

    private android.widget.EditText search;

    /** خانة بحث فوق قايمة الكتب، بتفلتر بالعنوان أو المؤلف وإنت بتكتب. */
    private void addSearchBox() {
        search = new android.widget.EditText(this);
        boolean ar = "ar".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        search.setHint(ar ? "ابحث باسم الكتاب أو المؤلف" : "Search by title or author");
        search.setSingleLine(true);
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { filterBooks(); }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        android.view.ViewGroup parent = (android.view.ViewGroup) books.getParent();
        parent.addView(search, parent.indexOfChild(books),
                new LinearLayout.LayoutParams(-1, dp(52)));
    }

    private void filterBooks() {
        String query = search.getText().toString().trim().toLowerCase();
        for (int i = 0; i < books.getChildCount(); i++) {
            View card = books.getChildAt(i);
            Object tag = card.getTag();
            boolean show = tag == null || tag.toString().contains(query);
            card.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    private void refreshData() {
        books.removeAllViews();
        Cursor c = db.getMemberCatalog();
        while (c.moveToNext()) addBookCard(c.getInt(0), c.getString(1), c.getString(2), c.getInt(3), c.getDouble(4));
        c.close();
        if (books.getChildCount() == 0) books.addView(text(getString(R.string.books_empty), 16));
        filterBooks();

        StringBuilder l = new StringBuilder();
        c = db.getMemberActiveLoans(Session.getMemberId(this));
        while (c.moveToNext()) l.append("• ").append(c.getString(0)).append("\n")
                .append(getString(R.string.due_on, c.getString(2))).append("\n");
        c.close();
        loans.setText(l.length() == 0 ? getString(R.string.member_no_loans) : l.toString().trim());

        StringBuilder r = new StringBuilder();
        c = db.getMemberReservations(Session.getMemberId(this));
        while (c.moveToNext()) {
            String status = c.getString(2);
            int label = "pending".equals(status) ? R.string.status_pending
                    : "fulfilled".equals(status) ? R.string.status_fulfilled : R.string.status_cancelled;
            r.append("• ").append(c.getString(0)).append(" — ").append(getString(label)).append("\n");
        }
        c.close();
        reservations.setText(r.length() == 0 ? getString(R.string.member_no_reservations) : r.toString().trim());

        StringBuilder p = new StringBuilder();
        c = db.getMemberPurchases(Session.getMemberId(this));
        while (c.moveToNext()) p.append("• ").append(c.getString(0)).append(" × ").append(c.getInt(1))
                .append(" — ").append(getString(R.string.price_label, c.getDouble(3))).append("\n")
                .append(getString(R.string.purchased_on, c.getString(2))).append("\n");
        c.close();
        purchases.setText(p.length() == 0 ? getString(R.string.member_no_purchases) : p.toString().trim());
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String value, int sp) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        t.setPadding(0, dp(2), 0, dp(2));
        return t;
    }

    private void addBookCard(int id, String title, String authors, int available, double price) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(8));

        TextView name = text(title, 18);
        name.setTypeface(null, Typeface.BOLD);
        box.addView(name);
        if (!authors.isEmpty()) box.addView(text(authors, 14));
        box.addView(text(getString(R.string.member_book_available, available), 14));
        if (price > 0) box.addView(text(getString(R.string.price_label, price), 16));

        LinearLayout actions = new LinearLayout(this);
        // كلمة قصيرة علشان تكفي في الزرار على الشاشات الصغيرة
        String buyLabel = "ar".equals(getResources().getConfiguration().getLocales().get(0).getLanguage())
                ? "شراء" : "Buy";
        MaterialButton buy = new MaterialButton(this);
        buy.setText(buyLabel);
        buy.setEnabled(price > 0 && available > 0);
        buy.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(getString(R.string.buy_confirm, price))
                .setPositiveButton(buyLabel, (d, w) ->
                        done(db.buyBookAsMember(Session.getMemberId(this), id), R.string.buy_done))
                .setNegativeButton(R.string.cancel, null)
                .show());
        MaterialButton borrow = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        borrow.setText(R.string.borrow);
        borrow.setOnClickListener(v ->
                done(db.reserveBookForMember(Session.getMemberId(this), id), R.string.member_reservation_requested));
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -2, 1);
        half.setMarginEnd(dp(8));
        for (MaterialButton button : new MaterialButton[]{buy, borrow}) {
            button.setMaxLines(1);
            button.setPadding(dp(4), 0, dp(4), 0);
        }
        actions.addView(buy, half);
        actions.addView(borrow, new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(actions);
        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams cover = new LinearLayout.LayoutParams(dp(92), dp(132));
        cover.setMarginStart(dp(12));
        cover.topMargin = dp(12);
        FrameLayout frame = new FrameLayout(this);
        frame.addView(cover(title), new FrameLayout.LayoutParams(-1, -1));
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(image, new FrameLayout.LayoutParams(-1, -1));
        CoverLoader.load(image, title, authors);
        row.addView(frame, cover);
        row.addView(box, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(row);
        card.setTag((title + " " + authors).toLowerCase());
        books.addView(card, lp);
    }

    /** غلاف مرسوم بالكود: لون ثابت لكل عنوان واسم الكتاب عليه. */
    private TextView cover(String title) {
        int[][] colors = {{0xFF1E3A66, 0xFF3D6AA8}, {0xFF7A1F2B, 0xFFC0504D}, {0xFF14532D, 0xFF3E8E5E},
                {0xFF4A235A, 0xFF8E5AA8}, {0xFF7C3A0A, 0xFFD08A3E}, {0xFF0F4C5C, 0xFF2A9D8F}};
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                colors[Math.floorMod(title.hashCode(), colors.length)]);
        bg.setCornerRadius(dp(8));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(13);
        t.setTextColor(0xFFFFFFFF);
        t.setTypeface(Typeface.SERIF, Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(8), dp(8), dp(8));
        t.setBackground(bg);
        return t;
    }

    private void done(String error, int success) {
        Toast.makeText(this, error == null ? getString(success) : Errors.localize(this, error),
                Toast.LENGTH_LONG).show();
        refreshData();
    }

    private void goToLogin() {
        Intent i = new Intent(this, LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i); finish();
    }
}
