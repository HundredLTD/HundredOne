package work.hund.one;
import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Минимальный FileProvider без AndroidX для установки скачанного APK */
public class ApkProvider extends ContentProvider {
 static Uri uriFor(Context ctx) {
  return Uri.parse("content://" + ctx.getPackageName() + ".apk/update.apk");
 }

 public boolean onCreate() { return true; }

 public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
  File f = new File(getContext().getCacheDir(), "update.apk");
  if (!f.exists()) throw new FileNotFoundException();
  return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
 }

 public String getType(Uri uri) { return "application/vnd.android.package-archive"; }

 public Cursor query(Uri uri, String[] proj, String sel, String[] selArgs, String sort) {
  File f = new File(getContext().getCacheDir(), "update.apk");
  MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
  c.addRow(new Object[]{"HundredOne-update.apk", f.length()});
  return c;
 }

 public Uri insert(Uri uri, ContentValues v) { return null; }
 public int delete(Uri uri, String sel, String[] selArgs) { return 0; }
 public int update(Uri uri, ContentValues v, String sel, String[] selArgs) { return 0; }
}
