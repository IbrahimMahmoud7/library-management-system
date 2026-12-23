package com.example.librarymanagementsystem;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import java.util.Locale;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** الشاشة الرئيسية (Dashboard): إحصائيات سريعة + أزرار الأقسام. */
public class MainActivity extends AppCompatActivity {

    private DatabaseHelper db;
    private TextView tvBooksSub, tvMembersSub, tvOverdueSub, tvLoansSub, tvReservationsSub, tvSalesSub, tvPurchasesSub;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // لو مفيش تسجيل دخول نرجع لشاشة الدخول
        if (!Session.isLoggedIn(this)) {
            goToLogin();
            return;
        }

        if (Session.isMember(this)) {
            Intent memberIntent = new Intent(this, MemberHomeActivity.class);
            memberIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(memberIntent);
            finish();
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        LanguageSwitcher.bind(this, R.id.btn_language);

        db = DatabaseHelper.getInstance(this);

        // أول مرة والقاعدة فاضية: نضيف كتب وأعضاء تجريبية للديمو (مرة واحدة بس)
        SharedPreferences sp = getSharedPreferences("app", MODE_PRIVATE);
        if (!sp.getBoolean("seeded", false)) {
            if (db.getTotalTitles() == 0 && db.getTotalMembers() == 0) db.seedSampleData();
            sp.edit().putBoolean("seeded", true).apply();
        }

        // 4 كتب إضافية للي عندهم بيانات قديمة (مرة واحدة)
        if (!sp.getBoolean("extra_books_1", false)) {
            if (db.getTotalTitles() > 0) db.seedExtraBooks();
            sp.edit().putBoolean("extra_books_1", true).apply();
        }

        // أسعار وموردين تجريبيين للبيع والشراء (مرة واحدة)
        if (!sp.getBoolean("sales_seed_1", false)) {
            db.seedPricesAndSuppliers();
            sp.edit().putBoolean("sales_seed_1", true).apply();
        }

        tvBooksSub = findViewById(R.id.tv_books_sub);
        tvMembersSub = findViewById(R.id.tv_members_sub);
        tvOverdueSub = findViewById(R.id.tv_overdue_sub);
        tvLoansSub = findViewById(R.id.tv_loans_sub);
        tvSalesSub = findViewById(R.id.tv_sales_sub);
        tvPurchasesSub = findViewById(R.id.tv_purchases_sub);
        tvReservationsSub = findViewById(R.id.tv_reservations_sub);

        ((TextView) findViewById(R.id.tv_welcome))
                .setText(getString(R.string.welcome, Session.getName(this)));

        // أزرار الأدمن بس (حسب الـ Use Case: Manage members / View reports)
        int adminOnly = Session.isAdmin(this) ? View.VISIBLE : View.GONE;
        findViewById(R.id.card_members).setVisibility(adminOnly);
        findViewById(R.id.card_reports).setVisibility(adminOnly);

        open(R.id.btn_books, BooksActivity.class);
        open(R.id.btn_members, MembersActivity.class);
        open(R.id.btn_sales, SalesActivity.class);
        open(R.id.btn_purchases, PurchasesActivity.class);
        open(R.id.btn_loans, LoansActivity.class);
        open(R.id.btn_history, LoanHistoryActivity.class);
        open(R.id.btn_reservations, ReservationsActivity.class);
        open(R.id.btn_overdue, OverdueActivity.class);
        open(R.id.btn_reports, ReportsActivity.class);

        findViewById(R.id.btn_logout).setOnClickListener(v -> {
            Session.end(this);
            goToLogin();
        });
    }

    private void open(int buttonId, Class<?> screen) {
        findViewById(buttonId).setOnClickListener(v -> startActivity(new Intent(this, screen)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (db != null) refreshStats();
    }

    private void refreshStats() {
        tvBooksSub.setText(getString(R.string.dash_books_sub, db.getTotalTitles()));
        tvMembersSub.setText(getString(R.string.dash_members_sub, db.getTotalMembers()));
        tvOverdueSub.setText(getString(R.string.dash_overdue_sub, db.getOverdueCount()));
        tvLoansSub.setText(getString(R.string.dash_loans_sub, db.getActiveLoansCount()));
        tvSalesSub.setText(getString(R.string.dash_sales_sub,
                String.format(Locale.US, "%.2f", db.getTotalSales())));
        tvPurchasesSub.setText(getString(R.string.dash_purchases_sub,
                String.format(Locale.US, "%.2f", db.getTotalPurchases())));
        Cursor pending = db.getPendingReservations();
        int pendingCount = pending.getCount();
        pending.close();
        tvReservationsSub.setText(getString(R.string.dash_reservations_sub, pendingCount));
    }

    private void goToLogin() {
        Intent i = new Intent(this, LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}
