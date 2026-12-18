package com.benaderh.qhw;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import java.io.IOException;
import java.util.List;

public class MainActivity extends Activity {
    private static final int PAGES = 604;

    private QuranDb db;
    private SharedPreferences prefs;
    private Typeface hafs, warsh;
    private PageView pageView;
    private Button riwayaButton, suraButton, pageButton, nightButton;
    private LinearLayout root, bar;
    private ScrollView scroll;
    private GestureDetector gestures;
    private boolean night;
    private String riwaya;
    private int page;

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
        prefs = getSharedPreferences("qhw", MODE_PRIVATE);
        riwaya = prefs.getString("riwaya", "hafs");
        page = prefs.getInt("page", 1);
        night = prefs.getBoolean("night", false);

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
                        toggleBar(e.getRawY());
                        return true;
                    }

                    @Override
                    public boolean onFling(MotionEvent start, MotionEvent end, float vx, float vy) {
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

        setContentView(root);
        refresh();
        applyOrientation();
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
        for (Button b : new Button[]{riwayaButton, suraButton, pageButton, nightButton}) {
            b.setTextColor(night ? 0xFFFFFFFF : 0xFF000000);
            b.setBackgroundTintList(ColorStateList.valueOf(night ? 0xFF222222 : 0xFFE0E0E0));
        }
        nightButton.setText(night ? "نهاري" : "ليلي");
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
        pageView.show(db.page(riwaya, page), page, isHafs ? hafs : warsh, night);
        if (scroll != null) scroll.scrollTo(0, 0);
        applySystemBars();
        prefs.edit().putString("riwaya", riwaya).putInt("page", page)
                .putBoolean("night", night).apply();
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
