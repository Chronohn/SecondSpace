package app.secondspace;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(32, 32, 32, 32);
        TextView help = new TextView(this);
        root.addView(help);
        setContentView(root);

        DevicePolicyManager dpm = getSystemService(DevicePolicyManager.class);
        if (dpm.isProfileOwnerApp(getPackageName())) {
            AdminReceiver.setUpProfile(this);
            help.setText("Work profile is ready. Open Second Space from your personal apps to add an app.");
            return;
        }

        help.setText("1. Create the work profile (once).\n2. Tap an app to copy it there. Tap it again to open the copy.");
        Button create = new Button(this);
        create.setText("Create work profile");
        create.setOnClickListener(v -> createProfile(dpm));
        root.addView(create);

        Button open = new Button(this);
        open.setText("Open work copy / check status");
        open.setOnClickListener(v -> {
            UserHandle work = workProfile();
            if (work == null) {
                toast("No work profile found. Tap Create work profile.");
            } else if (getSystemService(UserManager.class).isQuietModeEnabled(work)) {
                toast("Work profile is off. Turning it on...");
                getSystemService(UserManager.class).requestQuietModeEnabled(false, work);
            } else if (!openInProfile(getPackageName(), work)) {
                toast("Work profile exists, but Second Space is not inside it.");
            }
        });
        root.addView(open);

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
            ApplicationInfo info = apps.get(names.get(position));
            UserHandle work = workProfile();
            if (work == null || !openInProfile(info.packageName, work)) sendToProfile(info);
        });
        root.addView(list);
    }

    private UserHandle workProfile() {
        for (UserHandle user : getSystemService(UserManager.class).getUserProfiles()) {
            if (!user.equals(Process.myUserHandle())) return user;
        }
        return null;
    }

    /** Starts an app in the work profile, for launchers that hide work apps. */
    private boolean openInProfile(String pkg, UserHandle work) {
        try {
            LauncherApps launcherApps = getSystemService(LauncherApps.class);
            List<LauncherActivityInfo> activities = launcherApps.getActivityList(pkg, work);
            if (activities.isEmpty()) return false;
            launcherApps.startMainActivity(activities.get(0).getComponentName(), work, null, null);
            return true;
        } catch (RuntimeException e) {
            toast("Could not open it: " + e.getMessage());
            return true;
        }
    }

    private void createProfile(DevicePolicyManager dpm) {
        if (!dpm.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)) {
            toast("This phone won't allow a new work profile. One may already exist.");
            return;
        }
        Intent intent = new Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE);
        intent.putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                new ComponentName(this, AdminReceiver.class));
        intent.putExtra(DevicePolicyManager.EXTRA_PROVISIONING_SKIP_ENCRYPTION, true);
        startActivityForResult(intent, 1);
    }

    /** Hands the app's APK files (base and splits) to our copy in the work profile. */
    private void sendToProfile(ApplicationInfo info) {
        int count = 1 + (info.splitSourceDirs == null ? 0 : info.splitSourceDirs.length);
        ClipData clip = ClipData.newRawUri("apks", ApkProvider.uri(info.packageName, 0));
        for (int i = 1; i < count; i++) clip.addItem(new ClipData.Item(ApkProvider.uri(info.packageName, i)));
        Intent intent = new Intent(AdminReceiver.ACTION_CLONE);
        intent.setClipData(clip);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            toast("Create the work profile first, and make sure it is turned on.");
        }
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}
