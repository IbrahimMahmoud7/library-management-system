package com.example.librarymanagementsystem;

import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

/** إضافة كتاب جديد، أو تعديل/حذف كتاب موجود (لو اتبعت EXTRA_BOOK_ID). */
public class BookFormActivity extends AppCompatActivity {

    public static final String EXTRA_BOOK_ID = "book_id";

    private DatabaseHelper db;
    private int bookId = -1;

    private TextInputLayout tilTitle, tilIsbn, tilYear, tilCopies, tilPrice;
    private TextInputEditText etTitle, etIsbn, etYear, etCopies, etAuthors, etPrice;
    private MaterialAutoCompleteTextView ddCategory;

    private final List<String> catNames = new ArrayList<>();
    private final List<Integer> catIds = new ArrayList<>();
    private int selectedCat = 0; // مكانه في القايمة (0 = من غير تصنيف)

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_book_form);

        View back = findViewById(R.id.btn_back);
        if (back != null) back.setOnClickListener(v -> finish());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.form_root), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        db = DatabaseHelper.getInstance(this);
        bookId = getIntent().getIntExtra(EXTRA_BOOK_ID, -1);

        tilTitle = findViewById(R.id.til_title);
        tilIsbn = findViewById(R.id.til_isbn);
        tilYear = findViewById(R.id.til_year);
        tilCopies = findViewById(R.id.til_copies);
        tilPrice = findViewById(R.id.til_price);
        etPrice = findViewById(R.id.et_price);
        etTitle = findViewById(R.id.et_title);
        etIsbn = findViewById(R.id.et_isbn);
        etYear = findViewById(R.id.et_year);
        etCopies = findViewById(R.id.et_copies);
        etAuthors = findViewById(R.id.et_authors);
        ddCategory = findViewById(R.id.dd_category);

        int selectedCategoryId = 0;
        if (bookId != -1) {
            Cursor c = db.getBook(bookId);
            if (!c.moveToFirst()) {
                c.close();
                finish();
                return;
            }
            ((TextView) findViewById(R.id.tv_form_title)).setText(R.string.edit_book);
            etIsbn.setText(c.isNull(0) ? "" : c.getString(0));
            etTitle.setText(c.getString(1));
            etYear.setText(c.isNull(2) ? "" : String.valueOf(c.getInt(2)));
            etCopies.setText(String.valueOf(c.getInt(3)));
            selectedCategoryId = c.isNull(4) ? 0 : c.getInt(4);
            c.close();
            etAuthors.setText(db.getBookAuthorsText(bookId));
            double price = db.getBookPrice(bookId);
            if (price > 0) {
                etPrice.setText(price == Math.floor(price)
                        ? String.valueOf((long) price) : String.valueOf(price));
            }
            findViewById(R.id.btn_delete).setVisibility(View.VISIBLE);
        } else {
            etCopies.setText("1");
        }

        loadCategories(selectedCategoryId);

        ddCategory.setOnItemClickListener((parent, view, position, id) -> selectedCat = position);
        findViewById(R.id.btn_new_category).setOnClickListener(v -> showNewCategoryDialog());
        findViewById(R.id.btn_save).setOnClickListener(v -> save());
        findViewById(R.id.btn_delete).setOnClickListener(v -> confirmDelete());
    }

    private void loadCategories(int selectId) {
        catNames.clear();
        catIds.clear();
        catNames.add(getString(R.string.no_category));
        catIds.add(0);

        Cursor c = db.getAllCategories();
        int iId = c.getColumnIndexOrThrow("category_id");
        int iName = c.getColumnIndexOrThrow("name");
        while (c.moveToNext()) {
            catIds.add(c.getInt(iId));
            catNames.add(c.getString(iName));
        }
        c.close();

        ddCategory.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, catNames));

        int idx = Math.max(0, catIds.indexOf(selectId));
        selectedCat = idx;
        ddCategory.setText(catNames.get(idx), false);
    }

    private void showNewCategoryDialog() {
        final EditText input = new EditText(this);
        input.setHint(R.string.category_name_hint);
        input.setSingleLine(true);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.new_category)
                .setView(box)
                .setPositiveButton(R.string.add, (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    long id = db.addCategory(name);
                    if (id == -1) {
                        Toast.makeText(this, R.string.category_exists, Toast.LENGTH_SHORT).show();
                    } else {
                        loadCategories((int) id);
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void save() {
        tilTitle.setError(null);
        tilIsbn.setError(null);
        tilYear.setError(null);
        tilCopies.setError(null);
        tilPrice.setError(null);

        String title = text(etTitle);
        String isbn = text(etIsbn);
        String yearStr = text(etYear);
        String copiesStr = text(etCopies);
        String authors = text(etAuthors);
        boolean valid = true;

        if (title.isEmpty()) {
            tilTitle.setError(getString(R.string.error_title_required));
            valid = false;
        }

        int copies = 0;
        try {
            copies = Integer.parseInt(copiesStr);
        } catch (NumberFormatException ignored) { }
        if (copies < 1) {
            tilCopies.setError(getString(R.string.error_copies_invalid));
            valid = false;
        }

        int year = 0;
        if (!yearStr.isEmpty()) {
            try {
                year = Integer.parseInt(yearStr);
            } catch (NumberFormatException e) {
                year = -1;
            }
            if (year < 1000 || year > 2100) {
                tilYear.setError(getString(R.string.error_year_invalid));
                valid = false;
            }
        }

        double price = 0;
        String priceStr = text(etPrice);
        if (!priceStr.isEmpty()) {
            try {
                price = Double.parseDouble(priceStr.replace(',', '.'));
            } catch (NumberFormatException e) {
                price = -1;
            }
            if (price < 0) {
                tilPrice.setError(getString(R.string.error_price_invalid));
                valid = false;
            }
        }
        if (!valid) return;

        int categoryId = catIds.get(selectedCat);

        if (bookId == -1) {
            long newId = db.addBook(isbn, title, year, copies, categoryId);
            if (newId == -1) {
                tilIsbn.setError(getString(R.string.error_isbn_exists));
                return;
            }
            db.setBookAuthors(newId, authors);
            db.setBookPrice(newId, price);
        } else {
            int result = db.updateBook(bookId, isbn, title, year, copies, categoryId);
            if (result == -1) {
                tilCopies.setError(getString(R.string.error_copies_less_than_borrowed));
                return;
            }
            if (result == -2) {
                tilIsbn.setError(getString(R.string.error_isbn_exists));
                return;
            }
            if (result == 0) {
                Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_SHORT).show();
                return;
            }
            db.setBookAuthors(bookId, authors);
            db.setBookPrice(bookId, price);
        }

        Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_book)
                .setMessage(R.string.delete_confirm)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    if (db.deleteBook(bookId)) {
                        Toast.makeText(this, R.string.deleted, Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, R.string.error_delete_has_loans,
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
