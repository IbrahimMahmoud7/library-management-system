package com.example.librarymanagementsystem;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * اختبارات آلية لمنطق النظام (قاعدة البيانات والقواعد).
 * بتشتغل على قاعدة بيانات مؤقتة اسمها test_library.db، ومش بتلمس بيانات التطبيق الحقيقية.
 * التشغيل: كليك يمين على الكلاس ← Run 'LibraryDatabaseTest' (والـ Emulator شغال).
 */
@RunWith(AndroidJUnit4.class)
public class LibraryDatabaseTest {

    private static final String TEST_DB = "test_library.db";

    private Context context;
    private DatabaseHelper db;
    private int librarianId;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.deleteDatabase(TEST_DB);
        db = new DatabaseHelper(context, TEST_DB);
        librarianId = db.login("admin", "admin123");
    }

    @After
    public void tearDown() {
        db.close();
        context.deleteDatabase(TEST_DB);
    }

    // ---------- مساعدات ----------
    private int newMember(String name) {
        return (int) db.addMember(name, name + "@mail.com", "01000000000");
    }

    private int newBook(String isbn, String title, int copies) {
        return (int) db.addBook(isbn, title, 2020, copies, 0);
    }

    private int copiesAvailable(int bookId) {
        Cursor c = db.searchBooks("");
        int result = -1;
        int iId = c.getColumnIndexOrThrow("book_id");
        int iAvail = c.getColumnIndexOrThrow("copies_available");
        while (c.moveToNext()) {
            if (c.getInt(iId) == bookId) result = c.getInt(iAvail);
        }
        c.close();
        return result;
    }

    private int firstActiveLoanId() {
        Cursor c = db.getActiveLoans();
        int id = c.moveToFirst() ? c.getInt(c.getColumnIndexOrThrow("loan_id")) : -1;
        c.close();
        return id;
    }

    private void makeActiveLoansOverdue() {
        db.getWritableDatabase().execSQL(
                "UPDATE loan SET due_date='2020-01-01' WHERE return_date IS NULL");
    }

    private int rowCount(Cursor c) {
        int n = c.getCount();
        c.close();
        return n;
    }

    // ---------- تسجيل الدخول ----------
    @Test
    public void login_withCorrectCredentials_succeeds() {
        assertTrue(db.login("admin", "admin123") > 0);
        assertEquals("admin", db.getRole(librarianId));
    }

    @Test
    public void login_withWrongPassword_fails() {
        assertEquals(-1, db.login("admin", "wrong"));
    }

    // ---------- الكتب ----------
    @Test
    public void addBook_thenSearchByTitle_findsIt() {
        assertTrue(newBook("999", "Clean Code", 2) > 0);
        assertEquals(1, rowCount(db.searchBooks("Clean")));
        assertEquals(0, rowCount(db.searchBooks("Nothing")));
    }

    @Test
    public void addBook_withDuplicateIsbn_isRejected() {
        assertTrue(newBook("111", "Book A", 1) > 0);
        assertEquals(-1, (int) db.addBook("111", "Book B", 2020, 1, 0));
    }

    @Test
    public void updateBook_cannotReduceCopiesBelowBorrowed() {
        int member = newMember("Ahmed");
        int book = newBook("1", "Book", 2);
        assertNull(db.issueLoan(member, book, librarianId));
        assertNull(db.issueLoan(newMember("Sara"), book, librarianId));
        assertEquals(-1, db.updateBook(book, "1", "Book", 2020, 1, 0));
    }

    @Test
    public void deleteBook_withLoanHistory_isRejected() {
        int book = newBook("1", "Book", 1);
        assertNull(db.issueLoan(newMember("Ahmed"), book, librarianId));
        assertFalse(db.deleteBook(book));
    }

    // ---------- الاستعارة ----------
    @Test
    public void issueLoan_decreasesAvailableCopies() {
        int book = newBook("1", "Book", 2);
        assertNull(db.issueLoan(newMember("Ahmed"), book, librarianId));
        assertEquals(1, copiesAvailable(book));
        assertEquals(1, db.getActiveLoansCount());
    }

    @Test
    public void issueLoan_whenNoCopiesLeft_isRejected() {
        int book = newBook("1", "Book", 1);
        assertNull(db.issueLoan(newMember("Ahmed"), book, librarianId));
        assertNotNull(db.issueLoan(newMember("Sara"), book, librarianId));
    }

    @Test
    public void issueLoan_sameBookTwiceForSameMember_isRejected() {
        int member = newMember("Ahmed");
        int book = newBook("1", "Book", 3);
        assertNull(db.issueLoan(member, book, librarianId));
        assertNotNull(db.issueLoan(member, book, librarianId));
    }

    @Test
    public void issueLoan_fourthLoanForSameMember_isRejected() {
        int member = newMember("Ahmed");
        for (int i = 1; i <= 3; i++) {
            assertNull(db.issueLoan(member, newBook("isbn" + i, "Book " + i, 1), librarianId));
        }
        assertNotNull(db.issueLoan(member, newBook("isbn4", "Book 4", 1), librarianId));
    }

    // ---------- الإرجاع والغرامة ----------
    @Test
    public void returnBook_onTime_hasNoFineAndRestoresCopy() {
        int book = newBook("1", "Book", 1);
        assertNull(db.issueLoan(newMember("Ahmed"), book, librarianId));
        assertEquals(0.0, db.returnBook(firstActiveLoanId()), 0.001);
        assertEquals(1, copiesAvailable(book));
        assertEquals(0, db.getActiveLoansCount());
    }

    @Test
    public void returnBook_late_createsFineThatCanBePaid() {
        int book = newBook("1", "Book", 1);
        assertNull(db.issueLoan(newMember("Ahmed"), book, librarianId));
        makeActiveLoansOverdue();

        double fine = db.returnBook(firstActiveLoanId());
        assertTrue(fine > 0);
        assertEquals(fine, db.getUnpaidFinesTotal(), 0.001);

        Cursor c = db.getUnpaidFines();
        assertTrue(c.moveToFirst());
        int fineId = c.getInt(c.getColumnIndexOrThrow("fine_id"));
        c.close();
        db.markFinePaid(fineId);
        assertEquals(0.0, db.getUnpaidFinesTotal(), 0.001);
    }

    @Test
    public void overdueLoan_isCounted() {
        assertNull(db.issueLoan(newMember("Ahmed"), newBook("1", "Book", 1), librarianId));
        assertEquals(0, db.getOverdueCount());
        makeActiveLoansOverdue();
        assertEquals(1, db.getOverdueCount());
        assertEquals(1, rowCount(db.getOverdueLoans()));
    }

    // ---------- الحجوزات ----------
    @Test
    public void reserve_availableBook_isRejected() {
        assertNotNull(db.reserveBookChecked(newMember("Ahmed"), newBook("1", "Book", 1)));
    }

    @Test
    public void reserve_unavailableBook_succeedsOnlyOncePerMember() {
        int book = newBook("1", "Book", 1);
        assertNull(db.issueLoan(newMember("Ahmed"), book, librarianId));
        int sara = newMember("Sara");
        assertNull(db.reserveBookChecked(sara, book));
        assertNotNull(db.reserveBookChecked(sara, book));
        assertEquals(1, rowCount(db.getPendingReservations()));
    }

    @Test
    public void reservedCopy_isProtectedFromOtherMembers_andFulfilledForReserver() {
        int book = newBook("1", "Book", 1);
        assertNull(db.issueLoan(newMember("Ahmed"), book, librarianId));
        int sara = newMember("Sara");
        int omar = newMember("Omar");
        assertNull(db.reserveBookChecked(sara, book));

        db.returnBook(firstActiveLoanId());              // النسخة رجعت
        assertNotNull(db.issueLoan(omar, book, librarianId)); // محجوزة لسارة

        Cursor c = db.getPendingReservations();
        assertTrue(c.moveToFirst());
        int reservationId = c.getInt(c.getColumnIndexOrThrow("reservation_id"));
        c.close();
        assertNull(db.fulfillReservation(reservationId, librarianId));
        assertEquals(0, rowCount(db.getPendingReservations()));
        assertEquals(1, db.getActiveLoansCount());
    }

    @Test
    public void cancelReservation_removesItFromPending() {
        int book = newBook("1", "Book", 1);
        assertNull(db.issueLoan(newMember("Ahmed"), book, librarianId));
        assertNull(db.reserveBookChecked(newMember("Sara"), book));
        Cursor c = db.getPendingReservations();
        assertTrue(c.moveToFirst());
        int id = c.getInt(c.getColumnIndexOrThrow("reservation_id"));
        c.close();
        db.cancelReservation(id);
        assertEquals(0, rowCount(db.getPendingReservations()));
    }

    // ---------- الأعضاء والسجل ----------
    @Test
    public void deleteMember_withLoanHistory_isRejected() {
        int member = newMember("Ahmed");
        assertNull(db.issueLoan(member, newBook("1", "Book", 1), librarianId));
        assertFalse(db.deleteMember(member));
    }

    @Test
    public void loanHistory_includesActiveAndReturnedLoans() {
        int member = newMember("Ahmed");
        assertNull(db.issueLoan(member, newBook("1", "Book A", 1), librarianId));
        db.returnBook(firstActiveLoanId());
        assertNull(db.issueLoan(member, newBook("2", "Book B", 1), librarianId));
        assertEquals(2, rowCount(db.getLoanHistory("")));
        assertEquals(1, rowCount(db.getLoanHistory("Book A")));
    }

    // ---------- البيع والشراء ----------
    @Test
    public void sellBook_reducesStock_andRecordsRevenue() {
        int book = newBook("1", "Book", 3);
        assertNull(db.sellBook(0, book, 2, 50.0, librarianId));   // عميل عادي
        assertEquals(1, copiesAvailable(book));
        assertEquals(100.0, db.getTotalSales(), 0.001);
        assertEquals(1, rowCount(db.getRecentSales(10)));
    }

    @Test
    public void sellBook_moreThanAvailable_isRejected() {
        int book = newBook("1", "Book", 1);
        assertEquals("err_sale_stock", db.sellBook(0, book, 2, 10.0, librarianId));
        assertEquals(1, copiesAvailable(book));
        assertEquals(0.0, db.getTotalSales(), 0.001);
    }

    @Test
    public void sellBook_invalidQuantityOrPrice_isRejected() {
        int book = newBook("1", "Book", 2);
        assertNotNull(db.sellBook(0, book, 0, 10.0, librarianId));
        assertNotNull(db.sellBook(0, book, 1, -5.0, librarianId));
    }

    @Test
    public void buyBook_increasesStock_andTracksCost() {
        int book = newBook("1", "Book", 1);
        assertTrue(db.addSupplier("Supplier A", "0100") > 0);
        Cursor c = db.getAllSuppliers();
        assertTrue(c.moveToFirst());
        int supplier = c.getInt(c.getColumnIndexOrThrow("supplier_id"));
        c.close();

        assertNull(db.buyBook(supplier, book, 5, 20.0, librarianId));
        assertEquals(6, copiesAvailable(book));
        assertEquals(100.0, db.getTotalPurchases(), 0.001);
        assertEquals(1, rowCount(db.getRecentPurchases(10)));
    }

    @Test
    public void deleteBook_withSales_isRejected() {
        int book = newBook("1", "Book", 2);
        assertNull(db.sellBook(0, book, 1, 10.0, librarianId));
        assertFalse(db.deleteBook(book));
    }
}
