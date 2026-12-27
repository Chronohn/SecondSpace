package app.secondspace;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.Process;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Root version: keeps a second copy of an app in an Android profile using su. */
public class MainActivity extends Activity {
    private TextView status;
    private boolean busy;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(32, 32, 32, 32);
        status = new TextView(this);
        status.setTextIsSelectable(true);
        root.addView(status);
        setContentView(root);

        if (Process.myUid() / 100000 != 0) {
            status.setText("Use the normal Second Space app, not this copy.");
            return;
        }
        status.setText("Tap an app to clone it and open the copy. Root is needed.");

        Button remove = new Button(this);
        remove.setText("Delete the copy and its data");
        remove.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage("Delete all cloned apps and their data?")
                .setPositiveButton("Delete", (d, w) -> inBackground(this::removeProfile))
                .setNegativeButton("Cancel", null)
                .show());
        root.addView(remove);

        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Map<String, ApplicationInfo> apps = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (ResolveInfo r : pm.queryIntentActivities(launcher, 0)) {
            ApplicationInfo info = r.activityInfo.applicationInfo;
            if ((info.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || info.packageName.equals(getPackageName())) continue;
            apps.put(info.loadLabel(pm) + "\n" + info.packageName, info);
        }
        List<String> names = new ArrayList<>(apps.keySet());
        ListView list = new ListView(this);
        list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));
        list.setOnItemClickListener((p, v, position, id) -> {
            String pkg = apps.get(names.get(position)).packageName;
            inBackground(() -> cloneAndOpen(pkg));
        });
        root.addView(list);
    }

    private interface Task {
        void run() throws Exception;
    }

    private void inBackground(Task task) {
        if (busy) return;
        busy = true;
        new Thread(() -> {
            try {
                task.run();
            } catch (Exception e) {
                show("Failed: " + e.getMessage());
            }
            runOnUiThread(() -> busy = false);
        }).start();
    }

    private void cloneAndOpen(String pkg) throws Exception {
        show("Checking root...");
        if (!su("id").contains("uid=0")) throw new IOException("Root was not granted.");

        String user = findProfile();
        if (user == null) {
            show("Creating the second space...");
            String out = su("pm create-user --profileOf 0 --managed 'Second Space'");
            user = findProfile();
            if (user == null) throw new IOException("Could not create it: " + out);
        }
        su("am start-user " + user);

        show("Cloning...");
        String out = su("pm install-existing --user " + user + " " + pkg);
        if (!out.contains("installed for user")) throw new IOException(out);

        Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
        String component = launch.getComponent().flattenToString();
        out = su("am start --user " + user + " -n '" + component + "'");
        if (out.contains("Error") || out.contains("Exception")) throw new IOException(out);
        show("Opened the copy.");
    }

    private void removeProfile() throws Exception {
        String user = findProfile();
        if (user == null) {
            show("Nothing to delete, or root was not granted.");
            return;
        }
        show(su("pm remove-user " + user));
    }

    private String findProfile() throws Exception {
        Matcher m = Pattern.compile("UserInfo\\{(\\d+):Second Space:").matcher(su("pm list users"));
        return m.find() ? m.group(1) : null;
    }

    private static String su(String command) throws IOException, InterruptedException {
        java.lang.Process process = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = process.getInputStream()) {
            byte[] buffer = new byte[4096];
            for (int n; (n = in.read(buffer)) != -1; ) out.write(buffer, 0, n);
        }
        process.waitFor();
        return out.toString().trim();
    }

    private void show(String text) {
        runOnUiThread(() -> status.setText(text));
    }
}
