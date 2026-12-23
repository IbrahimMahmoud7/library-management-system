package com.example.librarymanagementsystem;

import android.content.Intent;
import android.database.Cursor;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

/** شاشة الأعضاء (للأدمن فقط): قايمة + بحث + إضافة. الضغط على عضو بيفتح التعديل. */
public class MembersActivity extends AuthedActivity implements RowAdapter.Listener {

    private RowAdapter adapter;
    private TextInputEditText etSearch;
    private TextView tvEmpty;

    @Override protected int layoutId() { return R.layout.activity_list; }
    @Override protected int rootId() { return R.id.list_root; }
    @Override protected boolean adminOnly() { return true; }

    @Override
    protected void onReady() {
        ((TextView) findViewById(R.id.tv_screen_title)).setText(R.string.btn_members);
        ((TextInputLayout) findViewById(R.id.til_search)).setHint(getString(R.string.member_search_hint));
        etSearch = findViewById(R.id.et_search);
        tvEmpty = findViewById(R.id.tv_empty);

        RecyclerView rv = findViewById(R.id.rv_list);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RowAdapter(this);
        rv.setAdapter(adapter);

        ExtendedFloatingActionButton fab = findViewById(R.id.fab_add);
        fab.setText(R.string.add_member);
        fab.setOnClickListener(v -> startActivity(new Intent(this, MemberFormActivity.class)));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { refresh(); }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    @Override
    protected void refresh() {
        String q = etSearch.getText() == null ? "" : etSearch.getText().toString().trim();
        List<Row> rows = new ArrayList<>();
        Cursor c = db.searchMembers(q);
        int iId = c.getColumnIndexOrThrow("member_id");
        int iName = c.getColumnIndexOrThrow("name");
        int iEmail = c.getColumnIndexOrThrow("email");
        int iPhone = c.getColumnIndexOrThrow("phone");
        int iJoin = c.getColumnIndexOrThrow("join_date");
        while (c.moveToNext()) {
            String phone = c.getString(iPhone);
            String email = c.getString(iEmail);
            String contact = (phone == null ? "" : phone)
                    + (phone != null && !phone.isEmpty() && email != null && !email.isEmpty() ? " • " : "")
                    + (email == null ? "" : email);
            String join = c.getString(iJoin);
            rows.add(Row.item("member", c.getInt(iId), c.getString(iName), contact,
                    join == null ? "" : getString(R.string.joined_on, join), false, null, null));
        }
        c.close();

        adapter.setRows(rows);
        tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        tvEmpty.setText(q.isEmpty() ? R.string.members_empty : R.string.books_no_results);
    }

    @Override
    public void onRowClick(Row row) {
        Intent i = new Intent(this, MemberFormActivity.class);
        i.putExtra(MemberFormActivity.EXTRA_MEMBER_ID, row.id);
        startActivity(i);
    }

    @Override
    public void onAction(Row row, int which) { }
}
