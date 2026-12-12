// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tachyonagnes.foldreader;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;

/** Annotations are private to a document identity; the original document is never modified. */
final class AnnotationStore extends SQLiteOpenHelper {
    static final class Mark {
        long id; int page; String text, comment; List<RectF> lines;
        boolean reflow; List<int[]> ranges = new ArrayList<>();
        Mark(int page, String text, String comment, List<RectF> lines) {
            this.page = page; this.text = text; this.comment = comment; this.lines = lines;
        }
        int textOffset() { return reflow && !ranges.isEmpty() ? ranges.get(0)[0] : -1; }
    }
    AnnotationStore(Context context) { super(context, "annotations.db", null, 2); }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE marks (id INTEGER PRIMARY KEY, source TEXT NOT NULL, page INTEGER NOT NULL, quote TEXT NOT NULL, comment TEXT NOT NULL, geometry TEXT NOT NULL, created INTEGER NOT NULL, reflow INTEGER NOT NULL DEFAULT 0, ranges TEXT NOT NULL DEFAULT '[]')");
        db.execSQL("CREATE INDEX marks_source_page ON marks(source, page, id)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE marks ADD COLUMN reflow INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE marks ADD COLUMN ranges TEXT NOT NULL DEFAULT '[]'");
        }
    }
    void save(String source, List<Mark> marks) {
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            for (Mark mark : marks) {
                ContentValues values = new ContentValues(); values.put("source", source); values.put("page", mark.page);
                values.put("quote", mark.text); values.put("comment", mark.comment); values.put("geometry", encode(mark.lines));
                values.put("reflow", mark.reflow ? 1 : 0); values.put("ranges", encodeRanges(mark.ranges));
                values.put("created", System.currentTimeMillis()); mark.id = db.insertOrThrow("marks", null, values);
            }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }
    void comment(long id, String value) {
        ContentValues values = new ContentValues(); values.put("comment", value);
        getWritableDatabase().update("marks", values, "id=?", new String[] {Long.toString(id)});
    }
    void delete(long id) { getWritableDatabase().delete("marks", "id=?", new String[] {Long.toString(id)}); }
    List<Mark> load(String source) {
        ArrayList<Mark> result = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query("marks", new String[] {"id", "page", "quote", "comment", "geometry", "reflow", "ranges"},
                "source=?", new String[] {source}, null, null, "page ASC, id ASC")) {
            while (cursor.moveToNext()) {
                Mark mark = new Mark(cursor.getInt(1), cursor.getString(2), cursor.getString(3), decode(cursor.getString(4)));
                mark.id = cursor.getLong(0); mark.reflow = cursor.getInt(5) != 0; mark.ranges = decodeRanges(cursor.getString(6)); result.add(mark);
            }
        }
        return result;
    }
    private static String encode(List<RectF> lines) {
        JSONArray all = new JSONArray();
        for (RectF r : lines) {
            try {
                JSONArray row = new JSONArray(); row.put((double)r.left); row.put((double)r.top); row.put((double)r.right); row.put((double)r.bottom); all.put(row);
            } catch (JSONException error) { throw new IllegalArgumentException("Invalid annotation geometry", error); }
        }
        return all.toString();
    }
    private static List<RectF> decode(String json) {
        ArrayList<RectF> result = new ArrayList<>();
        try {
            JSONArray all = new JSONArray(json);
            for (int i = 0; i < all.length(); i++) {
                JSONArray r = all.getJSONArray(i);
                result.add(new RectF((float)r.getDouble(0), (float)r.getDouble(1), (float)r.getDouble(2), (float)r.getDouble(3)));
            }
        } catch (JSONException ignored) { }
        return result;
    }
    private static String encodeRanges(List<int[]> ranges) {
        JSONArray all = new JSONArray();
        for (int[] range : ranges) { JSONArray r = new JSONArray(); r.put(range[0]); r.put(range[1]); all.put(r); }
        return all.toString();
    }
    private static List<int[]> decodeRanges(String json) {
        ArrayList<int[]> result = new ArrayList<>();
        try { JSONArray all = new JSONArray(json); for (int i = 0; i < all.length(); i++) {
            JSONArray r = all.getJSONArray(i); result.add(new int[] {r.getInt(0), r.getInt(1)});
        } } catch (JSONException ignored) { }
        return result;
    }
}
