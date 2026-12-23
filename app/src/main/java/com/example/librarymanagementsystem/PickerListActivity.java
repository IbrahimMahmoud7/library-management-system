package com.example.librarymanagementsystem;

import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;

/**
 * شاشة فيها: اختيار أول (عضو / عميل / مورّد) + اختيار كتاب + (كمية وسعر اختياريين) + زر إجراء،
 * وتحتهم قايمة. بتستخدمها شاشات الاستعارة والحجوزات والبيع والشراء.
 */
public abstract class PickerListActivity extends AuthedActivity implements RowAdapter.Listener {

    private TextInputLayout tilMember, tilBook, tilQty, tilPrice;
    private MaterialAutoCompleteTextView ddMember, ddBook;
    private TextInputEditText etQty, etPrice;
    private TextView tvEmpty;
    private RowAdapter adapter;
    private Option selMember, selBook;

    protected abstract int titleRes();
    protected abstract int actionRes();
    protected abstract int bookHintRes();
    protected abstract int listHeaderRes();
    protected abstract int emptyRes();
    protected abstract int successRes();
    protected abstract List<Option> loadBookOptions();
    /** بترجع null لو نجح، أو مفتاح رسالة الخطأ (اسم string resource) */
    protected abstract String perform(Option first, Option book);
    protected abstract List<Row> loadRows();

    // ---- إعدادات اختيارية (الافتراضي: عضو + كتاب، زي الاستعارة) ----
    protected int firstHintRes() { return R.string.hint_member; }
    protected int pickFirstRes() { return R.string.pick_member; }
    protected List<Option> loadFirstOptions() { return Option.members(db); }
    protected boolean showQuantity() { return false; }
    protected boolean showPrice() { return false; }
    protected int priceHintRes() { return R.string.hint_unit_price; }
    /** 0 = من غير زر "جديد" تحت الاختيار الأول */
    protected int newFirstRes() { return 0; }
    protected void onNewFirst() { }
    protected void onBookPicked(Option book) { }

    @Override protected int layoutId() { return R.layout.activity_picker_list; }
    @Override protected int rootId() { return R.id.picker_root; }

    @Override
    protected void onReady() {
        ((TextView) findViewById(R.id.tv_screen_title)).setText(titleRes());
        ((TextView) findViewById(R.id.tv_list_header)).setText(listHeaderRes());
        tilMember = findViewById(R.id.til_member);
        tilMember.setHint(getString(firstHintRes()));
        tilBook = findViewById(R.id.til_book);
        tilBook.setHint(getString(bookHintRes()));
        ddMember = findViewById(R.id.dd_member);
        ddBook = findViewById(R.id.dd_book);
        tvEmpty = findViewById(R.id.tv_empty);

        tilQty = findViewById(R.id.til_qty);
        tilPrice = findViewById(R.id.til_price);
        etQty = findViewById(R.id.et_qty);
        etPrice = findViewById(R.id.et_price);
        findViewById(R.id.row_extra).setVisibility(
                showQuantity() || showPrice() ? View.VISIBLE : View.GONE);
        tilQty.setVisibility(showQuantity() ? View.VISIBLE : View.GONE);
        tilPrice.setVisibility(showPrice() ? View.VISIBLE : View.GONE);
        if (showPrice()) tilPrice.setHint(getString(priceHintRes()));
        etQty.setText("1");

        MaterialButton btnNew = findViewById(R.id.btn_new_first);
        if (newFirstRes() != 0) {
            btnNew.setVisibility(View.VISIBLE);
            btnNew.setText(newFirstRes());
            btnNew.setOnClickListener(v -> onNewFirst());
        }

        MaterialButton btn = findViewById(R.id.btn_primary);
        btn.setText(actionRes());
        btn.setOnClickListener(v -> submit());

        ddMember.setOnItemClickListener((p, v, pos, id) -> selMember = (Option) p.getItemAtPosition(pos));
        ddBook.setOnItemClickListener((p, v, pos, id) -> {
            selBook = (Option) p.getItemAtPosition(pos);
            onBookPicked(selBook);
        });

        RecyclerView rv = findViewById(R.id.rv_list);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RowAdapter(this);
        rv.setAdapter(adapter);
    }

    @Override
    protected void refresh() {
        ddMember.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, loadFirstOptions()));
        ddBook.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, loadBookOptions()));

        List<Row> rows = loadRows();
        adapter.setRows(rows);
        tvEmpty.setText(emptyRes());
        tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /** الكمية المكتوبة (0 لو فاضية أو غلط) */
    protected int getQuantity() {
        try {
            return Integer.parseInt(text(etQty));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** السعر المكتوب (-1 لو فاضي أو غلط) */
    protected double getPrice() {
        try {
            return Double.parseDouble(text(etPrice).replace(',', '.'));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    protected void setPrice(double price) {
        if (price > 0) {
            etPrice.setText(price == Math.floor(price)
                    ? String.valueOf((long) price) : String.valueOf(price));
        } else {
            etPrice.setText("");
        }
    }

    private static String text(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private void submit() {
        tilMember.setError(null);
        tilBook.setError(null);

        boolean memberOk = selMember != null
                && selMember.label.equals(ddMember.getText().toString());
        boolean bookOk = selBook != null
                && selBook.label.equals(ddBook.getText().toString());
        if (!memberOk) tilMember.setError(getString(pickFirstRes()));
        if (!bookOk) tilBook.setError(getString(R.string.pick_book));
        if (!memberOk || !bookOk) return;

        String error = perform(selMember, selBook);
        if (error != null) {
            Toast.makeText(this, Errors.localize(this, error), Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, successRes(), Toast.LENGTH_SHORT).show();

        selMember = null;
        selBook = null;
        ddMember.setText("", false);
        ddBook.setText("", false);
        etQty.setText("1");
        etPrice.setText("");
        refresh();
    }

    @Override
    public void onRowClick(Row row) { }
}
