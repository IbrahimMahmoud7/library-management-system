package com.example.librarymanagementsystem;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.LruCache;
import android.widget.ImageView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** بيجيب غلاف الكتاب من Open Library. لو مفيش صورة أو مفيش نت، الغلاف المرسوم بيفضل ظاهر. */
public class CoverLoader {
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(40);

    public static void load(ImageView view, String title, String authors) {
        String key = title + "|" + authors;
        view.setTag(key); // علشان القايمة بتعيد استخدام نفس الـ View
        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            show(view, key, cached);
            return;
        }
        POOL.execute(() -> {
            try {
                String author = authors.split(",")[0].trim();
                String name = title;
                // الكتب العربي: ندوّر باسم الطبعة الإنجليزي لأن صورها متوفرة أكتر
                if (title.equals("عمارة يعقوبيان")) {
                    name = "The Yacoubian Building";
                    author = "Aswany";
                } else if (title.equals("الأيام")) {
                    name = "The Days";
                    author = "Taha Hussein";
                }
                // نجرّب بالعنوان والمؤلف، ولو مفيش صورة نجرّب بالعنوان والمؤلف كنص عام
                Uri base = Uri.parse("https://openlibrary.org/search.json?fields=cover_i&limit=20");
                String[] searches = {
                        base.buildUpon().appendQueryParameter("title", name)
                                .appendQueryParameter("author", author).toString(),
                        base.buildUpon().appendQueryParameter("q", name + " " + author).toString()
                };
                for (String search : searches) {
                    JSONArray docs = new JSONObject(new String(download(search), "UTF-8"))
                            .getJSONArray("docs");
                    for (int i = 0; i < docs.length(); i++) {
                        int id = docs.getJSONObject(i).optInt("cover_i");
                        if (id <= 0) continue;
                        byte[] data = download("https://covers.openlibrary.org/b/id/" + id + "-M.jpg");
                        Bitmap bitmap = BitmapFactory.decodeByteArray(data, 0, data.length);
                        if (bitmap == null) continue;
                        CACHE.put(key, bitmap);
                        view.post(() -> show(view, key, bitmap));
                        return;
                    }
                }
            } catch (Exception e) {
                android.util.Log.w("CoverLoader", "No cover for " + title, e);
            }
        });
    }

    private static void show(ImageView view, String key, Bitmap bitmap) {
        if (!key.equals(view.getTag())) return;
        view.setPadding(0, 0, 0, 0);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setImageBitmap(bitmap);
    }

    private static byte[] download(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setRequestProperty("User-Agent", "LibraryManagementApp/1.0");
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }
}
