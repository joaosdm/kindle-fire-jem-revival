package com.projeto.carlauncher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GamesActivity extends Activity implements View.OnClickListener {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_MD = 1;
    private static final int FILTER_GBA = 2;
    private static final int FILTER_GB = 3;

    private static final String RETROARCH_PKG = "com.retroarch";
    private static final String RETROARCH_ACT = "com.retroarch.browser.retroactivity.RetroActivityFuture";
    private static final String RETROARCH_CFG = "/sdcard/Android/data/com.retroarch/files/retroarch.cfg";
    private static final String CORES_DIR = "/data/data/com.retroarch/cores/";

    private static final class GameAction {
        static final int BACK = 0;
        static final int OPEN_RETROARCH = 1;
        static final int FILTER = 2;
        static final int PLAY = 3;

        final int type;
        final int filter;
        final File romFile;

        GameAction(int type, int filter, File romFile) {
            this.type = type;
            this.filter = filter;
            this.romFile = romFile;
        }
    }

    private LinearLayout tabsRow;
    private LinearLayout gridContainer;
    private int activeFilter = FILTER_ALL;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersiveMode();
        setContentView(buildLayout());
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersiveMode();
        renderTabs();
        populateGames();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyImmersiveMode();
        }
    }

    private void applyImmersiveMode() {
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            );
        }
    }

    @Override
    public void onClick(View v) {
        Object tag = v.getTag();
        if (!(tag instanceof GameAction)) return;
        GameAction action = (GameAction) tag;
        if (action.type == GameAction.BACK) {
            finish();
        } else if (action.type == GameAction.OPEN_RETROARCH) {
            Intent launch = getPackageManager().getLaunchIntentForPackage(RETROARCH_PKG);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launch);
            } else {
                Toast.makeText(this, "RetroArch não encontrado", Toast.LENGTH_SHORT).show();
            }
        } else if (action.type == GameAction.FILTER) {
            activeFilter = action.filter;
            renderTabs();
            populateGames();
        } else if (action.type == GameAction.PLAY && action.romFile != null) {
            launchRomDirectly(action.romFile);
        }
    }

    private void launchRomDirectly(File rom) {
        String low = rom.getName().toLowerCase(Locale.US);
        String coreName;
        if (low.endsWith(".gba")) {
            coreName = "mgba_libretro_android.so";
        } else if (low.endsWith(".bin") || low.endsWith(".md") || low.endsWith(".gen") || low.endsWith(".smd")) {
            coreName = "genesis_plus_gx_libretro_android.so";
        } else {
            coreName = "gambatte_libretro_android.so";
        }

        Intent it = new Intent();
        it.setComponent(new ComponentName(RETROARCH_PKG, RETROARCH_ACT));
        it.putExtra("ROM", rom.getAbsolutePath());
        it.putExtra("LIBRETRO", CORES_DIR + coreName);
        it.putExtra("CONFIGFILE", RETROARCH_CFG);
        it.putExtra("IME", "com.android.inputmethod.latin/.LatinIME");
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(it);
        } catch (Exception e) {
            Toast.makeText(this, "Não foi possível abrir no RetroArch", Toast.LENGTH_SHORT).show();
        }
    }

    private View buildLayout() {
        Typeface rounded = UiIcons.getRoundedTypeface(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(28), dp(18), dp(28), dp(16));
        root.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF090D16, 0xFF1A1330, 0xFF0B0F17}
        ));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView backBtn = makePill("← Início", 0xFF161D29, true);
        backBtn.setTag(new GameAction(GameAction.BACK, 0, null));
        backBtn.setOnClickListener(this);
        header.addView(backBtn);

        TextView title = new TextView(this);
        title.setText("Jogos Retrô");
        title.setTextColor(0xFFF8FAFC);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(rounded, Typeface.BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        tLp.leftMargin = dp(16);
        title.setLayoutParams(tLp);
        header.addView(title);

        TextView raBtn = makePill("Menu RetroArch", 0xFF161D29, true);
        raBtn.setTag(new GameAction(GameAction.OPEN_RETROARCH, 0, null));
        raBtn.setOnClickListener(this);
        header.addView(raBtn);

        root.addView(header);

        tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        tbLp.topMargin = dp(12);
        tbLp.bottomMargin = dp(12);
        tabsRow.setLayoutParams(tbLp);
        root.addView(tabsRow);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ));
        gridContainer = new LinearLayout(this);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(gridContainer);
        root.addView(scroll);

        return root;
    }

    private void renderTabs() {
        if (tabsRow == null) return;
        tabsRow.removeAllViews();
        String[] labels = new String[]{"Todos", "Mega Drive", "Game Boy Advance", "Game Boy / Color"};
        int[] filters = new int[]{FILTER_ALL, FILTER_MD, FILTER_GBA, FILTER_GB};
        for (int i = 0; i < labels.length; i++) {
            boolean sel = (activeFilter == filters[i]);
            TextView tab = makePill(labels[i], sel ? 0xFF8B5CF6 : 0xFF161D29, !sel);
            tab.setTag(new GameAction(GameAction.FILTER, filters[i], null));
            tab.setOnClickListener(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.rightMargin = dp(10);
            tab.setLayoutParams(lp);
            tabsRow.addView(tab);
        }
    }

    private int classifyRom(File rom) {
        String low = rom.getName().toLowerCase(Locale.US);
        if (low.endsWith(".gba")) return FILTER_GBA;
        if (low.endsWith(".bin") || low.endsWith(".md") || low.endsWith(".gen") || low.endsWith(".smd")) {
            return FILTER_MD;
        }
        return FILTER_GB;
    }

    private String getConsoleLabel(int cat) {
        if (cat == FILTER_MD) return "MEGA DRIVE";
        if (cat == FILTER_GBA) return "GBA";
        return "GBC";
    }

    private int getConsoleColor(int cat) {
        if (cat == FILTER_MD) return 0xFFEF4444;
        if (cat == FILTER_GBA) return 0xFF8B5CF6;
        return 0xFF10B981;
    }

    private void populateGames() {
        if (gridContainer == null) return;
        gridContainer.removeAllViews();

        List<File> all = BookRepository.listRoms();
        List<File> filtered = new ArrayList<File>();
        for (int i = 0; i < all.size(); i++) {
            File f = all.get(i);
            if (activeFilter == FILTER_ALL || classifyRom(f) == activeFilter) {
                filtered.add(f);
            }
        }

        if (filtered.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Nenhum jogo encontrado em /sdcard/ROMs/");
            empty.setTextColor(0xFF94A3B8);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            empty.setPadding(dp(12), dp(24), dp(12), dp(24));
            gridContainer.addView(empty);
            return;
        }

        int cols = 4;
        for (int i = 0; i < filtered.size(); i += cols) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            rLp.bottomMargin = dp(14);
            row.setLayoutParams(rLp);

            for (int c = 0; c < cols; c++) {
                int idx = i + c;
                if (idx < filtered.size()) {
                    row.addView(createGameCard(filtered.get(idx), c < cols - 1));
                } else {
                    View spacer = new View(this);
                    LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, dp(10), 1f);
                    if (c < cols - 1) spLp.rightMargin = dp(14);
                    spacer.setLayoutParams(spLp);
                    row.addView(spacer);
                }
            }
            gridContainer.addView(row);
        }
    }

    private View createGameCard(File rom, boolean withRightMargin) {
        Typeface rounded = UiIcons.getRoundedTypeface(this);
        int cat = classifyRom(rom);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setTag(new GameAction(GameAction.PLAY, 0, rom));
        card.setOnClickListener(this);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        if (withRightMargin) lp.rightMargin = dp(14);
        card.setLayoutParams(lp);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xFF161D29);
        cardBg.setCornerRadius(dp(16));
        cardBg.setStroke(dp(1), 0x26FFFFFF);
        card.setBackground(cardBg);

        FrameLayout thumbBox = new FrameLayout(this);
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(190)
        );
        tbLp.setMargins(dp(4), dp(4), dp(4), 0);
        thumbBox.setLayoutParams(tbLp);
        GradientDrawable tbBg = new GradientDrawable();
        tbBg.setColor(0xFF0E1420);
        tbBg.setCornerRadius(dp(12));
        thumbBox.setBackground(tbBg);

        String thumbPath = findRomThumb(rom);
        Bitmap bmp = (thumbPath != null) ? BookRepository.loadScaledBitmap(thumbPath, dp(320), dp(240)) : null;
        if (bmp != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            ));
            thumbBox.addView(iv);
        }

        // Console badge top-left
        TextView badge = new TextView(this);
        badge.setText(getConsoleLabel(cat));
        badge.setTextColor(Color.WHITE);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTypeface(rounded, Typeface.BOLD);
        badge.setPadding(dp(8), dp(3), dp(8), dp(3));
        GradientDrawable bBg = new GradientDrawable();
        bBg.setColor(getConsoleColor(cat));
        bBg.setCornerRadius(dp(8));
        badge.setBackground(bBg);
        FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START
        );
        bLp.setMargins(dp(8), dp(8), 0, 0);
        badge.setLayoutParams(bLp);
        thumbBox.addView(badge);

        // Play pill bottom-right
        TextView play = new TextView(this);
        play.setText("▶ Jogar");
        play.setTextColor(Color.WHITE);
        play.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        play.setTypeface(rounded, Typeface.BOLD);
        play.setPadding(dp(10), dp(4), dp(10), dp(4));
        GradientDrawable pBg = new GradientDrawable();
        pBg.setColor(0xCC0B0F17);
        pBg.setCornerRadius(dp(10));
        pBg.setStroke(dp(1), 0x44FFFFFF);
        play.setBackground(pBg);
        FrameLayout.LayoutParams pLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END
        );
        pLp.setMargins(0, 0, dp(8), dp(8));
        play.setLayoutParams(pLp);
        thumbBox.addView(play);

        card.addView(thumbBox);

        String cleanName = rom.getName()
                .replaceAll("\\.[^.]+$", "")
                .replace("_", " ")
                .replace("(MegaDrive)", "")
                .replace("(GBA)", "")
                .replace("(GBC)", "")
                .replace("(GB)", "")
                .trim();

        TextView title = new TextView(this);
        title.setText(cleanName);
        title.setTextColor(0xFFF8FAFC);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTypeface(rounded, Typeface.BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(dp(12), dp(10), dp(12), dp(10));
        card.addView(title);

        return card;
    }

    private String findRomThumb(File rom) {
        String p = rom.getAbsolutePath();
        int dot = p.lastIndexOf('.');
        if (dot <= 0) return null;
        String base = p.substring(0, dot);
        File png = new File(base + ".png");
        if (png.exists()) return png.getAbsolutePath();
        File jpg = new File(base + ".jpg");
        if (jpg.exists()) return jpg.getAbsolutePath();
        return null;
    }

    private TextView makePill(String text, int color, boolean withBorder) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(UiIcons.getRoundedTypeface(this), Typeface.BOLD);
        tv.setPadding(dp(15), dp(9), dp(15), dp(9));
        tv.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(16));
        if (withBorder) {
            bg.setStroke(dp(1), 0x26FFFFFF);
        }
        tv.setBackground(bg);
        return tv;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        ));
    }
}
