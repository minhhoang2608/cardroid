package vn.cardroid.spike.mediacard;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import java.io.OutputStream;

/** Spike: serves the drawn 2x2 panel as an image attached to the message. */
public final class ImageProvider extends ContentProvider {
    static final Uri PANEL = Uri.parse("content://vn.cardroid.spike.mediacard.image/panel");

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return "image/png"; }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) {
        Log.i("CardroidSpike", "image requested by " + getCallingPackage());
        Bitmap bitmap = CardService.drawPanel(60, 54, 80, 200, 400);
        return openPipe(uri, bitmap);
    }

    private ParcelFileDescriptor openPipe(Uri uri, Bitmap bitmap) {
        try {
            return openPipeHelper(uri, "image/png", null, bitmap, (out, u, type, opts, image) -> {
                try (OutputStream stream = new ParcelFileDescriptor.AutoCloseOutputStream(out)) {
                    image.compress(Bitmap.CompressFormat.PNG, 100, stream);
                } catch (Exception e) {
                    Log.w("CardroidSpike", "image write failed", e);
                }
            });
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
