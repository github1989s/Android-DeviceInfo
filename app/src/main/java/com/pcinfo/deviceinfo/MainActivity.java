package com.pcinfo.deviceinfo;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.FeatureInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.telephony.TelephonyManager;
import android.text.format.Formatter;
import android.util.DisplayMetrics;
import android.util.Range;
import android.util.Size;
import android.util.SizeF;
import android.view.Display;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class MainActivity extends Activity {

    // ----- simple data model -----
    static class Section {
        final String title;
        final List<String[]> rows = new ArrayList<>();   // {key, value, status}  status: "", "bad", "warn", "ok"
        Section(String t) { title = t; }
        void add(String k, Object v) { add(k, v, ""); }
        void add(String k, Object v, String status) {
            String val = v == null ? "" : String.valueOf(v);
            if (val.trim().isEmpty() || val.equals("null")) val = "-";
            rows.add(new String[]{k, val, status});
        }
    }

    private final List<Section> report = new ArrayList<>();
    private LinearLayout container;
    private static final int REQ_PERMS = 1;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int p = dp(14);
        container.setPadding(p, p, p, dp(28));
        sv.addView(container);
        setContentView(sv);

        requestPermissionsIfNeeded();
        buildAndShow();
    }

    private void requestPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 23) {
            List<String> need = new ArrayList<>();
            String[] want = {Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.READ_PHONE_STATE};
            for (String s : want) {
                if (checkSelfPermission(s) != PackageManager.PERMISSION_GRANTED) need.add(s);
            }
            if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), REQ_PERMS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        buildAndShow();   // refresh now that we may have more access
    }

    private void buildAndShow() {
        report.clear();
        try { collectAll(); } catch (Throwable t) {
            Section s = new Section("Error");
            s.add("Collection failed", t.toString());
            report.add(s);
        }
        render();
    }

    // ===================================================================== //
    //  COLLECTORS
    // ===================================================================== //
    private void collectAll() {
        collectOverview();
        collectDeviceBuild();
        collectAndroidOs();
        collectCpu();
        collectMemory();
        collectStorage();
        collectDisplay();
        collectBattery();
        collectNetwork();
        collectTelephony();
        collectCameras();
        collectSensors();
        collectFeatures();
        collectApps();
    }

    private void collectOverview() {
        Section s = new Section("Overview");
        s.add("Device", cap(Build.MANUFACTURER) + " " + Build.MODEL);
        s.add("Android version", Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        s.add("Report time", new Date().toString());
        s.add("App", "Device Info 1.0");
        report.add(s);
    }

    private void collectDeviceBuild() {
        Section s = new Section("Device & Build");
        s.add("Manufacturer", Build.MANUFACTURER);
        s.add("Brand", Build.BRAND);
        s.add("Model", Build.MODEL);
        s.add("Device", Build.DEVICE);
        s.add("Product", Build.PRODUCT);
        s.add("Board", Build.BOARD);
        s.add("Hardware", Build.HARDWARE);
        if (Build.VERSION.SDK_INT >= 31) {
            s.add("SoC manufacturer", Build.SOC_MANUFACTURER);
            s.add("SoC model", Build.SOC_MODEL);
            s.add("SKU", Build.SKU);
        }
        s.add("Bootloader", Build.BOOTLOADER);
        s.add("Radio/baseband", Build.getRadioVersion());
        s.add("Build fingerprint", Build.FINGERPRINT);
        s.add("Build ID", Build.ID);
        s.add("Build type", Build.TYPE);
        s.add("Build tags", Build.TAGS);
        s.add("Build time", new Date(Build.TIME).toString());
        boolean emulator = Build.FINGERPRINT.contains("generic") || Build.MODEL.contains("Emulator")
                || Build.HARDWARE.contains("goldfish") || Build.HARDWARE.contains("ranchu");
        s.add("Likely emulator", emulator ? "Yes" : "No");
        s.add("Rooted (basic check)", isRooted() ? "YES - root access detected" : "No",
                isRooted() ? "warn" : "ok");
        report.add(s);
    }

    private void collectAndroidOs() {
        Section s = new Section("Operating System");
        s.add("Android release", Build.VERSION.RELEASE);
        s.add("API level (SDK)", Build.VERSION.SDK_INT);
        if (Build.VERSION.SDK_INT >= 23) s.add("Security patch", Build.VERSION.SECURITY_PATCH);
        s.add("Codename", Build.VERSION.CODENAME);
        s.add("Incremental", Build.VERSION.INCREMENTAL);
        if (Build.VERSION.SDK_INT >= 23) s.add("Base OS", Build.VERSION.BASE_OS);
        s.add("Java VM", System.getProperty("java.vm.version") + " (" + System.getProperty("java.vm.name") + ")");
        s.add("Kernel", System.getProperty("os.version"));
        s.add("Default language", Locale.getDefault().toString());
        s.add("Timezone", TimeZone.getDefault().getID());
        long up = SystemClock.elapsedRealtime() / 1000;
        s.add("Uptime", fmtDuration(up));
        s.add("Uptime (awake)", fmtDuration(SystemClock.uptimeMillis() / 1000));
        report.add(s);
    }

    private void collectCpu() {
        Section s = new Section("Processor (CPU)");
        s.add("Supported ABIs", join(Build.SUPPORTED_ABIS));
        s.add("32-bit ABIs", join(Build.SUPPORTED_32_BIT_ABIS));
        s.add("64-bit ABIs", join(Build.SUPPORTED_64_BIT_ABIS));
        int cores = Runtime.getRuntime().availableProcessors();
        s.add("CPU cores", cores);
        // model / features from /proc/cpuinfo
        String hw = null, proc = null, features = null;
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/cpuinfo"))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (hw == null && line.startsWith("Hardware")) hw = after(line);
                if (proc == null && (line.startsWith("model name") || line.startsWith("Processor"))) proc = after(line);
                if (features == null && (line.startsWith("Features") || line.startsWith("flags"))) features = after(line);
            }
        } catch (Exception ignore) {}
        if (proc != null) s.add("Processor", proc);
        if (hw != null) s.add("Hardware", hw);
        // per-core frequency range
        long minAll = Long.MAX_VALUE, maxAll = 0;
        int found = 0;
        for (int i = 0; i < cores + 4; i++) {
            String base = "/sys/devices/system/cpu/cpu" + i + "/cpufreq/";
            String mn = readFile(base + "cpuinfo_min_freq");
            String mx = readFile(base + "cpuinfo_max_freq");
            if (mx != null) {
                found++;
                try {
                    long cmin = mn != null ? Long.parseLong(mn.trim()) : 0;
                    long cmax = Long.parseLong(mx.trim());
                    minAll = Math.min(minAll, cmin > 0 ? cmin : minAll);
                    maxAll = Math.max(maxAll, cmax);
                } catch (NumberFormatException ignore) {}
            }
        }
        if (maxAll > 0) {
            s.add("Max frequency", (maxAll / 1000) + " MHz");
            if (minAll != Long.MAX_VALUE && minAll > 0) s.add("Min frequency", (minAll / 1000) + " MHz");
            s.add("Cores reporting freq", found);
        }
        String gov = readFile("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor");
        if (gov != null) s.add("CPU governor", gov.trim());
        if (features != null) s.add("CPU features", features);
        report.add(s);
    }

    private void collectMemory() {
        Section s = new Section("Memory (RAM)");
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        s.add("Total RAM", bytes(mi.totalMem));
        s.add("Available RAM", bytes(mi.availMem) + " (" + pct(mi.availMem, mi.totalMem) + ")");
        s.add("Used RAM", bytes(mi.totalMem - mi.availMem));
        s.add("Low-memory threshold", bytes(mi.threshold));
        s.add("Low memory now", mi.lowMemory ? "YES" : "No", mi.lowMemory ? "warn" : "ok");
        s.add("Large heap limit (per app)", am.getLargeMemoryClass() + " MB");
        s.add("Normal heap limit (per app)", am.getMemoryClass() + " MB");
        report.add(s);
    }

    private void collectStorage() {
        Section s = new Section("Storage");
        addStat(s, "Internal storage (data)", Environment.getDataDirectory().getPath());
        addStat(s, "System partition", Environment.getRootDirectory().getPath());
        try {
            java.io.File ext = Environment.getExternalStorageDirectory();
            if (ext != null) addStat(s, "Shared/emulated storage", ext.getPath());
        } catch (Exception ignore) {}
        s.add("External storage state", Environment.getExternalStorageState());
        s.add("Removable (primary)", String.valueOf(Environment.isExternalStorageRemovable()));
        report.add(s);
    }

    private void addStat(Section s, String label, String path) {
        try {
            StatFs st = new StatFs(path);
            long total = st.getTotalBytes(), free = st.getAvailableBytes();
            String status = total > 0 && free * 100 / total < 8 ? "bad" : "";
            s.add(label, bytes(total) + " total, " + bytes(free) + " free (" + pct(free, total) + " free)", status);
        } catch (Exception e) {
            s.add(label, "unavailable");
        }
    }

    private void collectDisplay() {
        Section s = new Section("Display");
        WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        Display d = wm.getDefaultDisplay();
        DisplayMetrics dm = new DisplayMetrics();
        d.getRealMetrics(dm);
        s.add("Resolution", dm.widthPixels + " x " + dm.heightPixels + " px");
        s.add("Density", dm.densityDpi + " dpi (" + densityBucket(dm.densityDpi) + ")");
        s.add("Exact dpi", round(dm.xdpi) + " x " + round(dm.ydpi));
        double inches = Math.sqrt(Math.pow(dm.widthPixels / dm.xdpi, 2) + Math.pow(dm.heightPixels / dm.ydpi, 2));
        s.add("Screen size", round(inches) + " inches (diagonal)");
        s.add("Refresh rate", round(d.getRefreshRate()) + " Hz");
        if (Build.VERSION.SDK_INT >= 23 && d.getSupportedModes() != null) {
            List<String> modes = new ArrayList<>();
            for (Display.Mode m : d.getSupportedModes())
                modes.add(m.getPhysicalWidth() + "x" + m.getPhysicalHeight() + "@" + round(m.getRefreshRate()) + "Hz");
            s.add("Supported modes", join(modes));
        }
        if (Build.VERSION.SDK_INT >= 24 && d.getHdrCapabilities() != null) {
            int[] hdr = d.getHdrCapabilities().getSupportedHdrTypes();
            s.add("HDR", hdr.length == 0 ? "Not supported" : hdrNames(hdr));
        }
        report.add(s);
    }

    private void collectBattery() {
        Section s = new Section("Battery");
        Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i != null) {
            int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            int health = i.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
            int plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);
            int temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
            int volt = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
            s.add("Charge level", (level >= 0 ? (level * 100 / scale) + " %" : "?"));
            s.add("Status", batteryStatus(status));
            s.add("Health", batteryHealth(health),
                    health == BatteryManager.BATTERY_HEALTH_GOOD ? "ok" :
                            (health == BatteryManager.BATTERY_HEALTH_DEAD
                                    || health == BatteryManager.BATTERY_HEALTH_OVERHEAT ? "bad" : "warn"));
            s.add("Power source", batteryPlugged(plugged));
            s.add("Technology", i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY));
            if (temp > 0) s.add("Temperature", (temp / 10.0) + " °C", temp >= 450 ? "bad" : "");
            if (volt > 0) s.add("Voltage", (volt >= 1000 ? (volt / 1000.0) + " V" : volt + " mV"));
        }
        BatteryManager bm = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
        if (bm != null && Build.VERSION.SDK_INT >= 21) {
            int cap = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            long counter = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            int current = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (cap > 0) s.add("Capacity (OS)", cap + " %");
            if (counter > 0) s.add("Charge counter", (counter / 1000) + " mAh");
            if (current != Integer.MIN_VALUE && current != 0)
                s.add("Current now", (current / 1000) + " mA");
            if (Build.VERSION.SDK_INT >= 34) {
                try {   // BATTERY_PROPERTY_CYCLE_COUNT isn't in the public SDK until later; read reflectively
                    java.lang.reflect.Field f = BatteryManager.class.getField("BATTERY_PROPERTY_CYCLE_COUNT");
                    int cycles = bm.getIntProperty(f.getInt(null));
                    if (cycles > 0) s.add("Charge cycles", cycles);
                } catch (Throwable ignore) {}
            }
        }
        report.add(s);
    }

    private void collectNetwork() {
        Section s = new Section("Network");
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null && Build.VERSION.SDK_INT >= 23) {
            Network n = cm.getActiveNetwork();
            NetworkCapabilities nc = n != null ? cm.getNetworkCapabilities(n) : null;
            if (nc != null) {
                String type = nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi"
                        : nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? "Mobile data"
                        : nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "Ethernet" : "Other";
                s.add("Active connection", type);
                if (Build.VERSION.SDK_INT >= 29) {
                    s.add("Downlink", nc.getLinkDownstreamBandwidthKbps() / 1000 + " Mbps");
                    s.add("Uplink", nc.getLinkUpstreamBandwidthKbps() / 1000 + " Mbps");
                }
            }
        }
        // Wi-Fi detail
        WifiManager wifi = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wifi != null && wifi.isWifiEnabled()) {
            WifiInfo wi = wifi.getConnectionInfo();
            if (wi != null) {
                String ssid = wi.getSSID();
                if (ssid != null) ssid = ssid.replace("\"", "");
                s.add("Wi-Fi SSID", ssid);
                s.add("Wi-Fi speed", wi.getLinkSpeed() + " Mbps");
                s.add("Signal (RSSI)", wi.getRssi() + " dBm");
                if (Build.VERSION.SDK_INT >= 21) s.add("Frequency", wi.getFrequency() + " MHz");
                s.add("BSSID (router MAC)", wi.getBSSID());
                s.add("Wi-Fi IP", Formatter.formatIpAddress(wi.getIpAddress()));
            }
        } else {
            s.add("Wi-Fi", "Off or not connected");
        }
        // IP addresses
        List<String> ips = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (!a.isLoopbackAddress())
                        ips.add(ni.getName() + ": " + a.getHostAddress().split("%")[0]);
                }
            }
        } catch (Exception ignore) {}
        if (!ips.isEmpty()) s.add("IP addresses", join(ips));
        report.add(s);
    }

    private void collectTelephony() {
        Section s = new Section("Mobile / SIM");
        TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        if (tm == null || tm.getPhoneType() == TelephonyManager.PHONE_TYPE_NONE) {
            s.add("Cellular", "No cellular hardware (Wi-Fi only device)");
            report.add(s);
            return;
        }
        s.add("Network operator", tm.getNetworkOperatorName());
        s.add("SIM operator", tm.getSimOperatorName());
        s.add("SIM country", tm.getSimCountryIso());
        s.add("Phone type", phoneType(tm.getPhoneType()));
        s.add("SIM state", simState(tm.getSimState()));
        try {
            s.add("Network type", networkType(tm.getDataNetworkType()));
        } catch (SecurityException e) {
            s.add("Network type", "needs phone permission");
        }
        s.add("Mobile data", String.valueOf(tm.isDataEnabled()));
        if (Build.VERSION.SDK_INT >= 23) s.add("SIM slots", tm.getPhoneCount());
        report.add(s);
    }

    private void collectCameras() {
        Section s = new Section("Cameras");
        CameraManager cmg = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        try {
            String[] ids = cmg.getCameraIdList();
            s.add("Camera count", ids.length);
            for (String id : ids) {
                CameraCharacteristics c = cmg.getCameraCharacteristics(id);
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                String face = facing == null ? "?" : (facing == CameraCharacteristics.LENS_FACING_FRONT ? "Front"
                        : facing == CameraCharacteristics.LENS_FACING_BACK ? "Back" : "External");
                StringBuilder sb = new StringBuilder();
                StreamConfigurationMap map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                if (map != null) {
                    Size max = null;
                    for (Size sz : map.getOutputSizes(android.graphics.ImageFormat.JPEG)) {
                        if (max == null || (long) sz.getWidth() * sz.getHeight() > (long) max.getWidth() * max.getHeight())
                            max = sz;
                    }
                    if (max != null) {
                        double mp = max.getWidth() * (double) max.getHeight() / 1_000_000.0;
                        sb.append(round(mp)).append(" MP (").append(max.getWidth()).append("x").append(max.getHeight()).append(")");
                    }
                }
                float[] foc = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
                if (foc != null && foc.length > 0) sb.append(", focal ").append(foc[0]).append("mm");
                float[] ap = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES);
                if (ap != null && ap.length > 0) sb.append(", f/").append(ap[0]);
                SizeF ss = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
                if (ss != null) sb.append(", sensor ").append(round(ss.getWidth())).append("x").append(round(ss.getHeight())).append("mm");
                Boolean flash = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(flash)) sb.append(", flash");
                s.add(face + " camera (id " + id + ")", sb.toString());
            }
        } catch (Exception e) {
            s.add("Cameras", "unavailable: " + e.getClass().getSimpleName());
        }
        report.add(s);
    }

    private void collectSensors() {
        Section s = new Section("Sensors");
        SensorManager sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        List<Sensor> list = sm.getSensorList(Sensor.TYPE_ALL);
        s.add("Sensor count", list.size());
        for (Sensor sen : list) {
            String extra = "by " + sen.getVendor();
            if (sen.getPower() > 0) extra += ", " + sen.getPower() + " mA";
            s.add(sen.getName(), extra);
        }
        report.add(s);
    }

    private void collectFeatures() {
        Section s = new Section("Hardware Features");
        PackageManager pm = getPackageManager();
        String[] interesting = {
                PackageManager.FEATURE_NFC, PackageManager.FEATURE_BLUETOOTH, PackageManager.FEATURE_BLUETOOTH_LE,
                PackageManager.FEATURE_WIFI, PackageManager.FEATURE_FINGERPRINT, PackageManager.FEATURE_CAMERA,
                PackageManager.FEATURE_CAMERA_FRONT, PackageManager.FEATURE_CAMERA_FLASH,
                PackageManager.FEATURE_SENSOR_COMPASS, PackageManager.FEATURE_SENSOR_ACCELEROMETER,
                PackageManager.FEATURE_SENSOR_GYROSCOPE, PackageManager.FEATURE_SENSOR_BAROMETER,
                PackageManager.FEATURE_SENSOR_PROXIMITY, PackageManager.FEATURE_SENSOR_LIGHT,
                PackageManager.FEATURE_SENSOR_HEART_RATE, PackageManager.FEATURE_LOCATION_GPS,
                PackageManager.FEATURE_TELEPHONY, PackageManager.FEATURE_USB_HOST, "android.hardware.strongbox_keystore"
        };
        String[] labels = {"NFC", "Bluetooth", "Bluetooth LE", "Wi-Fi", "Fingerprint", "Rear camera",
                "Front camera", "Camera flash", "Compass", "Accelerometer", "Gyroscope", "Barometer",
                "Proximity sensor", "Light sensor", "Heart rate", "GPS", "Telephony (calls)",
                "USB host (OTG)", "StrongBox secure chip"};
        for (int k = 0; k < interesting.length; k++) {
            boolean has = pm.hasSystemFeature(interesting[k]);
            s.add(labels[k], has ? "Yes" : "No", has ? "ok" : "");
        }
        report.add(s);
    }

    private void collectApps() {
        Section s = new Section("Installed Apps");
        PackageManager pm = getPackageManager();
        List<PackageInfo> all = pm.getInstalledPackages(0);
        int user = 0, system = 0;
        List<String> userApps = new ArrayList<>();
        for (PackageInfo pi : all) {
            boolean sys = pi.applicationInfo != null
                    && (pi.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (sys) system++;
            else {
                user++;
                String name = pi.applicationInfo != null ? pm.getApplicationLabel(pi.applicationInfo).toString() : pi.packageName;
                userApps.add(name + "  (" + pi.packageName + ")  v" + pi.versionName);
            }
        }
        s.add("Total packages", all.size());
        s.add("User-installed apps", user);
        s.add("System apps", system);
        Collections.sort(userApps, String.CASE_INSENSITIVE_ORDER);
        for (String a : userApps) s.add("•", a);
        report.add(s);
    }

    // ===================================================================== //
    //  RENDER
    // ===================================================================== //
    private void render() {
        container.removeAllViews();

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.addView(makeButton("Share report", v -> shareReport()));
        bar.addView(space());
        bar.addView(makeButton("Save file", v -> saveReport()));
        container.addView(bar);

        for (Section sec : report) {
            TextView h = new TextView(this);
            h.setText(sec.title);
            h.setTextSize(17);
            h.setTypeface(h.getTypeface(), android.graphics.Typeface.BOLD);
            h.setTextColor(0xFF1152A8);
            h.setPadding(0, dp(18), 0, dp(6));
            container.addView(h);

            View sep = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
            sep.setLayoutParams(lp);
            sep.setBackgroundColor(0xFFCCCCCC);
            container.addView(sep);

            for (String[] row : sec.rows) {
                TextView t = new TextView(this);
                String key = row[0], val = row[1], status = row[2];
                t.setText(fromHtml("<b>" + esc(key) + ":</b> " + esc(val)));
                t.setTextSize(14);
                t.setPadding(0, dp(3), 0, dp(3));
                if ("bad".equals(status)) t.setTextColor(0xFFC0271B);
                else if ("warn".equals(status)) t.setTextColor(0xFFA66300);
                else if ("ok".equals(status)) t.setTextColor(0xFF1A7F37);
                else t.setTextColor(0xFF202020);
                container.addView(t);
            }
        }
        TextView foot = new TextView(this);
        foot.setText("Device Info • generated on this device. Some values need permissions; tap Allow when asked.");
        foot.setTextSize(11);
        foot.setTextColor(0xFF888888);
        foot.setPadding(0, dp(24), 0, 0);
        container.addView(foot);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, "Refresh").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        menu.add(0, 2, 0, "Share");
        menu.add(0, 3, 0, "Save file");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case 1: buildAndShow(); return true;
            case 2: shareReport(); return true;
            case 3: saveReport(); return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // ===================================================================== //
    //  EXPORT
    // ===================================================================== //
    private String buildText() {
        StringBuilder sb = new StringBuilder();
        sb.append("DEVICE INFO REPORT\n").append(cap(Build.MANUFACTURER)).append(" ").append(Build.MODEL)
                .append("  |  Android ").append(Build.VERSION.RELEASE).append("\n").append(new Date()).append("\n");
        for (Section sec : report) {
            sb.append("\n==== ").append(sec.title).append(" ====\n");
            for (String[] row : sec.rows) sb.append(row[0]).append(": ").append(row[1]).append("\n");
        }
        return sb.toString();
    }

    private String buildHtml() {
        StringBuilder sb = new StringBuilder();
        sb.append("<!doctype html><html><head><meta charset='utf-8'>")
          .append("<meta name='viewport' content='width=device-width,initial-scale=1'>")
          .append("<title>Device Info</title><style>")
          .append("body{font-family:sans-serif;margin:0;background:#f6f7f9;color:#1d2330;font-size:14px}")
          .append("header{padding:16px}h1{font-size:20px;margin:0}")
          .append("section{background:#fff;border:1px solid #e3e6eb;border-radius:10px;margin:12px;padding:10px 14px}")
          .append("h2{font-size:16px;color:#1152a8;margin:0 0 8px}")
          .append("div.r{padding:4px 0;border-bottom:1px solid #f0f0f0}b{color:#333}")
          .append(".bad{color:#c0271b;font-weight:600}.warn{color:#a66300;font-weight:600}.ok{color:#1a7f37}")
          .append("</style></head><body><header><h1>Device Info: ")
          .append(esc(cap(Build.MANUFACTURER) + " " + Build.MODEL)).append("</h1><p>Android ")
          .append(esc(Build.VERSION.RELEASE)).append(" • ").append(new Date()).append("</p></header>");
        for (Section sec : report) {
            sb.append("<section><h2>").append(esc(sec.title)).append("</h2>");
            for (String[] row : sec.rows) {
                String cls = row[2].isEmpty() ? "" : " class='" + row[2] + "'";
                sb.append("<div class='r'><b>").append(esc(row[0])).append(":</b> <span")
                  .append(cls).append(">").append(esc(row[1])).append("</span></div>");
            }
            sb.append("</section>");
        }
        sb.append("</body></html>");
        return sb.toString();
    }

    private void shareReport() {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "Device Info - " + Build.MANUFACTURER + " " + Build.MODEL);
        i.putExtra(Intent.EXTRA_TEXT, buildText());
        startActivity(Intent.createChooser(i, "Share report"));
    }

    private void saveReport() {
        String name = "DeviceInfo-" + Build.MODEL.replaceAll("[^A-Za-z0-9]", "_");
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                saveToDownloads(name + ".html", "text/html", buildHtml());
                saveToDownloads(name + ".txt", "text/plain", buildText());
                toast("Saved to Downloads:\n" + name + ".html and .txt");
            } else {
                java.io.File dir = getExternalFilesDir(null);
                java.io.File f = new java.io.File(dir, name + ".html");
                try (java.io.FileWriter w = new java.io.FileWriter(f)) { w.write(buildHtml()); }
                toast("Saved to:\n" + f.getAbsolutePath());
            }
        } catch (Exception e) {
            toast("Could not save: " + e.getMessage());
        }
    }

    private void saveToDownloads(String name, String mime, String content) throws Exception {
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
        cv.put(MediaStore.Downloads.MIME_TYPE, mime);
        cv.put(MediaStore.Downloads.IS_PENDING, 1);
        Uri coll = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        Uri uri = getContentResolver().insert(coll, cv);
        if (uri == null) throw new Exception("insert failed");
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            os.write(content.getBytes("UTF-8"));
        }
        cv.clear();
        cv.put(MediaStore.Downloads.IS_PENDING, 0);
        getContentResolver().update(uri, cv, null, null);
    }

    // ===================================================================== //
    //  HELPERS
    // ===================================================================== //
    private boolean isRooted() {
        String[] paths = {"/system/app/Superuser.apk", "/sbin/su", "/system/bin/su", "/system/xbin/su",
                "/data/local/xbin/su", "/data/local/bin/su", "/system/sd/xbin/su", "/system/bin/failsafe/su",
                "/data/local/su", "/su/bin/su", "/system/bin/magisk"};
        for (String p : paths) if (new java.io.File(p).exists()) return true;
        String tags = Build.TAGS;
        return tags != null && tags.contains("test-keys");
    }

    private Button makeButton(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b.setLayoutParams(lp);
        return b;
    }

    private View space() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(10), 1));
        return v;
    }

    @SuppressWarnings("deprecation")
    private CharSequence fromHtml(String s) {
        if (Build.VERSION.SDK_INT >= 24) return android.text.Html.fromHtml(s, android.text.Html.FROM_HTML_MODE_LEGACY);
        return android.text.Html.fromHtml(s);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
    private static String after(String line) { int i = line.indexOf(':'); return i < 0 ? line : line.substring(i + 1).trim(); }
    private static String readFile(String path) {
        try (BufferedReader r = new BufferedReader(new FileReader(path))) { return r.readLine(); }
        catch (Exception e) { return null; }
    }
    private static String join(Object[] a) {
        if (a == null || a.length == 0) return "-";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) { if (i > 0) sb.append(", "); sb.append(a[i]); }
        return sb.toString();
    }
    private static String join(List<String> a) { return join(a.toArray()); }
    private static String cap(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
    private static String round(double d) { return new DecimalFormat("#.##").format(d); }
    private static String pct(long part, long total) { return total <= 0 ? "?" : (part * 100 / total) + "%"; }
    private String bytes(long b) {
        if (b <= 0) return "0 B";
        String[] u = {"B", "KB", "MB", "GB", "TB"};
        int i = (int) (Math.log10(b) / Math.log10(1024));
        if (i >= u.length) i = u.length - 1;
        return new DecimalFormat("#.##").format(b / Math.pow(1024, i)) + " " + u[i];
    }
    private static String fmtDuration(long sec) {
        long d = sec / 86400, h = (sec % 86400) / 3600, m = (sec % 3600) / 60;
        return d + "d " + h + "h " + m + "m";
    }
    private static String densityBucket(int dpi) {
        if (dpi <= 120) return "ldpi"; if (dpi <= 160) return "mdpi"; if (dpi <= 240) return "hdpi";
        if (dpi <= 320) return "xhdpi"; if (dpi <= 480) return "xxhdpi"; return "xxxhdpi";
    }
    private static String hdrNames(int[] t) {
        List<String> l = new ArrayList<>();
        for (int x : t) l.add(x == 1 ? "Dolby Vision" : x == 2 ? "HDR10" : x == 3 ? "HLG" : x == 4 ? "HDR10+" : "type" + x);
        return join(l);
    }
    private static String batteryStatus(int s) {
        switch (s) {
            case BatteryManager.BATTERY_STATUS_CHARGING: return "Charging";
            case BatteryManager.BATTERY_STATUS_DISCHARGING: return "Discharging";
            case BatteryManager.BATTERY_STATUS_FULL: return "Full";
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: return "Not charging";
            default: return "Unknown";
        }
    }
    private static String batteryHealth(int h) {
        switch (h) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return "Good";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "Overheating";
            case BatteryManager.BATTERY_HEALTH_DEAD: return "Dead";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "Over voltage";
            case BatteryManager.BATTERY_HEALTH_COLD: return "Cold";
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: return "Failure";
            default: return "Unknown";
        }
    }
    private static String batteryPlugged(int p) {
        switch (p) {
            case BatteryManager.BATTERY_PLUGGED_AC: return "AC charger";
            case BatteryManager.BATTERY_PLUGGED_USB: return "USB";
            case BatteryManager.BATTERY_PLUGGED_WIRELESS: return "Wireless";
            case 0: return "On battery";
            default: return "Unknown";
        }
    }
    private static String phoneType(int t) {
        switch (t) {
            case TelephonyManager.PHONE_TYPE_GSM: return "GSM";
            case TelephonyManager.PHONE_TYPE_CDMA: return "CDMA";
            case TelephonyManager.PHONE_TYPE_SIP: return "SIP";
            default: return "None";
        }
    }
    private static String simState(int s) {
        switch (s) {
            case TelephonyManager.SIM_STATE_READY: return "Ready";
            case TelephonyManager.SIM_STATE_ABSENT: return "No SIM";
            case TelephonyManager.SIM_STATE_PIN_REQUIRED: return "PIN required";
            case TelephonyManager.SIM_STATE_PUK_REQUIRED: return "PUK required";
            case TelephonyManager.SIM_STATE_NETWORK_LOCKED: return "Network locked";
            default: return "Unknown";
        }
    }
    private static String networkType(int t) {
        switch (t) {
            case TelephonyManager.NETWORK_TYPE_LTE: return "4G LTE";
            case TelephonyManager.NETWORK_TYPE_NR: return "5G NR";
            case TelephonyManager.NETWORK_TYPE_HSPAP: case TelephonyManager.NETWORK_TYPE_HSPA: return "3G HSPA";
            case TelephonyManager.NETWORK_TYPE_UMTS: return "3G UMTS";
            case TelephonyManager.NETWORK_TYPE_EDGE: return "2G EDGE";
            case TelephonyManager.NETWORK_TYPE_GPRS: return "2G GPRS";
            case TelephonyManager.NETWORK_TYPE_UNKNOWN: return "Unknown";
            default: return "Type " + t;
        }
    }
}
