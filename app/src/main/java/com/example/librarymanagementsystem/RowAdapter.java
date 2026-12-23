package com.example.librarymanagementsystem;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.List;

/** Adapter عام للقوايم: كل صف فيه 3 أسطر وزرين اختياريين. */
public class RowAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface Listener {
        void onRowClick(Row row);
        /** which = 1 للزر الأول، 2 للزر التاني */
        void onAction(Row row, int which);
    }

    private final List<Row> rows = new ArrayList<>();
    private final Listener listener;

    public RowAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setRows(List<Row> newRows) {
        rows.clear();
        rows.addAll(newRows);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == Row.HEADER) {
            return new HeaderHolder(inf.inflate(R.layout.item_header, parent, false));
        }
        return new ItemHolder(inf.inflate(R.layout.item_row, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row r = rows.get(position);
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).text.setText(r.line1);
            return;
        }
        ItemHolder h = (ItemHolder) holder;
        bindLine(h.l1, r.line1);
        bindLine(h.l2, r.line2);
        bindLine(h.l3, r.line3);

        // السطر الثالث: بادج أحمر لو في تحذير (متأخر / غرامة)
        if (r.warn) {
            int pad = (int) (8 * h.l3.getResources().getDisplayMetrics().density);
            int padV = pad / 4;
            h.l3.setBackgroundResource(R.drawable.bg_badge_red);
            h.l3.setPadding(pad, padV, pad, padV);
            h.l3.setTextColor(android.graphics.Color.WHITE);
        } else {
            h.l3.setBackground(null);
            h.l3.setPadding(0, 0, 0, 0);
            h.l3.setTextColor(MaterialColors.getColor(h.l3,
                    com.google.android.material.R.attr.colorOnSurfaceVariant));
        }

        // الجزء اللي على الجنب: حرف العضو في دايرة، أو غلاف كتاب
        boolean member = "member".equals(r.tag);
        boolean none = "none".equals(r.tag);
        h.leading.setVisibility(none ? View.GONE : View.VISIBLE);
        h.cover.setVisibility(member ? View.GONE : View.VISIBLE);
        h.avatar.setVisibility(member ? View.VISIBLE : View.GONE);
        if (member && r.line1 != null && !r.line1.isEmpty()) {
            h.avatar.setText(r.line1.substring(0, 1).toUpperCase());
        }

        bindCover((ImageView) h.cover, r);

        bindButton(h.a1, r.action1, r, 1);
        bindButton(h.a2, r.action2, r, 2);
        h.actions.setVisibility(r.action1 == null && r.action2 == null ? View.GONE : View.VISIBLE);
        h.itemView.setOnClickListener(v -> listener.onRowClick(r));
    }

    /** في صفوف الاستعارة والحجز والبيع والشراء، السطر الأول هو اسم الكتاب. */
    private static void bindCover(ImageView cover, Row r) {
        int pad = Math.round(14 * cover.getResources().getDisplayMetrics().density);
        cover.setTag(null); // علشان صورة صف قديم متتحطش هنا
        cover.setPadding(pad, pad, pad, pad);
        cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
        cover.setImageResource(R.drawable.ic_book_cover);

        boolean book = "loan".equals(r.tag) || "reservation".equals(r.tag) || "history".equals(r.tag)
                || "sale".equals(r.tag) || "purchase".equals(r.tag);
        if (!book || r.line1 == null) return;

        android.database.Cursor c = DatabaseHelper.getInstance(cover.getContext()).getReadableDatabase()
                .rawQuery("SELECT a.name FROM book b JOIN book_author ba ON ba.book_id=b.book_id " +
                        "JOIN author a ON a.author_id=ba.author_id WHERE b.title=? LIMIT 1",
                        new String[]{r.line1});
        String author = c.moveToFirst() ? c.getString(0) : "";
        c.close();
        CoverLoader.load(cover, r.line1, author);
    }

    private static void bindLine(TextView tv, String text) {
        boolean has = text != null && !text.isEmpty();
        tv.setText(has ? text : "");
        tv.setVisibility(has ? View.VISIBLE : View.GONE);
    }

    private void bindButton(MaterialButton b, String text, Row r, int which) {
        if (text == null) {
            b.setVisibility(View.GONE);
            return;
        }
        b.setVisibility(View.VISIBLE);
        b.setText(text);
        b.setOnClickListener(v -> listener.onAction(r, which));
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class HeaderHolder extends RecyclerView.ViewHolder {
        final TextView text;
        HeaderHolder(@NonNull View v) {
            super(v);
            text = v.findViewById(R.id.tv_header);
        }
    }

    static class ItemHolder extends RecyclerView.ViewHolder {
        final TextView l1, l2, l3;
        final MaterialButton a1, a2;
        final View actions, leading, cover;
        final TextView avatar;
        ItemHolder(@NonNull View v) {
            super(v);
            l1 = v.findViewById(R.id.tv_line1);
            l2 = v.findViewById(R.id.tv_line2);
            l3 = v.findViewById(R.id.tv_line3);
            a1 = v.findViewById(R.id.btn_action1);
            a2 = v.findViewById(R.id.btn_action2);
            actions = v.findViewById(R.id.actions);
            leading = v.findViewById(R.id.leading);
            cover = v.findViewById(R.id.iv_cover);
            avatar = v.findViewById(R.id.tv_avatar);
        }
    }
}
