package com.example.librarymanagementsystem;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

/** شاشة الكتب: قايمة + بحث + زر إضافة. الضغط على كتاب بيفتح التعديل. */
public class BooksActivity extends AppCompatActivity {

    private DatabaseHelper db;
    private BookAdapter adapter;
    private TextView tvEmpty;
    private TextInputEditText etSearch;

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

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_books);

        View back = findViewById(R.id.btn_back);
        if (back != null) back.setOnClickListener(v -> finish());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.books_root), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        db = DatabaseHelper.getInstance(this);
        tvEmpty = findViewById(R.id.tv_empty);
        etSearch = findViewById(R.id.et_search);

        RecyclerView rv = findViewById(R.id.rv_books);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new BookAdapter(book -> {
            Intent i = new Intent(this, BookFormActivity.class);
            i.putExtra(BookFormActivity.EXTRA_BOOK_ID, book.id);
            startActivity(i);
        });
        rv.setAdapter(adapter);

        findViewById(R.id.fab_add).setOnClickListener(v ->
                startActivity(new Intent(this, BookFormActivity.class)));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { loadBooks(); }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (db != null) loadBooks();
    }

    private void loadBooks() {
        String q = etSearch.getText() == null ? "" : etSearch.getText().toString().trim();
        List<Book> list = new ArrayList<>();
        Cursor c = db.searchBooks(q);
        int iId = c.getColumnIndexOrThrow("book_id");
        int iTitle = c.getColumnIndexOrThrow("title");
        int iIsbn = c.getColumnIndexOrThrow("isbn");
        int iAvail = c.getColumnIndexOrThrow("copies_available");
        int iAuthors = c.getColumnIndexOrThrow("authors");
        int iTotal = c.getColumnIndexOrThrow("copies_total");
        while (c.moveToNext()) {
            list.add(new Book(c.getInt(iId), c.getString(iTitle), c.getString(iIsbn),
                    c.getString(iAuthors), c.getInt(iAvail), c.getInt(iTotal)));
        }
        c.close();

        adapter.setItems(list);
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        tvEmpty.setText(q.isEmpty() ? R.string.books_empty : R.string.books_no_results);
    }
}
