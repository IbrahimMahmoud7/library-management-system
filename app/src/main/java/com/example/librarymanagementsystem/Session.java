package com.example.librarymanagementsystem;

import android.content.Context;
import android.content.SharedPreferences;

/** Stores the authenticated librarian or member session. */
public class Session {
    private static final String PREFS = "session";
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
    public static void start(Context c, int librarianId, String name, String role) {
        prefs(c).edit().clear().putInt("librarian_id", librarianId)
                .putString("name", name).putString("role", role).apply();
    }
    public static void startMember(Context c, int memberId, String name) {
        prefs(c).edit().clear().putInt("member_id", memberId)
                .putInt("librarian_id", -1).putString("name", name).putString("role", "member").apply();
    }
    public static boolean isLoggedIn(Context c) { return !prefs(c).getString("role", "").isEmpty(); }
    public static int getLibrarianId(Context c) { return prefs(c).getInt("librarian_id", -1); }
    public static int getMemberId(Context c) { return prefs(c).getInt("member_id", -1); }
    public static String getName(Context c) { return prefs(c).getString("name", ""); }
    public static boolean isAdmin(Context c) { return "admin".equals(prefs(c).getString("role", "")); }
    public static boolean isMember(Context c) { return "member".equals(prefs(c).getString("role", "")); }
    public static void end(Context c) { prefs(c).edit().clear().apply(); }
}
