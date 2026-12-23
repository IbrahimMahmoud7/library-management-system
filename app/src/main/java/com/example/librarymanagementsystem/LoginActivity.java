package com.example.librarymanagementsystem;

import android.content.Intent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class LoginActivity extends AppCompatActivity {

    private TextInputLayout tilUsername, tilPassword;
    private TextInputEditText etUsername, etPassword;
    private DatabaseHelper db;
    private boolean memberMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Restore the correct home screen for the saved account type.
        if (Session.isLoggedIn(this)) {
            if (Session.isMember(this)) {
                Intent i = new Intent(this, MemberHomeActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                finish();
            } else {
                openHome();
            }
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.login_root), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        LanguageSwitcher.bind(this, R.id.btn_language);

        db = DatabaseHelper.getInstance(this);

        tilUsername = findViewById(R.id.til_username);
        tilPassword = findViewById(R.id.til_password);
        etUsername = findViewById(R.id.et_username);
        etPassword = findViewById(R.id.et_password);
        MaterialButton btnLogin = findViewById(R.id.btn_login);
        MaterialButton btnMode = findViewById(R.id.btn_login_mode);
        android.widget.TextView tvLoginTitle = findViewById(R.id.tv_login_title);
        android.widget.TextView tvLoginSubtitle = findViewById(R.id.tv_login_subtitle);
        MaterialButton btnSignup = findViewById(R.id.btn_signup);
        btnSignup.setOnClickListener(v -> startActivity(new Intent(this, MemberSignUpActivity.class)));
        boolean ar = "ar".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        MaterialButton btnForgot = new MaterialButton(this, null,
                com.google.android.material.R.attr.borderlessButtonStyle);
        btnForgot.setText(ar ? "نسيت كلمة السر؟" : "Forgot password?");
        btnForgot.setVisibility(android.view.View.GONE);
        btnForgot.setOnClickListener(v -> showForgotPassword(ar));
        ((android.view.ViewGroup) btnSignup.getParent()).addView(btnForgot);
        btnMode.setOnClickListener(v -> {
            memberMode = !memberMode;
            tilUsername.setHint(memberMode ? R.string.member_id_hint : R.string.hint_username);
            etUsername.setInputType(memberMode ? android.text.InputType.TYPE_CLASS_NUMBER : android.text.InputType.TYPE_CLASS_TEXT);
            btnMode.setText(memberMode ? R.string.login_staff_toggle : R.string.login_member_toggle);
            tvLoginTitle.setText(memberMode ? R.string.login_member_title : R.string.login_title);
            tvLoginSubtitle.setText(memberMode ? R.string.login_member_subtitle : R.string.login_subtitle);
            btnSignup.setVisibility(memberMode ? android.view.View.VISIBLE : android.view.View.GONE);
            btnForgot.setVisibility(memberMode ? android.view.View.VISIBLE : android.view.View.GONE);
            etUsername.setText("");
            etPassword.setText("");
            tilUsername.setError(null);
            tilPassword.setError(null);
        });
        btnLogin.setOnClickListener(v -> attemptLogin());
        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin();
                return true;
            }
            return false;
        });
    }

    /** نسيت كلمة السر، خطوة 1: العضو يكتب التليفون أو الإيميل المسجل. */
    private void showForgotPassword(boolean ar) {
        android.widget.LinearLayout box = dialogBox();
        android.widget.EditText contact = field(box, ar ? "التليفون أو الإيميل" : "Phone or email",
                android.text.InputType.TYPE_CLASS_TEXT);
        androidx.appcompat.app.AlertDialog dialog = dialog(box,
                ar ? "نسيت كلمة السر" : "Forgot password", ar ? "التالي" : "Next");
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = contact.getText().toString().trim();
            android.database.Cursor c = db.getReadableDatabase().rawQuery(
                    "SELECT member_id FROM member WHERE phone=? OR email=? COLLATE NOCASE",
                    new String[]{value, value});
            int count = value.isEmpty() ? 0 : c.getCount();
            int memberId = count == 1 && c.moveToFirst() ? c.getInt(0) : -1;
            c.close();
            if (memberId == -1) {
                contact.setError(count > 1
                        ? (ar ? "البيانات دي لأكتر من عضو، راجع أمين المكتبة" : "Shared by several members, ask the librarian")
                        : (ar ? "مفيش عضو بالبيانات دي" : "No member found"));
                return;
            }
            dialog.dismiss();
            showNewPassword(ar, memberId);
        });
    }

    /** خطوة 2: إنشاء كلمة سر جديدة. */
    private void showNewPassword(boolean ar, int memberId) {
        android.widget.LinearLayout box = dialogBox();
        int type = android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD;
        android.widget.EditText pass = field(box, ar ? "كلمة السر الجديدة (6 على الأقل)" : "New password (6 or more)", type);
        android.widget.EditText confirm = field(box, ar ? "تأكيد كلمة السر" : "Confirm password", type);
        androidx.appcompat.app.AlertDialog dialog = dialog(box,
                ar ? "إنشاء كلمة سر جديدة" : "Create new password", ar ? "حفظ" : "Save");
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String password = pass.getText().toString();
            if (password.length() < 6) {
                pass.setError(ar ? "6 حروف أو أرقام على الأقل" : "At least 6 characters");
                return;
            }
            if (!password.equals(confirm.getText().toString())) {
                confirm.setError(ar ? "كلمتين السر مش زي بعض" : "Passwords do not match");
                return;
            }
            android.content.ContentValues values = new android.content.ContentValues();
            values.put("password_hash", DatabaseHelper.hash(password));
            db.getWritableDatabase().update("member", values, "member_id=?",
                    new String[]{String.valueOf(memberId)});
            etUsername.setText(String.valueOf(memberId)); // رقم العضوية بيتكتب لوحده
            android.widget.Toast.makeText(this,
                    (ar ? "تم. رقم عضويتك: " : "Done. Your member ID: ") + memberId,
                    android.widget.Toast.LENGTH_LONG).show();
            dialog.dismiss();
        });
    }

    private android.widget.LinearLayout dialogBox() {
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        return box;
    }

    // الزرار بيتظبط بعد show علشان الشباك ميقفلش لو البيانات غلط
    private androidx.appcompat.app.AlertDialog dialog(android.view.View view, String title, String ok) {
        return new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setView(view)
                .setPositiveButton(ok, null)
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private android.widget.EditText field(android.widget.LinearLayout box, String hint, int type) {
        android.widget.EditText e = new android.widget.EditText(this);
        e.setHint(hint);
        e.setInputType(type);
        box.addView(e);
        return e;
    }

    private void attemptLogin() {
        tilUsername.setError(null);
        tilPassword.setError(null);

        String username = etUsername.getText() == null ? "" : etUsername.getText().toString().trim();
        String password = etPassword.getText() == null ? "" : etPassword.getText().toString();

        if (username.isEmpty()) {
            tilUsername.setError(getString(R.string.error_username_required));
            return;
        }
        if (password.isEmpty()) {
            tilPassword.setError(getString(R.string.error_password_required));
            return;
        }

        if (memberMode) {
            int memberId;
            try { memberId = Integer.parseInt(username); }
            catch (NumberFormatException e) { memberId = -1; }
            if (memberId <= 0 || db.loginMember(memberId, password) == -1) {
                tilPassword.setError(getString(R.string.member_login_failed));
                return;
            }
            Session.startMember(this, memberId, db.getMemberName(memberId));
            openHome();
            return;
        }
        int librarianId = db.login(username, password);
        if (librarianId == -1) {
            tilPassword.setError(getString(R.string.error_login_failed));
            return;
        }
        Session.start(this, librarianId, db.getLibrarianName(librarianId), db.getRole(librarianId));
        openHome();
    }

    private void openHome() {
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}
