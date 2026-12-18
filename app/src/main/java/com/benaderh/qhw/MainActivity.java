package com.benaderh.qhw;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.text.style.ForegroundColorSpan;
import android.text.Spanned;
import android.text.SpannableString;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.OrientationEventListener;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import java.io.IOException;
import java.util.List;

public class MainActivity extends Activity {
    private static final int PAGES = 604;

    private QuranDb db;
    private SharedPreferences prefs;
    private Typeface hafs, warsh, hafsNd, hafsDo, warshNd, warshDo;
    private PageView pageView;
    private Button riwayaButton, suraButton, pageButton, nightButton, tajweedButton;
    private LinearLayout root, bar;
    private ScrollView scroll;
    private GestureDetector gestures;
    private boolean night;
    private boolean tajweed;
    private String riwaya;
    private int page;
    private RotateButton rotateButton;
    private OrientationEventListener sensor;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideRotate = () -> rotateButton.setVisibility(View.GONE);
    private boolean physicalLandscape;
    private boolean lastMismatch;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // l'ecran reste allume pendant la lecture
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try {
            db = new QuranDb(this);
        } catch (IOException e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        hafs = Typeface.createFromAsset(getAssets(), "hafs.ttf");
        warsh = Typeface.createFromAsset(getAssets(), "warsh.ttf");
        // polices sans / avec seulement l'alif poignard, pour la colorer a part
        hafsNd = Typeface.createFromAsset(getAssets(), "hafs_nd.ttf");
        hafsDo = Typeface.createFromAsset(getAssets(), "hafs_do.ttf");
        warshNd = Typeface.createFromAsset(getAssets(), "warsh_nd.ttf");
        warshDo = Typeface.createFromAsset(getAssets(), "warsh_do.ttf");
        prefs = getSharedPreferences("qhw", MODE_PRIVATE);
        riwaya = prefs.getString("riwaya", "hafs");
        page = prefs.getInt("page", 1);
        night = prefs.getBoolean("night", false);
        tajweed = prefs.getBoolean("tajweed", true);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);

        bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        riwayaButton = button(bar);
        riwayaButton.setOnClickListener(v -> {
            riwaya = riwaya.equals("hafs") ? "warsh" : "hafs";
            refresh();
        });
        suraButton = button(bar);
        suraButton.setText("السور");
        suraButton.setOnClickListener(v -> chooseSura());
        pageButton = button(bar);
        pageButton.setOnClickListener(v -> choosePage());
        nightButton = button(bar);
        nightButton.setOnClickListener(v -> {
            night = !night;
            refresh();
        });
        tajweedButton = button(bar);
        tajweedButton.setOnClickListener(v -> {
            tajweed = !tajweed;
            refresh();
        });
        tajweedButton.setOnLongClickListener(v -> {
            showLegend();
            return true;
        });
        root.addView(bar);

