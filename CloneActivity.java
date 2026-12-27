package app.secondspace;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Lives in the work profile. Installs the APKs after the user confirms. */
public class CloneActivity extends Activity {
    private static final String STATUS = "app.secondspace.INSTALL_STATUS";
    private TextView text;

    private final BroadcastReceiver result = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                startActivity((Intent) intent.getParcelableExtra(Intent.EXTRA_INTENT));
            } else if (status == PackageInstaller.STATUS_SUCCESS) {
                text.setText("Done. Open the app from your work apps (briefcase icon).");
            } else {
                text.setText("Install failed: " + intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            }
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        text = new TextView(this);
        text.setPadding(48, 96, 48, 48);
        setContentView(text);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(result, new IntentFilter(STATUS), Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(result, new IntentFilter(STATUS));
        }
        if (!getPackageManager().canRequestPackageInstalls()) {
            text.setText("Allow installs for Second Space, go back, then tap the app again.");
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        ClipData clip = getIntent().getClipData();
        if (clip == null || state != null) return;
        text.setText("Copying the app...");
        new Thread(() -> install(clip)).start();
    }

    private void install(ClipData clip) {
        PackageInstaller installer = getPackageManager().getPackageInstaller();
        try {
            int id = installer.createSession(new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL));
            try (PackageInstaller.Session session = installer.openSession(id)) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    try (InputStream in = getContentResolver().openInputStream(clip.getItemAt(i).getUri());
                         OutputStream out = session.openWrite(i + ".apk", 0, -1)) {
                        byte[] buffer = new byte[1 << 16];
                        for (int n; (n = in.read(buffer)) != -1; ) out.write(buffer, 0, n);
                        session.fsync(out);
                    }
                }
                int flags = PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                PendingIntent callback = PendingIntent.getBroadcast(this, id,
                        new Intent(STATUS).setPackage(getPackageName()), flags);
                session.commit(callback.getIntentSender());
            }
        } catch (IOException | RuntimeException e) {
            runOnUiThread(() -> text.setText("Install failed: " + e.getMessage()));
        }
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(result);
        super.onDestroy();
    }
}
