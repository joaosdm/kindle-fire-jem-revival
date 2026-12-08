package com.projeto.carlauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class BookRepository {

    public static final String PREFS_NAME = "car_reader_prefs";
    private static final String KEY_LAST_BOOK = "last_book_path";

    public static class BookMeta {
        public final String id;
        public final String filePath;
        public final String title;
        public final String author;
        public final int coverColor;
        public final int chapterCount;

        public BookMeta(String id, String filePath, String title, String author, int coverColor, int chapterCount) {
            this.id = id;
            this.filePath = filePath;
            this.title = title;
            this.author = author;
            this.coverColor = coverColor;
            this.chapterCount = chapterCount;
        }
    }

    public static class Chapter {
        public final String title;
        public final String content;
        public final String imagePath;

        public Chapter(String title, String content, String imagePath) {
            this.title = title;
            this.content = content;
            this.imagePath = imagePath;
        }
    }

    public static class FullBook {
        public final BookMeta meta;
        public final List<Chapter> chapters;

        public FullBook(BookMeta meta, List<Chapter> chapters) {
            this.meta = meta;
            this.chapters = chapters;
        }
    }

    private static List<BookMeta> cachedBooks = null;

    public static List<BookMeta> listBooks() {
        if (cachedBooks != null && !cachedBooks.isEmpty()) {
            return cachedBooks;
        }
        List<BookMeta> list = new ArrayList<BookMeta>();
        File dir = new File(Environment.getExternalStorageDirectory(), "Books");
        if (!dir.exists() || !dir.isDirectory()) {
            return list;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return list;
        }
        Arrays.sort(files);
        for (int i = 0; i < files.length; i++) {
            File f = files[i];
            if (f.isFile() && f.getName().toLowerCase().endsWith(".book.json")) {
                BookMeta meta = readBookMetaFast(f);
                if (meta != null) {
                    list.add(meta);
                }
            }
        }
        cachedBooks = list;
        return list;
    }

    public static BookMeta readBookMetaFast(File file) {
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            char[] buf = new char[1024];
            int n = br.read(buf, 0, buf.length);
            if (n <= 0) return null;
            String head = new String(buf, 0, n);
            String id = extractJsonStr(head, "id", file.getName());
            String title = extractJsonStr(head, "title", file.getName());
            String author = extractJsonStr(head, "author", "Domínio Público");
            String colorStr = extractJsonStr(head, "color", "#059669");
            int color = parseColorSafe(colorStr, 0xFF059669);
            int estChapters = Math.max(1, (int) (file.length() / 4500));
            if (head.contains("\"illustrated\": true") || head.contains("\"illustrated\":true")) {
                estChapters = 6;
            }
            return new BookMeta(id, file.getAbsolutePath(), title, author, color, estChapters);
        } catch (Exception e) {
            return null;
        } finally {
            if (br != null) {
                try {
                    br.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static String extractJsonStr(String json, String key, String fallback) {
        String marker = "\"" + key + "\"";
        int idx = json.indexOf(marker);
        if (idx < 0) return fallback;
        int colon = json.indexOf(':', idx + marker.length());
        if (colon < 0) return fallback;
        int q1 = json.indexOf('"', colon + 1);
        if (q1 < 0) return fallback;
        StringBuilder sb = new StringBuilder();
        for (int i = q1 + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                sb.append(json.charAt(++i));
            } else if (c == '"') {
                return sb.toString();
            } else {
                sb.append(c);
            }
        }
        return fallback;
    }

    public static FullBook loadFullBook(String filePath) {
        try {
            File f = new File(filePath);
            String raw = readUtf8File(f);
            JSONObject obj = new JSONObject(raw);
            String id = obj.optString("id", f.getName());
            String title = obj.optString("title", f.getName());
            String author = obj.optString("author", "Domínio Público");
            int color = parseColorSafe(obj.optString("color", "#059669"), 0xFF059669);
            JSONArray arr = obj.optJSONArray("chapters");
            List<Chapter> chapters = new ArrayList<Chapter>();
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject c = arr.getJSONObject(i);
                    String ct = c.optString("title", "Capítulo " + (i + 1));
                    String cc = c.optString("content", "").replace("\\r\\n", "\n").replace("\\n", "\n");
                    String img = c.optString("image", null);
                    if (img != null && img.length() == 0) img = null;
                    chapters.add(new Chapter(ct, cc, img));
                }
            }
            BookMeta meta = new BookMeta(id, filePath, title, author, color, chapters.size());
            return new FullBook(meta, chapters);
        } catch (Exception e) {
            return null;
        }
    }

    public static void saveProgress(Context ctx, String bookPath, String bookId, int chapterIndex, int scrollY, int totalChapters) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int pct = (totalChapters > 0) ? Math.min(100, Math.round(((chapterIndex + 1) * 100f) / totalChapters)) : 0;
        prefs.edit()
                .putString(KEY_LAST_BOOK, bookPath)
                .putInt("ch_" + bookId, chapterIndex)
                .putInt("scroll_" + bookId, scrollY)
                .putInt("pct_" + bookId, pct)
                .apply();
    }

    public static String getLastBookPath(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_LAST_BOOK, null);
    }

    public static int getSavedChapter(Context ctx, String bookId) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt("ch_" + bookId, 0);
    }

    public static int getSavedScroll(Context ctx, String bookId) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt("scroll_" + bookId, 0);
    }

    public static int getSavedPercent(Context ctx, String bookId) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt("pct_" + bookId, 0);
    }

    public static List<File> listRoms() {
        List<File> result = new ArrayList<File>();
        File dir = new File(Environment.getExternalStorageDirectory(), "ROMs");
        if (!dir.exists() || !dir.isDirectory()) return result;
        File[] files = dir.listFiles();
        if (files == null) return result;
        Arrays.sort(files);
        for (int i = 0; i < files.length; i++) {
            File f = files[i];
            if (f.isFile()) {
                String n = f.getName().toLowerCase();
                if (n.endsWith(".sfc") || n.endsWith(".smc") || n.endsWith(".gba")
                        || n.endsWith(".nes") || n.endsWith(".md") || n.endsWith(".bin")
                        || n.endsWith(".gen") || n.endsWith(".smd") || n.endsWith(".gbc")
                        || n.endsWith(".gb") || n.endsWith(".zip")) {
                    result.add(f);
                }
            }
        }
        return result;
    }

    public static List<File> listVideos() {
        List<File> result = new ArrayList<File>();
        File root = Environment.getExternalStorageDirectory();
        String[] dirs = new String[]{"Movies", "Download", "DCIM"};
        for (int i = 0; i < dirs.length; i++) {
            File dir = new File(root, dirs[i]);
            if (dir.exists() && dir.isDirectory()) {
                File[] files = dir.listFiles();
                if (files != null) {
                    Arrays.sort(files);
                    for (int j = 0; j < files.length; j++) {
                        File f = files[j];
                        String n = f.getName().toLowerCase();
                        if (f.isFile() && (n.endsWith(".mp4") || n.endsWith(".mkv")
                                || n.endsWith(".webm") || n.endsWith(".3gp") || n.endsWith(".avi"))) {
                            result.add(f);
                        }
                    }
                }
            }
        }
        return result;
    }

    public static List<File> listLocalPdfsAndTxts() {
        List<File> result = new ArrayList<File>();
        File root = Environment.getExternalStorageDirectory();
        String[] dirs = new String[]{"Books", "Download", "Documents", "Documentos"};
        for (int i = 0; i < dirs.length; i++) {
            File dir = new File(root, dirs[i]);
            if (dir.exists() && dir.isDirectory()) {
                File[] files = dir.listFiles();
                if (files != null) {
                    Arrays.sort(files);
                    for (int j = 0; j < files.length; j++) {
                        File f = files[j];
                        if (f.isFile()) {
                            String name = f.getName().toLowerCase();
                            if (name.endsWith(".pdf") || name.endsWith(".txt")) {
                                result.add(f);
                            }
                        }
                    }
                }
            }
        }
        return result;
    }

    public static String readUtf8File(File file) throws Exception {
        StringBuilder sb = new StringBuilder();
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            char[] buf = new char[8192];
            int n;
            while ((n = br.read(buf)) != -1) {
                sb.append(buf, 0, n);
            }
            return sb.toString();
        } finally {
            if (br != null) {
                try {
                    br.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    public static String getBookCoverPath(String bookJsonPath) {
        if (bookJsonPath == null) return null;
        String base = bookJsonPath.endsWith(".book.json")
                ? bookJsonPath.substring(0, bookJsonPath.length() - ".book.json".length())
                : bookJsonPath;
        File jpg = new File(base + ".jpg");
        if (jpg.exists()) return jpg.getAbsolutePath();
        File png = new File(base + ".png");
        if (png.exists()) return png.getAbsolutePath();
        return null;
    }

    public static String getRomThumbPath(String romPath) {
        if (romPath == null) return null;
        int dot = romPath.lastIndexOf('.');
        String base = (dot > 0) ? romPath.substring(0, dot) : romPath;
        File png = new File(base + ".png");
        if (png.exists()) return png.getAbsolutePath();
        File jpg = new File(base + ".jpg");
        if (jpg.exists()) return jpg.getAbsolutePath();
        return null;
    }

    public static Bitmap loadScaledBitmap(String path, int reqW, int reqH) {
        if (path == null) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            int inSample = 1;
            while ((opts.outWidth / inSample) > reqW * 2 && (opts.outHeight / inSample) > reqH * 2) {
                inSample *= 2;
            }
            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = inSample;
            decodeOpts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(path, decodeOpts);
        } catch (Exception e) {
            return null;
        }
    }

    private static int parseColorSafe(String hex, int fallback) {
        try {
            return android.graphics.Color.parseColor(hex);
        } catch (Exception e) {
            return fallback;
        }
    }
}
