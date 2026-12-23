package com.example.librarymanagementsystem;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.List;

/** بيعرض الكتب في RecyclerView. الضغط على الكتاب بيفتح شاشة التعديل. */
public class BookAdapter extends RecyclerView.Adapter<BookAdapter.Holder> {

    public interface OnBookClick {
        void onClick(Book book);
    }

    private final List<Book> items = new ArrayList<>();
    private final OnBookClick listener;

    public BookAdapter(OnBookClick listener) {
        this.listener = listener;
    }

    public void setItems(List<Book> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_book, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Book b = items.get(position);
        h.title.setText(b.title);

        // نرجّع الأيقونة الافتراضية الأول، وبعدين نحمّل الغلاف
        int pad = Math.round(14 * h.itemView.getResources().getDisplayMetrics().density);
        h.cover.setPadding(pad, pad, pad, pad);
        h.cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
        h.cover.setImageResource(R.drawable.ic_book_cover);
        CoverLoader.load(h.cover, b.title, b.authors == null ? "" : b.authors);

        boolean hasAuthors = b.authors != null && !b.authors.isEmpty();
        h.authors.setText(hasAuthors ? b.authors
                : h.itemView.getContext().getString(R.string.no_authors));

        boolean hasIsbn = b.isbn != null && !b.isbn.isEmpty();
        h.isbn.setText(hasIsbn
                ? h.itemView.getContext().getString(R.string.isbn_label, b.isbn)
                : "");
        h.isbn.setVisibility(hasIsbn ? View.VISIBLE : View.GONE);

        boolean available = b.copiesAvailable > 0;
        h.copies.setText(available
                ? h.itemView.getContext().getString(R.string.copies_label, b.copiesAvailable, b.copiesTotal)
                : h.itemView.getContext().getString(R.string.not_available));
        int attr = available
                ? com.google.android.material.R.attr.colorPrimary
                : com.google.android.material.R.attr.colorError;
        h.copies.setTextColor(MaterialColors.getColor(h.copies, attr));

        h.itemView.setOnClickListener(v -> listener.onClick(b));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView title, authors, isbn, copies;

        final ImageView cover;

        Holder(@NonNull View itemView) {
            super(itemView);
            // صورة الكتاب هي أول عنصر في الصف جوه الكارت
            cover = (ImageView) ((ViewGroup) ((ViewGroup) itemView).getChildAt(0)).getChildAt(0);
            title = itemView.findViewById(R.id.tv_book_title);
            authors = itemView.findViewById(R.id.tv_book_authors);
            isbn = itemView.findViewById(R.id.tv_book_isbn);
            copies = itemView.findViewById(R.id.tv_book_copies);
        }
    }
}
