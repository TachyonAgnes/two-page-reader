package io.github.tachyonagnes.readerfixture;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.FileNotFoundException;
import java.io.IOException;

public final class SampleFiles extends Activity {
    private static final String AUTHORITY = "io.github.tachyonagnes.readerfixture.books";
    private static final String READER = "io.github.tachyonagnes.foldreader.prototype";
    private static final String[] NAMES = {"Sample scan.pdf", "Sample book.epub", "Sample text.txt", "Sample markdown.md"};
    private static final String[] MIME = {"application/pdf", "application/epub+zip", "text/plain", "text/markdown"};

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.VERTICAL);
        int padding = (int)(28 * getResources().getDisplayMetrics().density);
        buttons.setPadding(padding, padding, padding, padding);
        TextView title = new TextView(this);
        title.setText("Sample files");
        title.setTextSize(22);
        buttons.addView(title);
        for (int i = 0; i < NAMES.length; i++) {
            final int item = i;
            Button button = new Button(this);
            button.setText(NAMES[i]);
            button.setOnClickListener(view -> send(item, true));
            buttons.addView(button);
        }
        setContentView(buttons);
        int fixture = getIntent().getIntExtra("fixture", -1);
        if (saved == null && fixture >= 0 && fixture < NAMES.length) {
            buttons.post(() -> send(fixture, false));
        }
    }

    private void send(int item, boolean chooser) {
        Uri uri = new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(NAMES[item]).build();
        Intent intent = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, MIME[item])
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(ClipData.newRawUri(NAMES[item], uri));
        if (chooser) startActivity(Intent.createChooser(intent, "Open with"));
        else startActivity(intent.setPackage(READER));
    }

    public static final class Books extends ContentProvider {
        public boolean onCreate() { return true; }
        public String getType(Uri uri) {
            for (int i = 0; i < NAMES.length; i++) {
                if (NAMES[i].equals(uri.getLastPathSegment())) return MIME[i];
            }
            return null;
        }
        public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
            if (getType(uri) == null) return null;
            MatrixCursor cursor = new MatrixCursor(new String[] {OpenableColumns.DISPLAY_NAME});
            cursor.addRow(new Object[] {uri.getLastPathSegment()});
            return cursor;
        }
        @Override public AssetFileDescriptor openAssetFile(Uri uri, String mode) throws FileNotFoundException {
            if (!"r".equals(mode) || getType(uri) == null) throw new FileNotFoundException();
            try { return getContext().getAssets().openFd(uri.getLastPathSegment()); }
            catch (IOException error) { throw new FileNotFoundException(error.getMessage()); }
        }
        public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
        public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
        public int update(Uri uri, ContentValues values, String selection, String[] args) { throw new UnsupportedOperationException(); }
    }
}
