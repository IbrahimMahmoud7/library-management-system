package com.example.librarymanagementsystem;

import android.database.Cursor;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** سجل الاستعارات (Use Case: View loan history): كل الاستعارات الجارية والمرجّعة مع الغرامات. */
public class LoanHistoryActivity extends AuthedActivity implements RowAdapter.Listener {

    private RowAdapter adapter;
    private TextInputEditText etSearch;
    private TextView tvEmpty;

    @Override protected int layoutId() { return R.layout.activity_list; }
    @Override protected int rootId() { return R.id.list_root; }

    @Override
    protected void onReady() {
        ((TextView) findViewById(R.id.tv_screen_title)).setText(R.string.btn_history);
        ((TextInputLayout) findViewById(R.id.til_search)).setHint(getString(R.string.history_search_hint));
        findViewById(R.id.fab_add).setVisibility(View.GONE);
        etSearch = findViewById(R.id.et_search);
        tvEmpty = findViewById(R.id.tv_empty);

        RecyclerView rv = findViewById(R.id.rv_list);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RowAdapter(this);
        rv.setAdapter(adapter);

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
        Cursor c = db.getLoanHistory(q);
        int iId = c.getColumnIndexOrThrow("loan_id");
        int iTitle = c.getColumnIndexOrThrow("title");
        int iMember = c.getColumnIndexOrThrow("member_name");
        int iLoan = c.getColumnIndexOrThrow("loan_date");
        int iReturn = c.getColumnIndexOrThrow("return_date");
        int iFine = c.getColumnIndexOrThrow("fine_amount");
        int iPaid = c.getColumnIndexOrThrow("fine_paid");
        while (c.moveToNext()) {
            String returned = c.getString(iReturn);
            String state = returned == null
                    ? getString(R.string.borrowed_on, c.getString(iLoan)) + " • " + getString(R.string.still_out)
                    : getString(R.string.borrowed_on, c.getString(iLoan)) + " • "
                    + getString(R.string.returned_on, returned);
            boolean hasFine = !c.isNull(iFine);
            boolean unpaid = hasFine && c.getInt(iPaid) == 0;
            if (hasFine) {
                String amount = String.format(Locale.US, "%.2f", c.getDouble(iFine));
                state += "\n" + getString(unpaid ? R.string.fine_unpaid_label : R.string.fine_paid_label, amount);
            }
            rows.add(Row.item("history", c.getInt(iId), c.getString(iTitle),
                    getString(R.string.member_label, c.getString(iMember)),
                    state, unpaid, null, null));
        }
        c.close();

        adapter.setRows(rows);
        tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        tvEmpty.setText(q.isEmpty() ? R.string.history_empty : R.string.books_no_results);
    }

    @Override public void onRowClick(Row row) { }
    @Override public void onAction(Row row, int which) { }
}
