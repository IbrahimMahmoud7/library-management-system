package com.example.librarymanagementsystem;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "library.db";
    private static final int DB_VERSION = 4;

    private static final int MAX_ACTIVE_LOANS = 3;   // الحد الأقصى للاستعارات
    private static final int LOAN_DAYS = 14;         // مدة الاستعارة
    private static final double FINE_PER_DAY = 5.0;  // الغرامة لكل يوم تأخير

    private static DatabaseHelper instance;

    /** استخدموا النسخة دي في كل الشاشات: DatabaseHelper.getInstance(this) */
    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    public DatabaseHelper(Context context) {
        this(context, DB_NAME);
    }

    /** نسخة لاسم قاعدة بيانات مختلف (بتستخدمها الاختبارات الآلية عشان متلمسش البيانات الحقيقية) */
    public DatabaseHelper(Context context, String dbName) {
        super(context, dbName, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    // =====================================================
    //                      الجداول (ERD)
    // =====================================================
    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE category (" +
                "category_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL UNIQUE)");

        db.execSQL("CREATE TABLE author (" +
                "author_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL, " +
                "bio TEXT)");

        db.execSQL("CREATE TABLE book (" +
                "book_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "isbn TEXT UNIQUE, " +
                "title TEXT NOT NULL, " +
                "publish_year INTEGER, " +
                "copies_total INTEGER NOT NULL DEFAULT 1, " +
                "copies_available INTEGER NOT NULL DEFAULT 1, " +
                "price REAL NOT NULL DEFAULT 0, " +
                "category_id INTEGER, " +
                "FOREIGN KEY (category_id) REFERENCES category(category_id))");

        db.execSQL("CREATE TABLE book_author (" +
                "book_id INTEGER NOT NULL, " +
                "author_id INTEGER NOT NULL, " +
                "PRIMARY KEY (book_id, author_id), " +
                "FOREIGN KEY (book_id) REFERENCES book(book_id) ON DELETE CASCADE, " +
                "FOREIGN KEY (author_id) REFERENCES author(author_id) ON DELETE CASCADE)");

        db.execSQL("CREATE TABLE member (" +
                "member_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL, " +
                "email TEXT, " +
                "phone TEXT, " +
                "password_hash TEXT, " +
                "join_date TEXT)");

        db.execSQL("CREATE TABLE librarian (" +
                "librarian_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL, " +
                "username TEXT NOT NULL UNIQUE, " +
                "password_hash TEXT NOT NULL, " +
                "role TEXT NOT NULL DEFAULT 'librarian')"); // librarian أو admin

        db.execSQL("CREATE TABLE loan (" +
                "loan_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "member_id INTEGER NOT NULL, " +
                "book_id INTEGER NOT NULL, " +
                "librarian_id INTEGER NOT NULL, " +
                "loan_date TEXT NOT NULL, " +
                "due_date TEXT NOT NULL, " +
                "return_date TEXT, " +
                "status TEXT NOT NULL DEFAULT 'active', " + // active / returned
                "FOREIGN KEY (member_id) REFERENCES member(member_id), " +
                "FOREIGN KEY (book_id) REFERENCES book(book_id), " +
                "FOREIGN KEY (librarian_id) REFERENCES librarian(librarian_id))");

        db.execSQL("CREATE TABLE reservation (" +
                "reservation_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "member_id INTEGER NOT NULL, " +
                "book_id INTEGER NOT NULL, " +
                "reserved_at TEXT NOT NULL, " +
                "status TEXT NOT NULL DEFAULT 'pending', " + // pending / cancelled / fulfilled
                "FOREIGN KEY (member_id) REFERENCES member(member_id), " +
                "FOREIGN KEY (book_id) REFERENCES book(book_id))");

        db.execSQL("CREATE TABLE fine (" +
                "fine_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "loan_id INTEGER NOT NULL UNIQUE, " +
                "amount REAL NOT NULL, " +
                "is_paid INTEGER NOT NULL DEFAULT 0, " +
                "FOREIGN KEY (loan_id) REFERENCES loan(loan_id))");

        createSalesTables(db);

        // مستخدم admin مبدئي للتجربة (غيّروا الباسورد بعدين)
        ContentValues admin = new ContentValues();
        admin.put("name", "Admin");
        admin.put("username", "admin");
        admin.put("password_hash", hash("admin123"));
        admin.put("role", "admin");
        db.insert("librarian", null, admin);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        // ترقية بدون مسح البيانات
        if (oldV < 2) {
            db.execSQL("ALTER TABLE book ADD COLUMN price REAL NOT NULL DEFAULT 0");
            createSalesTables(db);
        }
        if (oldV < 3) {
            if (!hasColumn(db, "member", "password_hash")) {
                db.execSQL("ALTER TABLE member ADD COLUMN password_hash TEXT");
            }
            // Existing members receive a one-time starter password equal to their member ID.
            Cursor members = db.rawQuery("SELECT member_id FROM member WHERE password_hash IS NULL OR password_hash=''", null);
            while (members.moveToNext()) {
                int id = members.getInt(0);
                ContentValues values = new ContentValues();
                values.put("password_hash", hash(String.valueOf(id)));
                db.update("member", values, "member_id=?", new String[]{String.valueOf(id)});
            }
            members.close();
        }
        if (oldV < 4) {
            // Defensive repair for databases created by an earlier development build.
            if (!hasColumn(db, "member", "password_hash")) {
                db.execSQL("ALTER TABLE member ADD COLUMN password_hash TEXT");
            }
            if (!hasColumn(db, "member", "join_date")) {
                db.execSQL("ALTER TABLE member ADD COLUMN join_date TEXT");
            }
            Cursor members = db.rawQuery("SELECT member_id FROM member WHERE password_hash IS NULL OR password_hash=''", null);
            while (members.moveToNext()) {
                int id = members.getInt(0);
                ContentValues values = new ContentValues();
                values.put("password_hash", hash(String.valueOf(id)));
                db.update("member", values, "member_id=?", new String[]{String.valueOf(id)});
            }
            members.close();
        }
    }

    // =====================================================
    //                    أدوات مساعدة
    // =====================================================
    private boolean hasColumn(SQLiteDatabase db, String table, String column) {
        Cursor c = db.rawQuery("PRAGMA table_info(" + table + ")", null);
        try {
            int nameIndex = c.getColumnIndex("name");
            while (c.moveToNext()) {
                if (nameIndex >= 0 && column.equalsIgnoreCase(c.getString(nameIndex))) return true;
            }
            return false;
        } finally { c.close(); }
    }

    public static String hash(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    private String today(int plusDays) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, plusDays);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
    }

    private int count(String sql, String[] args) {
        Cursor c = getReadableDatabase().rawQuery(sql, args);
        c.moveToFirst();
        int n = c.getInt(0);
        c.close();
        return n;
    }

    // =====================================================
    //          مساعدات للشاشات (Helpers for screens)
    // =====================================================
    // =====================================================
    //          البيع والشراء (Sales & Purchases)
    // =====================================================
    private void createSalesTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE supplier (" +
                "supplier_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL UNIQUE, " +
                "phone TEXT)");

        db.execSQL("CREATE TABLE sale (" +
                "sale_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "member_id INTEGER, " +                    // NULL = عميل عادي (مش عضو)
                "book_id INTEGER NOT NULL, " +
                "librarian_id INTEGER NOT NULL, " +
                "quantity INTEGER NOT NULL, " +
                "unit_price REAL NOT NULL, " +
                "sale_date TEXT NOT NULL, " +
                "FOREIGN KEY (member_id) REFERENCES member(member_id), " +
                "FOREIGN KEY (book_id) REFERENCES book(book_id), " +
                "FOREIGN KEY (librarian_id) REFERENCES librarian(librarian_id))");

        db.execSQL("CREATE TABLE purchase (" +
                "purchase_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "supplier_id INTEGER NOT NULL, " +
                "book_id INTEGER NOT NULL, " +
                "librarian_id INTEGER NOT NULL, " +
                "quantity INTEGER NOT NULL, " +
                "unit_cost REAL NOT NULL, " +
                "purchase_date TEXT NOT NULL, " +
                "FOREIGN KEY (supplier_id) REFERENCES supplier(supplier_id), " +
                "FOREIGN KEY (book_id) REFERENCES book(book_id), " +
                "FOREIGN KEY (librarian_id) REFERENCES librarian(librarian_id))");
    }

    private double scalarDouble(String sql) {
        Cursor c = getReadableDatabase().rawQuery(sql, null);
        double v = c.moveToFirst() ? c.getDouble(0) : 0;
        c.close();
        return v;
    }

    // ---------- الموردين ----------
    /** بترجع -1 لو المورد موجود بنفس الاسم */
    public long addSupplier(String name, String phone) {
        ContentValues v = new ContentValues();
        v.put("name", name.trim());
        if (phone == null || phone.trim().isEmpty()) v.putNull("phone"); else v.put("phone", phone.trim());
        return getWritableDatabase().insert("supplier", null, v);
    }

    /** الأعمدة: supplier_id, name, phone */
    public Cursor getAllSuppliers() {
        return getReadableDatabase().rawQuery(
                "SELECT supplier_id, name, phone FROM supplier ORDER BY name", null);
    }

    // ---------- سعر الكتاب ----------
    public void setBookPrice(long bookId, double price) {
        ContentValues v = new ContentValues();
        v.put("price", price);
        getWritableDatabase().update("book", v, "book_id=?", new String[]{String.valueOf(bookId)});
    }

    public double getBookPrice(int bookId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT price FROM book WHERE book_id=?", new String[]{String.valueOf(bookId)});
        double p = c.moveToFirst() ? c.getDouble(0) : 0;
        c.close();
        return p;
    }

    // ---------- البيع ----------
    /**
     * بيع نسخ من كتاب. memberId = 0 يعني عميل عادي.
     * بترجع null لو نجح، أو مفتاح رسالة الخطأ.
     * البيع بيقلّل عدد النسخ الكلي والمتاح، ومبيلمسش النسخ المحجوزة أو المستعارة.
     */
    public String sellBook(int memberId, int bookId, int quantity, double unitPrice, int librarianId) {
        if (quantity < 1) return "err_qty_invalid";
        if (unitPrice < 0) return "err_price_invalid";
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            int available = count("SELECT copies_available FROM book WHERE book_id=?",
                    new String[]{String.valueOf(bookId)});
            int reserved = count("SELECT COUNT(*) FROM reservation WHERE book_id=? AND status='pending'",
                    new String[]{String.valueOf(bookId)});
            if (available - reserved < quantity) return "err_sale_stock";

            ContentValues v = new ContentValues();
            if (memberId > 0) v.put("member_id", memberId); else v.putNull("member_id");
            v.put("book_id", bookId);
            v.put("librarian_id", librarianId);
            v.put("quantity", quantity);
            v.put("unit_price", unitPrice);
            v.put("sale_date", today(0));
            if (db.insert("sale", null, v) == -1) return "err_sale_failed";

            db.execSQL("UPDATE book SET copies_total = copies_total - ?, " +
                    "copies_available = copies_available - ? WHERE book_id=?",
                    new Object[]{quantity, quantity, bookId});
            db.setTransactionSuccessful();
            return null;
        } finally {
            db.endTransaction();
        }
    }

    /** الأعمدة: sale_id, title, customer, quantity, unit_price, sale_date (customer فاضي = عميل عادي) */
    public Cursor getRecentSales(int limit) {
        return getReadableDatabase().rawQuery(
                "SELECT s.sale_id, b.title, COALESCE(m.name, '') AS customer, " +
                        "s.quantity, s.unit_price, s.sale_date " +
                        "FROM sale s JOIN book b ON s.book_id = b.book_id " +
                        "LEFT JOIN member m ON s.member_id = m.member_id " +
                        "ORDER BY s.sale_id DESC LIMIT ?", new String[]{String.valueOf(limit)});
    }

    public double getTotalSales() {
        return scalarDouble("SELECT COALESCE(SUM(quantity * unit_price), 0) FROM sale");
    }

    // ---------- الشراء ----------
    /** شراء نسخ من مورد: بيزوّد عدد النسخ الكلي والمتاح. بترجع null لو نجح أو مفتاح الخطأ. */
    public String buyBook(int supplierId, int bookId, int quantity, double unitCost, int librarianId) {
        if (quantity < 1) return "err_qty_invalid";
        if (unitCost < 0) return "err_price_invalid";
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put("supplier_id", supplierId);
            v.put("book_id", bookId);
            v.put("librarian_id", librarianId);
            v.put("quantity", quantity);
            v.put("unit_cost", unitCost);
            v.put("purchase_date", today(0));
            if (db.insert("purchase", null, v) == -1) return "err_purchase_failed";

            db.execSQL("UPDATE book SET copies_total = copies_total + ?, " +
                    "copies_available = copies_available + ? WHERE book_id=?",
                    new Object[]{quantity, quantity, bookId});
            db.setTransactionSuccessful();
            return null;
        } finally {
            db.endTransaction();
        }
    }

    /** الأعمدة: purchase_id, title, supplier_name, quantity, unit_cost, purchase_date */
    public Cursor getRecentPurchases(int limit) {
        return getReadableDatabase().rawQuery(
                "SELECT p.purchase_id, b.title, s.name AS supplier_name, " +
                        "p.quantity, p.unit_cost, p.purchase_date " +
                        "FROM purchase p JOIN book b ON p.book_id = b.book_id " +
                        "JOIN supplier s ON p.supplier_id = s.supplier_id " +
                        "ORDER BY p.purchase_id DESC LIMIT ?", new String[]{String.valueOf(limit)});
    }

    public double getTotalPurchases() {
        return scalarDouble("SELECT COALESCE(SUM(quantity * unit_cost), 0) FROM purchase");
    }

    /** أسعار وموردين تجريبيين للديمو (مبيغيّرش أي سعر اتحدد قبل كده) */
    public void seedPricesAndSuppliers() {
        Object[][] prices = {
                {"The Great Gatsby", 180}, {"1984", 150}, {"Animal Farm", 120}, {"Palace Walk", 200},
                {"Children of Gebelawi", 170}, {"Clean Code", 450}, {"The Pragmatic Programmer", 420},
                {"Introduction to Algorithms", 900}, {"Cosmos", 260}, {"A Brief History of Time", 240},
                {"Sapiens", 300}, {"Atomic Habits", 280}, {"The Alchemist", 150},
                {"Design Patterns", 500}, {"عمارة يعقوبيان", 160}, {"الأيام", 110},
        };
        SQLiteDatabase db = getWritableDatabase();
        for (Object[] p : prices) {
            db.execSQL("UPDATE book SET price = ? WHERE title = ? AND price = 0",
                    new Object[]{((Integer) p[1]).doubleValue(), p[0]});
        }
        addSupplier("Nile Books Distribution", "0225550101");
        addSupplier("Delta Publishing Co.", "0225550102");
    }

    // =====================================================
    //            بيانات تجريبية (للديمو)
    // =====================================================
    private int categoryIdByName(String name) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT category_id FROM category WHERE name=?", new String[]{name});
        int id = c.moveToFirst() ? c.getInt(0) : -1;
        c.close();
        if (id == -1) id = (int) addCategory(name);
        return id;
    }

    private static final Object[][] EXTRA_BOOKS = {
            // isbn, title, year, copies, category, authors
            {null, "The Alchemist", 1988, 3, "Fiction", "Paulo Coelho"},
            {null, "Design Patterns", 1994, 2, "Programming",
                    "Erich Gamma, Richard Helm, Ralph Johnson, John Vlissides"},
            {null, "عمارة يعقوبيان", 2002, 2, "Fiction", "علاء الأسواني"},
            {null, "الأيام", 1929, 2, "Biography", "طه حسين"},
    };

    private boolean bookTitleExists(String title) {
        return count("SELECT COUNT(*) FROM book WHERE title=?", new String[]{title}) > 0;
    }

    /** بيضيف الكتب اللي مش موجودة (بالعنوان) بس، فتنفع تتنادى أكتر من مرة من غير تكرار. */
    private void addSampleBooks(Object[][] books) {
        for (Object[] b : books) {
            if (bookTitleExists((String) b[1])) continue;
            long id = addBook((String) b[0], (String) b[1], (Integer) b[2], (Integer) b[3],
                    categoryIdByName((String) b[4]));
            if (id != -1) setBookAuthors(id, (String) b[5]);
        }
    }

    /** 4 كتب إضافية (2 إنجليزي و2 عربي) للديمو. */
    public void seedExtraBooks() {
        addSampleBooks(EXTRA_BOOKS);
    }

    /** بيضيف كتب وأعضاء تجريبية. بيتنادى مرة واحدة بس من الشاشة الرئيسية لو القاعدة فاضية. */
    public void seedSampleData() {
        Object[][] books = {
                // isbn, title, year, copies, category, authors
                {"9780743273565", "The Great Gatsby", 1925, 3, "Fiction", "F. Scott Fitzgerald"},
                {"9780451524935", "1984", 1949, 2, "Fiction", "George Orwell"},
                {null, "Animal Farm", 1945, 2, "Fiction", "George Orwell"},
                {"9780385264662", "Palace Walk", 1956, 3, "Fiction", "Naguib Mahfouz"},
                {null, "Children of Gebelawi", 1959, 1, "Fiction", "Naguib Mahfouz"},
                {"9780132350884", "Clean Code", 2008, 2, "Programming", "Robert C. Martin"},
                {null, "The Pragmatic Programmer", 1999, 2, "Programming", "Andrew Hunt, David Thomas"},
                {null, "Introduction to Algorithms", 2009, 1, "Programming", "Thomas H. Cormen"},
                {"9780345539434", "Cosmos", 1980, 2, "Science", "Carl Sagan"},
                {null, "A Brief History of Time", 1988, 2, "Science", "Stephen Hawking"},
                {null, "Sapiens", 2011, 3, "History", "Yuval Noah Harari"},
                {null, "Atomic Habits", 2018, 2, "Self-help", "James Clear"},
        };
        for (Object[] b : books) {
            long id = addBook((String) b[0], (String) b[1], (Integer) b[2], (Integer) b[3],
                    categoryIdByName((String) b[4]));
            if (id != -1) setBookAuthors(id, (String) b[5]);
        }
        seedExtraBooks();
        addMember("Ahmed Sayed", "ahmed@email.com", "01000000001");
        addMember("Ibrahim El Sayed", "ibrahim@email.com", "01000000002");
        addMember("Sara Ali", "sara@email.com", "01000000003");
    }

    public String todayString() { return today(0); }

    public double getFinePerDay() { return FINE_PER_DAY; }

    /** بيانات عضو واحد. الأعمدة: name, email, phone */
    public Cursor getMember(int memberId) {
        return getReadableDatabase().rawQuery(
                "SELECT name, email, phone FROM member WHERE member_id=?",
                new String[]{String.valueOf(memberId)});
    }

    private boolean hasActiveLoan(int memberId, int bookId) {
        return count("SELECT COUNT(*) FROM loan WHERE member_id=? AND book_id=? AND return_date IS NULL",
                new String[]{String.valueOf(memberId), String.valueOf(bookId)}) > 0;
    }

    /** حجز بعد التحقق من القواعد. بترجع null لو نجح، أو مفتاح رسالة الخطأ (اسم string resource) زي err_no_copies */
    public String reserveBookChecked(int memberId, int bookId) {
        if (count("SELECT copies_available FROM book WHERE book_id=?",
                new String[]{String.valueOf(bookId)}) > 0) {
            return "err_book_available";
        }
        if (count("SELECT COUNT(*) FROM reservation WHERE member_id=? AND book_id=? AND status='pending'",
                new String[]{String.valueOf(memberId), String.valueOf(bookId)}) > 0) {
            return "err_already_reserved";
        }
        if (hasActiveLoan(memberId, bookId)) {
            return "err_has_active_loan";
        }
        return reserveBook(memberId, bookId) == -1 ? "err_reserve_failed" : null;
    }

    // =====================================================
    //                   Login (librarian)
    // =====================================================
    /** بترجع librarian_id لو صح، أو -1 لو غلط */
    public int login(String username, String password) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT librarian_id FROM librarian WHERE username=? AND password_hash=?",
                new String[]{username, hash(password)});
        int id = c.moveToFirst() ? c.getInt(0) : -1;
        c.close();
        return id;
    }

    /** "admin" أو "librarian" */
    public String getRole(int librarianId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT role FROM librarian WHERE librarian_id=?",
                new String[]{String.valueOf(librarianId)});
        String role = c.moveToFirst() ? c.getString(0) : null;
        c.close();
        return role;
    }

    public String getLibrarianName(int librarianId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT name FROM librarian WHERE librarian_id=?",
                new String[]{String.valueOf(librarianId)});
        String name = c.moveToFirst() ? c.getString(0) : "";
        c.close();
        return name;
    }

    public long addLibrarian(String name, String username, String password, String role) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("username", username);
        v.put("password_hash", hash(password));
        v.put("role", role);
        return getWritableDatabase().insert("librarian", null, v);
    }

    // =====================================================
    //          1) إدارة الكتب (Book Catalog)
    // =====================================================
    public long addCategory(String name) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        return getWritableDatabase().insert("category", null, v);
    }

    public Cursor getAllCategories() {
        return getReadableDatabase().rawQuery("SELECT * FROM category ORDER BY name", null);
    }

    public long addAuthor(String name, String bio) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("bio", bio);
        return getWritableDatabase().insert("author", null, v);
    }

    public Cursor getAllAuthors() {
        return getReadableDatabase().rawQuery("SELECT * FROM author ORDER BY name", null);
    }

    /** بترجع book_id الجديد (أو -1 لو فشلت). بعدها استخدم linkBookAuthor لربط المؤلفين */
    public long addBook(String isbn, String title, int publishYear, int copies, int categoryId) {
        ContentValues v = new ContentValues();
        if (isbn == null || isbn.trim().isEmpty()) v.putNull("isbn"); else v.put("isbn", isbn.trim());
        v.put("title", title);
        if (publishYear > 0) v.put("publish_year", publishYear); else v.putNull("publish_year");
        v.put("copies_total", copies);
        v.put("copies_available", copies);
        if (categoryId > 0) v.put("category_id", categoryId); else v.putNull("category_id");
        return getWritableDatabase().insert("book", null, v);
    }

    public void linkBookAuthor(long bookId, long authorId) {
        ContentValues v = new ContentValues();
        v.put("book_id", bookId);
        v.put("author_id", authorId);
        getWritableDatabase().insertWithOnConflict("book_author", null, v,
                SQLiteDatabase.CONFLICT_IGNORE);
    }

    /** بحث بالعنوان أو الـ ISBN أو اسم المؤلف. الأعمدة: book_id, title, isbn, copies_available, authors, copies_total */
    public Cursor searchBooks(String query) {
        String like = "%" + query + "%";
        return getReadableDatabase().rawQuery(
                "SELECT b.book_id, b.title, b.isbn, b.copies_available, " +
                        "GROUP_CONCAT(a.name, ', ') AS authors, b.copies_total " +
                        "FROM book b " +
                        "LEFT JOIN book_author ba ON b.book_id = ba.book_id " +
                        "LEFT JOIN author a ON ba.author_id = a.author_id " +
                        "WHERE b.title LIKE ? OR b.isbn LIKE ? OR a.name LIKE ? " +
                        "GROUP BY b.book_id ORDER BY b.title",
                new String[]{like, like, like});
    }

    public Cursor getAllBooks() {
        return searchBooks("");
    }

    /** بترجع -1 لو العدد الكلي أقل من النسخ المستعارة حالياً، و-2 لو الـ ISBN مكرر */
    public int updateBook(int bookId, String isbn, String title, int publishYear,
                          int copiesTotal, int categoryId) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery("SELECT copies_total, copies_available FROM book WHERE book_id=?",
                new String[]{String.valueOf(bookId)});
        if (!c.moveToFirst()) { c.close(); return 0; }
        int borrowed = c.getInt(0) - c.getInt(1);
        c.close();
        if (copiesTotal < borrowed) return -1;

        ContentValues v = new ContentValues();
        if (isbn == null || isbn.trim().isEmpty()) v.putNull("isbn"); else v.put("isbn", isbn.trim());
        v.put("title", title);
        if (publishYear > 0) v.put("publish_year", publishYear); else v.putNull("publish_year");
        v.put("copies_total", copiesTotal);
        v.put("copies_available", copiesTotal - borrowed);
        if (categoryId > 0) v.put("category_id", categoryId); else v.putNull("category_id");
        try {
            return db.update("book", v, "book_id=?", new String[]{String.valueOf(bookId)});
        } catch (SQLiteConstraintException e) {
            return -2; // الـ ISBN مكرر
        }
    }

    /** بيانات كتاب واحد. الأعمدة: isbn, title, publish_year, copies_total, category_id */
    public Cursor getBook(int bookId) {
        return getReadableDatabase().rawQuery(
                "SELECT isbn, title, publish_year, copies_total, category_id " +
                        "FROM book WHERE book_id=?",
                new String[]{String.valueOf(bookId)});
    }

    /** أسماء مؤلفي الكتاب مفصولة بفاصلة (للعرض في شاشة التعديل) */
    public String getBookAuthorsText(int bookId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT GROUP_CONCAT(a.name, ', ') FROM book_author ba " +
                        "JOIN author a ON a.author_id = ba.author_id WHERE ba.book_id=?",
                new String[]{String.valueOf(bookId)});
        String s = c.moveToFirst() && c.getString(0) != null ? c.getString(0) : "";
        c.close();
        return s;
    }

    /** بيستبدل مؤلفي الكتاب بالأسماء المكتوبة (فاصلة عادية أو عربية). المؤلف الجديد بيتضاف لوحده. */
    public void setBookAuthors(long bookId, String names) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("book_author", "book_id=?", new String[]{String.valueOf(bookId)});
            if (names != null) {
                for (String raw : names.split("[,،\n]")) {
                    String name = raw.trim();
                    if (name.isEmpty()) continue;
                    long authorId = -1;
                    Cursor c = db.rawQuery(
                            "SELECT author_id FROM author WHERE name=? COLLATE NOCASE",
                            new String[]{name});
                    if (c.moveToFirst()) authorId = c.getLong(0);
                    c.close();
                    if (authorId == -1) authorId = addAuthor(name, "");
                    if (authorId != -1) linkBookAuthor(bookId, authorId);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** بترجع false لو الكتاب عليه استعارات أو حجوزات (FK) */
    public boolean deleteBook(int bookId) {
        try {
            return getWritableDatabase().delete("book", "book_id=?",
                    new String[]{String.valueOf(bookId)}) > 0;
        } catch (SQLiteConstraintException e) {
            return false;
        }
    }

    // =====================================================
    //          2) إدارة الأعضاء (Member Management)
    // =====================================================

    /** Authenticate a member by member ID and password. */
    public int loginMember(int memberId, String password) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT member_id FROM member WHERE member_id=? AND password_hash=?",
                new String[]{String.valueOf(memberId), hash(password)});
        int id = c.moveToFirst() ? c.getInt(0) : -1;
        c.close();
        return id;
    }

    public String getMemberName(int memberId) {
        Cursor c = getReadableDatabase().rawQuery("SELECT name FROM member WHERE member_id=?",
                new String[]{String.valueOf(memberId)});
        String name = c.moveToFirst() ? c.getString(0) : "";
        c.close();
        return name;
    }

    /** بيكمّل الكتب لحد 12 كتاب من غير تكرار، وبيحط أسعار للي ملوش سعر. */
    public void ensureTwelveBooks() {
        Object[][] books = {
                // isbn, title, year, copies, category, authors, price
                {null, "Clean Code", 2008, 2, "Programming", "Robert C. Martin", 450},
                {null, "Design Patterns", 1994, 2, "Programming", "Erich Gamma, Richard Helm, Ralph Johnson, John Vlissides", 500},
                {null, "The Alchemist", 1988, 3, "Fiction", "Paulo Coelho", 150},
                {null, "عمارة يعقوبيان", 2002, 2, "Fiction", "علاء الأسواني", 160},
                {null, "الأيام", 1929, 2, "Biography", "طه حسين", 110},
                {null, "1984", 1949, 3, "Fiction", "George Orwell", 150},
                {null, "Animal Farm", 1945, 3, "Fiction", "George Orwell", 120},
                {null, "Palace Walk", 1956, 3, "Fiction", "Naguib Mahfouz", 200},
                {null, "Atomic Habits", 2018, 3, "Self-help", "James Clear", 280},
                {null, "Sapiens", 2011, 3, "History", "Yuval Noah Harari", 300},
                {null, "Cosmos", 1980, 2, "Science", "Carl Sagan", 260},
                {null, "A Brief History of Time", 1988, 2, "Science", "Stephen Hawking", 240},
        };
        for (Object[] b : books) {
            if (getTotalTitles() < 12) addSampleBooks(new Object[][]{b});
            getWritableDatabase().execSQL("UPDATE book SET price=? WHERE title=? AND price=0",
                    new Object[]{b[6], b[1]});
        }
    }

    /** book_id, title, authors, copies_available, price */
    public Cursor getMemberCatalog() {
        return getReadableDatabase().rawQuery(
                "SELECT b.book_id, b.title, COALESCE((SELECT GROUP_CONCAT(a.name, ', ') FROM book_author ba " +
                "JOIN author a ON a.author_id=ba.author_id WHERE ba.book_id=b.book_id), ''), " +
                "b.copies_available, b.price FROM book b ORDER BY b.title", null);
    }

    /** شراء العضو لنسخة واحدة. البيع بيتسجل على أول حساب أمين مكتبة لأن الجدول بيتطلبه. */
    public String buyBookAsMember(int memberId, int bookId) {
        double price = getBookPrice(bookId);
        if (price <= 0) return "err_price_invalid";
        int librarianId = count("SELECT COALESCE(MIN(librarian_id), 0) FROM librarian", null);
        return sellBook(memberId, bookId, 1, price, librarianId);
    }

    public Cursor getMemberDashboardBooks() {
        return getReadableDatabase().rawQuery(
                "SELECT b.title, b.copies_available, b.copies_total, " +
                "COALESCE((SELECT GROUP_CONCAT(a.name, ', ') FROM book_author ba JOIN author a ON a.author_id=ba.author_id WHERE ba.book_id=b.book_id), '') AS authors " +
                "FROM book b ORDER BY b.title", null);
    }

    public Cursor getMemberActiveLoans(int memberId) {
        return getReadableDatabase().rawQuery(
                "SELECT b.title, l.loan_date, l.due_date FROM loan l JOIN book b ON b.book_id=l.book_id " +
                "WHERE l.member_id=? AND l.return_date IS NULL ORDER BY l.due_date",
                new String[]{String.valueOf(memberId)});
    }

    public Cursor getMemberReservations(int memberId) {
        return getReadableDatabase().rawQuery(
                "SELECT b.title, r.reserved_at, r.status FROM reservation r JOIN book b ON b.book_id=r.book_id " +
                "WHERE r.member_id=? ORDER BY r.reserved_at DESC",
                new String[]{String.valueOf(memberId)});
    }

    /** Books shown in the member catalog: book_id, title, copies_available, price. */
    public Cursor getMemberReservableBooks() {
        return getReadableDatabase().rawQuery(
                "SELECT book_id, title, copies_available, price FROM book ORDER BY title", null);
    }

    /** Member purchase history: title, quantity, sale_date, unit_price. */
    public Cursor getMemberPurchases(int memberId) {
        return getReadableDatabase().rawQuery(
                "SELECT b.title, s.quantity, s.sale_date, s.unit_price " +
                "FROM sale s JOIN book b ON b.book_id=s.book_id " +
                "WHERE s.member_id=? ORDER BY s.sale_date DESC, s.sale_id DESC",
                new String[]{String.valueOf(memberId)});
    }

    /** Lets a member request a reservation from the catalog; librarian fulfills it later. */
    public String reserveBookForMember(int memberId, int bookId) {
        if (count("SELECT COUNT(*) FROM member WHERE member_id=?",
                new String[]{String.valueOf(memberId)}) == 0) return "err_member_missing";
        if (count("SELECT COUNT(*) FROM book WHERE book_id=?",
                new String[]{String.valueOf(bookId)}) == 0) return "err_book_missing";
        if (count("SELECT COUNT(*) FROM reservation WHERE member_id=? AND book_id=? AND status='pending'",
                new String[]{String.valueOf(memberId), String.valueOf(bookId)}) > 0)
            return "err_already_reserved";
        if (hasActiveLoan(memberId, bookId)) return "err_has_active_loan";
        return reserveBook(memberId, bookId) == -1 ? "err_reserve_failed" : null;
    }

    /** Create a member account with a user-chosen password; returns generated member ID or -1. */
    public long registerMember(String name, String email, String phone, String password) {
        SQLiteDatabase database = getWritableDatabase();
        // Avoid creating confusing duplicate accounts with the same email or phone.
        Cursor duplicate = database.rawQuery(
                "SELECT member_id FROM member WHERE lower(email)=lower(?) OR phone=? LIMIT 1",
                new String[]{email == null ? "" : email.trim(), phone == null ? "" : phone.trim()});
        boolean exists = duplicate.moveToFirst();
        duplicate.close();
        if (exists) return -1;

        ContentValues v = new ContentValues();
        v.put("name", name.trim());
        v.put("email", email == null ? "" : email.trim());
        v.put("phone", phone == null ? "" : phone.trim());
        v.put("password_hash", hash(password));
        v.put("join_date", today(0));
        try {
            return database.insertOrThrow("member", null, v);
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    public long addMember(String name, String email, String phone) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("email", email);
        v.put("phone", phone);
        v.put("join_date", today(0));
        // The member ID is generated by SQLite; use it as the initial password.
        long id = getWritableDatabase().insert("member", null, v);
        if (id > 0) {
            ContentValues credentials = new ContentValues();
            credentials.put("password_hash", hash(String.valueOf(id)));
            getWritableDatabase().update("member", credentials, "member_id=?", new String[]{String.valueOf(id)});
        }
        return id;
    }

    public Cursor getAllMembers() {
        return getReadableDatabase().rawQuery("SELECT * FROM member ORDER BY name", null);
    }

    public Cursor searchMembers(String query) {
        String like = "%" + query + "%";
        return getReadableDatabase().rawQuery(
                "SELECT * FROM member WHERE name LIKE ? OR phone LIKE ? OR email LIKE ? ORDER BY name",
                new String[]{like, like, like});
    }

    public int updateMember(int memberId, String name, String email, String phone) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("email", email);
        v.put("phone", phone);
        return getWritableDatabase().update("member", v, "member_id=?",
                new String[]{String.valueOf(memberId)});
    }

    /** بترجع false لو العضو عنده استعارات أو حجوزات سابقة (FK) */
    public boolean deleteMember(int memberId) {
        try {
            return getWritableDatabase().delete("member", "member_id=?",
                    new String[]{String.valueOf(memberId)}) > 0;
        } catch (SQLiteConstraintException e) {
            return false;
        }
    }

    // =====================================================
    //        3) الاستعارة والإرجاع (Borrowing & Returns)
    // =====================================================
    /** بترجع null لو نجحت، أو رسالة السبب لو اترفضت */
    public String issueLoan(int memberId, int bookId, int librarianId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (count("SELECT COUNT(*) FROM book WHERE book_id=? AND copies_available>0",
                    new String[]{String.valueOf(bookId)}) == 0) {
                return "err_no_copies";
            }

            // الحجوزات المعلّقة لأعضاء تانيين لازم تاخد نسخها الأول
            int reservedForOthers = count(
                    "SELECT COUNT(*) FROM reservation " +
                            "WHERE book_id=? AND status='pending' AND member_id<>?",
                    new String[]{String.valueOf(bookId), String.valueOf(memberId)});
            int available = count("SELECT copies_available FROM book WHERE book_id=?",
                    new String[]{String.valueOf(bookId)});
            if (available <= reservedForOthers) {
                return "err_copies_reserved";
            }

            if (count("SELECT COUNT(*) FROM loan WHERE member_id=? AND return_date IS NULL",
                    new String[]{String.valueOf(memberId)}) >= MAX_ACTIVE_LOANS) {
                return "err_max_loans";
            }

            if (hasActiveLoan(memberId, bookId)) {
                return "err_already_borrowed";
            }

            ContentValues v = new ContentValues();
            v.put("member_id", memberId);
            v.put("book_id", bookId);
            v.put("librarian_id", librarianId);
            v.put("loan_date", today(0));
            v.put("due_date", today(LOAN_DAYS));
            v.put("status", "active");
            db.insert("loan", null, v);

            db.execSQL("UPDATE book SET copies_available = copies_available - 1 WHERE book_id=?",
                    new Object[]{bookId});

            db.setTransactionSuccessful();
            return null;
        } finally {
            db.endTransaction();
        }
    }

    /** بترجع مبلغ الغرامة (0 لو مفيش تأخير) */
    public double returnBook(int loanId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Cursor c = db.rawQuery(
                    "SELECT book_id, CAST(julianday(?) - julianday(due_date) AS INTEGER) " +
                            "FROM loan WHERE loan_id=? AND return_date IS NULL",
                    new String[]{today(0), String.valueOf(loanId)});
            if (!c.moveToFirst()) { c.close(); return 0; }
            int bookId = c.getInt(0);
            int daysLate = c.getInt(1);
            c.close();

            ContentValues v = new ContentValues();
            v.put("return_date", today(0));
            v.put("status", "returned");
            db.update("loan", v, "loan_id=?", new String[]{String.valueOf(loanId)});

            db.execSQL("UPDATE book SET copies_available = copies_available + 1 WHERE book_id=?",
                    new Object[]{bookId});

            double fine = 0;
            if (daysLate > 0) {
                fine = daysLate * FINE_PER_DAY;
                ContentValues f = new ContentValues();
                f.put("loan_id", loanId);
                f.put("amount", fine);
                f.put("is_paid", 0);
                db.insert("fine", null, f);
            }

            db.setTransactionSuccessful();
            return fine;
        } finally {
            db.endTransaction();
        }
    }

    /** الاستعارات الجارية (اللي لسه ماترجعتش) */
    public Cursor getActiveLoans() {
        return getReadableDatabase().rawQuery(
                "SELECT l.loan_id, b.title, m.name AS member_name, l.loan_date, l.due_date " +
                        "FROM loan l " +
                        "JOIN book b ON l.book_id = b.book_id " +
                        "JOIN member m ON l.member_id = m.member_id " +
                        "WHERE l.return_date IS NULL ORDER BY l.due_date", null);
    }

    /**
     * سجل كل الاستعارات (الجارية والمرجّعة) مع الغرامة لو موجودة. البحث بالكتاب أو العضو.
     * الأعمدة: loan_id, title, member_name, loan_date, due_date, return_date, fine_amount, fine_paid
     */
    public Cursor getLoanHistory(String query) {
        String q = "%" + (query == null ? "" : query.trim()) + "%";
        return getReadableDatabase().rawQuery(
                "SELECT l.loan_id, b.title, m.name AS member_name, l.loan_date, l.due_date, " +
                        "l.return_date, f.amount AS fine_amount, f.is_paid AS fine_paid " +
                        "FROM loan l " +
                        "JOIN book b ON l.book_id = b.book_id " +
                        "JOIN member m ON l.member_id = m.member_id " +
                        "LEFT JOIN fine f ON f.loan_id = l.loan_id " +
                        "WHERE b.title LIKE ? OR m.name LIKE ? " +
                        "ORDER BY l.loan_id DESC", new String[]{q, q});
    }

    // =====================================================
    //        4) إدارة الحجوزات (Reservation Management)
    // =====================================================
    public long reserveBook(int memberId, int bookId) {
        ContentValues v = new ContentValues();
        v.put("member_id", memberId);
        v.put("book_id", bookId);
        v.put("reserved_at", today(0));
        v.put("status", "pending");
        return getWritableDatabase().insert("reservation", null, v);
    }

    public Cursor getPendingReservations() {
        return getReadableDatabase().rawQuery(
                "SELECT r.reservation_id, b.title, m.name AS member_name, " +
                        "r.reserved_at, b.copies_available " +
                        "FROM reservation r " +
                        "JOIN book b ON r.book_id = b.book_id " +
                        "JOIN member m ON r.member_id = m.member_id " +
                        "WHERE r.status = 'pending' ORDER BY r.reserved_at", null);
    }

    public int cancelReservation(int reservationId) {
        return setReservationStatus(reservationId, "cancelled");
    }

    /** لما العضو يستلم الكتاب المحجوز: بنحول الحجز لاستعارة. بترجع null لو نجحت */
    public String fulfillReservation(int reservationId, int librarianId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT member_id, book_id FROM reservation " +
                        "WHERE reservation_id=? AND status='pending'",
                new String[]{String.valueOf(reservationId)});
        if (!c.moveToFirst()) { c.close(); return "err_reservation_missing"; }
        int memberId = c.getInt(0);
        int bookId = c.getInt(1);
        c.close();

        String error = issueLoan(memberId, bookId, librarianId);
        if (error == null) setReservationStatus(reservationId, "fulfilled");
        return error;
    }

    private int setReservationStatus(int reservationId, String status) {
        ContentValues v = new ContentValues();
        v.put("status", status);
        return getWritableDatabase().update("reservation", v, "reservation_id=?",
                new String[]{String.valueOf(reservationId)});
    }

    // =====================================================
    //        5) متابعة الكتب المتأخرة (Overdue Tracking)
    // =====================================================
    /** بتتحسب بالـ query: لسه ماترجعش وتاريخ الاستحقاق عدّى */
    public Cursor getOverdueLoans() {
        return getReadableDatabase().rawQuery(
                "SELECT l.loan_id, b.title, m.name AS member_name, m.phone, l.due_date, " +
                        "CAST(julianday(?) - julianday(l.due_date) AS INTEGER) AS days_late " +
                        "FROM loan l " +
                        "JOIN book b ON l.book_id = b.book_id " +
                        "JOIN member m ON l.member_id = m.member_id " +
                        "WHERE l.return_date IS NULL AND l.due_date < ? " +
                        "ORDER BY days_late DESC",
                new String[]{today(0), today(0)});
    }

    public Cursor getUnpaidFines() {
        return getReadableDatabase().rawQuery(
                "SELECT f.fine_id, f.amount, m.name AS member_name, b.title " +
                        "FROM fine f " +
                        "JOIN loan l ON f.loan_id = l.loan_id " +
                        "JOIN member m ON l.member_id = m.member_id " +
                        "JOIN book b ON l.book_id = b.book_id " +
                        "WHERE f.is_paid = 0", null);
    }

    public int markFinePaid(int fineId) {
        ContentValues v = new ContentValues();
        v.put("is_paid", 1);
        return getWritableDatabase().update("fine", v, "fine_id=?",
                new String[]{String.valueOf(fineId)});
    }

    // =====================================================
    //                 6) التقارير (Reports)
    // =====================================================
    public int getTotalCopies()      { return count("SELECT COALESCE(SUM(copies_total),0) FROM book", null); }
    public int getTotalTitles()      { return count("SELECT COUNT(*) FROM book", null); }
    public int getTotalMembers()     { return count("SELECT COUNT(*) FROM member", null); }
    public int getActiveLoansCount() { return count("SELECT COUNT(*) FROM loan WHERE return_date IS NULL", null); }

    public int getOverdueCount() {
        return count("SELECT COUNT(*) FROM loan WHERE return_date IS NULL AND due_date < ?",
                new String[]{today(0)});
    }

    public double getUnpaidFinesTotal() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(amount),0) FROM fine WHERE is_paid=0", null);
        c.moveToFirst();
        double total = c.getDouble(0);
        c.close();
        return total;
    }

    /** أكتر الكتب استعارة: title, times_borrowed */
    public Cursor getMostBorrowedBooks(int limit) {
        return getReadableDatabase().rawQuery(
                "SELECT b.title, COUNT(l.loan_id) AS times_borrowed " +
                        "FROM loan l JOIN book b ON l.book_id = b.book_id " +
                        "GROUP BY b.book_id ORDER BY times_borrowed DESC LIMIT ?",
                new String[]{String.valueOf(limit)});
    }

    /** أنشط الأعضاء: name, loans_count */
    public Cursor getMostActiveMembers(int limit) {
        return getReadableDatabase().rawQuery(
                "SELECT m.name, COUNT(l.loan_id) AS loans_count " +
                        "FROM loan l JOIN member m ON l.member_id = m.member_id " +
                        "GROUP BY m.member_id ORDER BY loans_count DESC LIMIT ?",
                new String[]{String.valueOf(limit)});
    }
}