package com.example.librarymanagementsystem;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * أساس كل الشاشات اللي محتاجة تسجيل دخول: بيتأكد من الدخول (والأدمن لو لازم)،
 * وبيظبط الشاشة والـ db، وبينادي refresh() كل ما الشاشة تظهر.
 */
public abstract class AuthedActivity extends AppCompatActivity {

    protected DatabaseHelper db;
    private boolean ready = false;

    protected abstract int layoutId();
    protected abstract int rootId();
    protected abstract void onReady();
    protected abstract void refresh();

    protected boolean adminOnly() { return false; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!Session.isLoggedIn(this)) {
            Intent i = new Intent(this, LoginActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
            return;
        }
        if (Session.isMember(this)) {
            Toast.makeText(this, R.string.admin_only, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (adminOnly() && !Session.isAdmin(this)) {
            Toast.makeText(this, R.string.admin_only, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(layoutId());

        View back = findViewById(R.id.btn_back);
        if (back != null) back.setOnClickListener(v -> finish());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(rootId()), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        db = DatabaseHelper.getInstance(this);
        onReady();
        ready = true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ready) refresh();
    }
}
