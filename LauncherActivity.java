package com.minimal.carlauncher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LauncherActivity extends Activity implements LocationListener {

    private static final int REQ_LOCATION = 1001;

    // Paquetes comunes de radio FM y musica nativa en radios chinas (FYT, Allwinner, MTK, Topway)
    private static final String[] KNOWN_RADIO_PACKAGES = {
            "com.syu.radio",
            "com.ts.MainUI",
            "com.tw.radio",
            "com.microntek.radio",
            "com.car.radio",
            "com.android.fmradio",
            "com.syu.music",
            "com.microntek.music",
            "com.tw.music",
            "com.android.music",
            "com.google.android.apps.youtube.music",
            "com.spotify.music"
    };

    private static final String[] KNOWN_NAV_PACKAGES = {
            "com.waze",
            "com.google.android.apps.maps",
            "com.google.android.apps.mapslite",
            "com.here.app.maps",
            "net.osmand"
    };

    private TextView tvClock;
    private TextView tvDate;
    private TextView tvSpeed;
    private TextView tvGpsStatus;
    private TextView tvTrackTitle;
    private TextView tvTrackArtist;
    private ImageButton btnPlayPause;

    private View drawerOverlay;
    private GridView gridApps;
    private AppsAdapter appsAdapter;

    private AudioManager audioManager;
    private LocationManager locationManager;
    private boolean isPlayingFallback = false;
    private boolean appsLoaded = false;
    private final List<AppItem> installedApps = new ArrayList<>();

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService bgExecutor = Executors.newSingleThreadExecutor();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("EEEE, d MMM", Locale.getDefault());

    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            Date now = new Date();
            tvClock.setText(timeFormat.format(now));
            tvDate.setText(capitalizeFirst(dateFormat.format(now)));
            long msToNextMinute = 60000L - (System.currentTimeMillis() % 60000L);
            clockHandler.postDelayed(this, Math.max(1000L, msToNextMinute));
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            appsLoaded = false;
            if (drawerOverlay.getVisibility() == View.VISIBLE) {
                loadAppsAsync();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN
        );
        setContentView(R.layout.activity_launcher);

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        initViews();
        registerPackageEvents();
        loadAppsAsync();
    }

    private void initViews() {
        tvClock = findViewById(R.id.tv_clock);
        tvDate = findViewById(R.id.tv_date);
        tvSpeed = findViewById(R.id.tv_speed);
        tvGpsStatus = findViewById(R.id.tv_gps_status);
        tvTrackTitle = findViewById(R.id.tv_track_title);
        tvTrackArtist = findViewById(R.id.tv_track_artist);
        btnPlayPause = findViewById(R.id.btn_play_pause);

        drawerOverlay = findViewById(R.id.drawer_overlay);
        gridApps = findViewById(R.id.grid_apps);
        appsAdapter = new AppsAdapter(this);
        gridApps.setAdapter(appsAdapter);

        gridApps.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                AppItem item = appsAdapter.getItem(position);
                launchApp(item);
                closeDrawer();
            }
        });

        findViewById(R.id.btn_prev).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
            }
        });

        btnPlayPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
                isPlayingFallback = !isPlayingFallback;
                updatePlayPauseIcon(isPlayingFallback);
            }
        });

        findViewById(R.id.btn_next).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT);
            }
        });

        View btnRadio = findViewById(R.id.btn_radio);
        btnRadio.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPinnedOrKnownApp(PrefsHelper.KEY_RADIO_PKG, KNOWN_RADIO_PACKAGES, "Radio / Musica");
            }
        });
        btnRadio.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showAppPickerDialog(PrefsHelper.KEY_RADIO_PKG, "Elegir app de Radio / Musica");
                return true;
            }
        });

        View btnNav = findViewById(R.id.btn_nav);
        btnNav.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPinnedOrKnownApp(PrefsHelper.KEY_NAV_PKG, KNOWN_NAV_PACKAGES, "Navegacion");
            }
        });
        btnNav.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showAppPickerDialog(PrefsHelper.KEY_NAV_PKG, "Elegir app de Navegacion");
                return true;
            }
        });

        findViewById(R.id.btn_apps).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDrawer();
            }
        });

        findViewById(R.id.btn_close_drawer).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawer();
            }
        });

        findViewById(R.id.btn_settings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_SETTINGS));
                } catch (Throwable ignored) {
                }
            }
        });

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            MediaNotificationListener.setTrackListener(new MediaNotificationListener.TrackListener() {
                @Override
                public void onTrackChanged(final String title, final String artist, final boolean isPlaying) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (title != null && !title.isEmpty()) {
                                tvTrackTitle.setText(title);
                                tvTrackArtist.setText(artist != null && !artist.isEmpty() ? artist : getString(R.string.media_playing));
                            } else {
                                tvTrackTitle.setText(R.string.media_default_title);
                                tvTrackArtist.setText(R.string.media_default_subtitle);
                            }
                            isPlayingFallback = isPlaying;
                            updatePlayPauseIcon(isPlaying);
                        }
                    });
                }
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        clockHandler.removeCallbacks(clockTick);
        clockHandler.post(clockTick);
        startGpsUpdates();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            MediaNotificationListener.queryActiveSession(this);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        clockHandler.removeCallbacks(clockTick);
        stopGpsUpdates();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(packageReceiver);
        } catch (Throwable ignored) {
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            MediaNotificationListener.setTrackListener(null);
        }
        appsAdapter.shutdown();
        bgExecutor.shutdownNow();
    }

    @Override
    public void onBackPressed() {
        if (drawerOverlay.getVisibility() == View.VISIBLE) {
            closeDrawer();
        }
        // Como launcher principal, no salimos de la pantalla Home con Back
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        closeDrawer();
    }

    private void openDrawer() {
        if (!appsLoaded) {
            loadAppsAsync();
        }
        drawerOverlay.setVisibility(View.VISIBLE);
    }

    private void closeDrawer() {
        if (drawerOverlay.getVisibility() == View.VISIBLE) {
            drawerOverlay.setVisibility(View.GONE);
        }
    }

    private void loadAppsAsync() {
        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                PackageManager pm = getPackageManager();
                Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
                mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

                List<ResolveInfo> infos = pm.queryIntentActivities(mainIntent, 0);
                final List<AppItem> result = new ArrayList<>(infos.size());
                String selfPkg = getPackageName();

                for (ResolveInfo info : infos) {
                    String pkg = info.activityInfo.packageName;
                    if (selfPkg.equals(pkg)) continue;
                    CharSequence labelSeq = info.loadLabel(pm);
                    String label = labelSeq != null ? labelSeq.toString() : pkg;
                    result.add(new AppItem(label, pkg, info.activityInfo.name));
                }

                Collections.sort(result, new Comparator<AppItem>() {
                    @Override
                    public int compare(AppItem a, AppItem b) {
                        return a.label.compareToIgnoreCase(b.label);
                    }
                });

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        installedApps.clear();
                        installedApps.addAll(result);
                        appsAdapter.setApps(result);
                        appsLoaded = true;
                    }
                });
            }
        });
    }

    private void launchApp(AppItem item) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setClassName(item.packageName, item.activityName);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, "No se pudo abrir " + item.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void openPinnedOrKnownApp(String prefKey, String[] fallbacks, String titleForPicker) {
        PackageManager pm = getPackageManager();
        String pinned = PrefsHelper.getPinnedPackage(this, prefKey);
        if (pinned != null) {
            Intent launch = pm.getLaunchIntentForPackage(pinned);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launch);
                return;
            }
        }
        for (String pkg : fallbacks) {
            Intent launch = pm.getLaunchIntentForPackage(pkg);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launch);
                return;
            }
        }
        showAppPickerDialog(prefKey, "Asignar app de " + titleForPicker);
    }

    private void showAppPickerDialog(final String prefKey, String dialogTitle) {
        if (installedApps.isEmpty()) {
            Toast.makeText(this, "Cargando aplicaciones...", Toast.LENGTH_SHORT).show();
            return;
        }
        final String[] names = new String[installedApps.size()];
        for (int i = 0; i < installedApps.size(); i++) {
            names[i] = installedApps.get(i).label;
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(dialogTitle)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        AppItem chosen = installedApps.get(which);
                        PrefsHelper.setPinnedPackage(LauncherActivity.this, prefKey, chosen.packageName);
                        Toast.makeText(LauncherActivity.this, chosen.label + " asignada", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void sendMediaKey(int keyCode) {
        if (audioManager == null) return;
        long eventTime = SystemClock.uptimeMillis();
        KeyEvent down = new KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0);
        KeyEvent up = new KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0);
        audioManager.dispatchMediaKeyEvent(down);
        audioManager.dispatchMediaKeyEvent(up);
    }

    private void updatePlayPauseIcon(boolean playing) {
        btnPlayPause.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    private void startGpsUpdates() {
        if (locationManager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                tvGpsStatus.setText(R.string.gps_no_permission);
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQ_LOCATION);
                return;
            }
        }
        try {
            if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                tvGpsStatus.setText(R.string.gps_disabled);
                return;
            }
            tvGpsStatus.setText(R.string.gps_searching);
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this);
        } catch (Throwable t) {
            tvGpsStatus.setText(R.string.gps_disabled);
        }
    }

    private void stopGpsUpdates() {
        if (locationManager == null) return;
        try {
            locationManager.removeUpdates(this);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startGpsUpdates();
        }
    }

    @Override
    public void onLocationChanged(Location location) {
        if (location == null) return;
        tvGpsStatus.setText(R.string.gps_active);
        int kmh = 0;
        if (location.hasSpeed()) {
            float rawKmh = location.getSpeed() * 3.6f;
            kmh = rawKmh < 2.0f ? 0 : Math.round(rawKmh);
        }
        tvSpeed.setText(String.valueOf(kmh));
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override
    public void onProviderEnabled(String provider) {
        startGpsUpdates();
    }

    @Override
    public void onProviderDisabled(String provider) {
        tvSpeed.setText("0");
        tvGpsStatus.setText(R.string.gps_disabled);
    }

    private void registerPackageEvents() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addDataScheme("package");
        registerReceiver(packageReceiver, filter);
    }

    private String capitalizeFirst(String text) {
        if (text == null || text.isEmpty()) return "";
        return text.substring(0, 1).toUpperCase(Locale.getDefault()) + text.substring(1);
    }
}
