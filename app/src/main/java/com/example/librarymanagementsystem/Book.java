package com.example.librarymanagementsystem;

/** كتاب واحد في قايمة العرض (مطابق لجدول book + المؤلفين). */
public class Book {
    public final int id;
    public final String title;
    public final String isbn;
    public final String authors;
    public final int copiesAvailable;
    public final int copiesTotal;

    public Book(int id, String title, String isbn, String authors,
                int copiesAvailable, int copiesTotal) {
        this.id = id;
        this.title = title;
        this.isbn = isbn;
        this.authors = authors;
        this.copiesAvailable = copiesAvailable;
        this.copiesTotal = copiesTotal;
    }
}