        pageView = new PageView(this);
        gestures = new GestureDetector(this,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onSingleTapUp(MotionEvent e) {
                        if (onRotateButton(e)) return true;
                        toggleBar(e.getRawY());
                        return true;
                    }

                    @Override
                    public boolean onFling(MotionEvent start, MotionEvent end, float vx, float vy) {
                        if (onRotateButton(start)) return false;
                        if (Math.abs(vx) <= Math.abs(vy)) return false;
                        go(vx > 0 ? page + 1 : page - 1);
                        return true;
                    }
                });
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(pageView, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        FrameLayout frame = new FrameLayout(this);
        frame.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        float density = getResources().getDisplayMetrics().density;
        int size = Math.round(56 * density);
        int margin = Math.round(20 * density);
        FrameLayout.LayoutParams rotateParams = new FrameLayout.LayoutParams(
                size, size, Gravity.BOTTOM | Gravity.END);
        rotateParams.setMargins(margin, margin, margin, margin * 2);
        rotateButton = new RotateButton(this);
        rotateButton.setVisibility(View.GONE);
        rotateButton.setOnClickListener(v -> {
            handler.removeCallbacks(hideRotate);
            rotateButton.setVisibility(View.GONE);
            setRequestedOrientation(physicalLandscape
                    ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    : ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
        });
        frame.addView(rotateButton, rotateParams);
        setContentView(frame);
        sensor = new OrientationEventListener(this) {
            @Override
            public void onOrientationChanged(int degrees) {
                onSensor(degrees);
            }
        };
        syncOrientationLock();
        refresh();
        applyOrientation();
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncOrientationLock();
        if (sensor != null && sensor.canDetectOrientation()) sensor.enable();
    }

    @Override
    protected void onPause() {
        if (sensor != null) sensor.disable();
        handler.removeCallbacks(hideRotate);
        super.onPause();
    }

    private boolean autoRotate() {
        return Settings.System.getInt(getContentResolver(),
                Settings.System.ACCELEROMETER_ROTATION, 0) == 1;
    }

    /**
     * Rotation automatique active : le systeme tourne l'ecran seul.
     * Sinon l'orientation est verrouillee et un bouton de confirmation propose de tourner,
     * dans les deux sens (le bouton du systeme est cache par le mode plein ecran).
     */
    private void syncOrientationLock() {
        if (rotateButton == null) return;
        if (autoRotate()) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            rotateButton.setVisibility(View.GONE);
        } else if (getRequestedOrientation() == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
            setRequestedOrientation(landscape()
                    ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    : ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
        }
    }

    private void onSensor(int degrees) {
        if (degrees == OrientationEventListener.ORIENTATION_UNKNOWN || rotateButton == null) return;
        if (getRequestedOrientation() == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) return;
        boolean land = (degrees >= 65 && degrees <= 115) || (degrees >= 245 && degrees <= 295);
        boolean port = degrees <= 25 || degrees >= 335 || (degrees >= 155 && degrees <= 205);
        if (!land && !port) return;
        physicalLandscape = land;
        boolean mismatch = land != landscape();
        if (mismatch && !lastMismatch) {
            rotateButton.setTarget(land);
            rotateButton.setVisibility(View.VISIBLE);
            handler.removeCallbacks(hideRotate);
            handler.postDelayed(hideRotate, 8000);
        } else if (!mismatch) {
            handler.removeCallbacks(hideRotate);
            rotateButton.setVisibility(View.GONE);
        }
        lastMismatch = mismatch;
    }

    private boolean onRotateButton(MotionEvent e) {
        if (rotateButton == null || rotateButton.getVisibility() != View.VISIBLE) return false;
        int[] position = new int[2];
        rotateButton.getLocationOnScreen(position);
        return e.getRawX() >= position[0] && e.getRawX() <= position[0] + rotateButton.getWidth()
                && e.getRawY() >= position[1] && e.getRawY() <= position[1] + rotateButton.getHeight();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (gestures != null) gestures.onTouchEvent(event);
        return super.dispatchTouchEvent(event);
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        applyOrientation();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && root != null) applySystemBars();
    }

    private boolean landscape() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    /** En paysage : plein ecran. Un toucher sur la page affiche ou cache les boutons. */
    private void applyOrientation() {
        bar.setVisibility(landscape() ? View.GONE : View.VISIBLE);
        applySystemBars();
        pageView.requestLayout();
        scroll.scrollTo(0, 0);
    }

    private void applySystemBars() {
        int flags = View.SYSTEM_UI_FLAG_VISIBLE;
        if (landscape()) {
            flags = View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        } else if (!night && android.os.Build.VERSION.SDK_INT >= 23) {
            flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private void toggleBar(float rawY) {
        if (!landscape()) return;
        if (bar.getVisibility() == View.VISIBLE) {
            int[] position = new int[2];
            bar.getLocationOnScreen(position);
            if (rawY <= position[1] + bar.getHeight()) return; // toucher sur un bouton
            bar.setVisibility(View.GONE);
        } else {
            bar.setVisibility(View.VISIBLE);
        }
    }

    private void applyColors() {
        int background = night ? 0xFF000000 : 0xFFFFFDF7;
        root.setBackgroundColor(background);
        getWindow().setStatusBarColor(background);
        for (Button b : new Button[]{riwayaButton, suraButton, pageButton, nightButton, tajweedButton}) {
            b.setTextColor(night ? 0xFFFFFFFF : 0xFF000000);
            b.setBackgroundTintList(ColorStateList.valueOf(night ? 0xFF222222 : 0xFFE0E0E0));
        }
        nightButton.setText(night ? "نهاري" : "ليلي");
        tajweedButton.setText(tajweed ? "بلا ألوان" : "ألوان");
    }

    private Button button(LinearLayout bar) {
        Button b = new Button(this);
        b.setAllCaps(false);
        bar.addView(b);
        return b;
    }

    private void go(int newPage) {
        page = Math.max(1, Math.min(PAGES, newPage));
        refresh();
    }

    private void refresh() {
        boolean isHafs = riwaya.equals("hafs");
        riwayaButton.setText(isHafs ? "حفص" : "ورش");
        pageButton.setText("صفحة " + page);
        applyColors();
        pageView.show(db.page(riwaya, page), page, isHafs ? hafs : warsh,
                isHafs ? hafsNd : warshNd, isHafs ? hafsDo : warshDo, night, tajweed);
        if (scroll != null) scroll.scrollTo(0, 0);
        applySystemBars();
        prefs.edit().putString("riwaya", riwaya).putInt("page", page)
                .putBoolean("night", night).putBoolean("tajweed", tajweed).apply();
    }

    private void showLegend() {
        String[][] rows = {
                {"6", "مد لازم: 6 حركات"},
                {"4", "مد مشبع: 6 حركات"},
                {"3", "مد 2 أو 4 أو 6 جوازًا"},
                {"2", "مد حركتان"},
                {"g", "إخفاء ومواقع الغنة"},
                {"w", "إدغام وما لا يلفظ"},
                {"t", "تفخيم"},
                {"k", "قلقلة"},
        };
        StringBuilder all = new StringBuilder();
        for (String[] r : rows) all.append("●  ").append(r[1]).append('\n');
        SpannableString legend = new SpannableString(all.toString().trim());
        int start = 0;
        for (String[] r : rows) {
            legend.setSpan(new ForegroundColorSpan(PageView.colorOf(r[0].charAt(0), night)),
                    start, start + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            start += r[1].length() + 4;
        }
        TextView view = new TextView(this);
        view.setText(legend);
        view.setTextSize(18);
        view.setPadding(48, 32, 48, 8);
        view.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        new AlertDialog.Builder(this).setTitle("ألوان التجويد").setView(view).show();
    }

    private void chooseSura() {
        List<QuranDb.Sura> suras = db.suras(riwaya);
        String[] names = new String[suras.size()];
        for (int i = 0; i < names.length; i++) names[i] = (i + 1) + " - " + suras.get(i).name;
        new AlertDialog.Builder(this)
                .setItems(names, (dialog, i) -> go(suras.get(i).page))
                .show();
    }

    private void choosePage() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint("1 - " + PAGES);
        new AlertDialog.Builder(this)
                .setTitle("الذهاب إلى صفحة")
                .setView(input)
                .setPositiveButton("موافق", (dialog, which) -> {
                    try {
                        go(Integer.parseInt(input.getText().toString().trim()));
                    } catch (NumberFormatException ignored) {
                        // saisie vide ou invalide : on reste sur la page
                    }
                })
                .show();
    }
}
