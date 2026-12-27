package app.secondspace;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/** Read-only access to an installed app's APK files, granted per URI. */
public class ApkProvider extends ContentProvider {
    static Uri uri(String pkg, int index) {
        return Uri.parse("content://app.secondspace.apks/" + pkg + "/" + index);
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("read only");
        try {
            List<String> path = uri.getPathSegments();
            ApplicationInfo info = getContext().getPackageManager().getApplicationInfo(path.get(0), 0);
            int i = Integer.parseInt(path.get(1));
            String file = i == 0 ? info.sourceDir : info.splitSourceDirs[i - 1];
            return ParcelFileDescriptor.open(new File(file), ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            throw new FileNotFoundException(uri.toString());
        }
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return "application/vnd.android.package-archive"; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
