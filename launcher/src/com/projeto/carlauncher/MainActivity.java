package com.projeto.carlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.media.ThumbnailUtils;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity implements View.OnClickListener, View.OnLongClickListener, View.OnTouchListener {

    private static final int ICON_YOUTUBE = 1;
    private static final int ICON_VIDEO = 2;
    private static final int ICON_BOOK = 3;
    private static final int ICON_GAME = 4;

    private static final int ACTION_YOUTUBE_APP = 1;
    private static final int ACTION_VIDEOS = 2;
    private static final int ACTION_LIBRARY = 3;
    private static final int ACTION_GAMES = 4;
    private static final int ACTION_FILES = 5;
    private static final int ACTION_SETTINGS = 6;
    private static final int ACTION_BRIGHT_DOWN = 7;
    private static final int ACTION_BRIGHT_UP = 8;
    private static final int ACTION_VOL_DOWN = 9;
    private static final int ACTION_VOL_UP = 10;
    private static final int ACTION_CHILD_LOCK = 11;
    private static final int ACTION_UNLOCK_BTN = 12;

    private static final String[] EMULATOR_PACKAGES = new String[]{
            "com.retroarch",
            "com.explusalpha.Snes9xPlus",
            "com.explusalpha.NesEmu",
            "com.explusalpha.MdEmu",
            "com.explusalpha.GbaEmu",
            "com.epsxe.ePSXe"
    };

    // Cache leve em memoria para nunca bloquear a UI thread decodificando MP4
    static final Map<String, Bitmap> VIDEO_THUMB_CACHE = new HashMap<String, Bitmap>();
    static final Map<String, String> VIDEO_DURATION_CACHE = new HashMap<String, String>();
    private static final ExecutorService THUMB_EXECUTOR = Executors.newSingleThreadExecutor();

    private static final class ShortcutTag {
        static final int BOOK = 1;
        static final int ROM = 2;
        static final int VIDEO = 3;

        final int type;
        final String path;

        ShortcutTag(int type, String path) {
            this.type = type;
            this.path = path;
        }
    }

    private UiIcons.AmbientTimeIconView ambientTimeIconView;
    private UiIcons.StorageBarView storageBarView;
    private TextView storageLabelView;
    private TextView clockView;
    private UiIcons.WifiIconView wifiIconView;
    private UiIcons.BatteryIconView batteryIconView;
    private TextView batteryPctView;
    private TextView ytSubView;
    private TextView videosSubView;
    private TextView librarySubView;
    private TextView gamesSubView;

    private LinearLayout booksShelfRow;
    private LinearLayout videosShelfRow;

    private LinearLayout lockOverlay;
    private TextView lockHintView;
    private boolean isChildLocked = false;
    private int unlockHoldSeconds = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    private int batteryLevel = -1;
    private boolean isCharging = false;

    private final ClockTick clockTick = new ClockTick(this);
    private final StatusReceiver statusReceiver = new StatusReceiver(this);
    private final UnlockTick unlockTick = new UnlockTick(this);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersiveMode();
        setContentView(buildRootLayout());
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersiveMode();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        registerReceiver(statusReceiver, filter);
        handler.post(clockTick);
        refreshLiveDashboard();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(clockTick);
        handler.removeCallbacks(unlockTick);
        try {
            unregisterReceiver(statusReceiver);
        } catch (IllegalArgumentException ignored) {
        }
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
    public void onBackPressed() {
        // Mantém o usuário dentro do launcher no modo carro
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        Object tag = v.getTag();
        if (tag instanceof Integer && ((Integer) tag) == ACTION_UNLOCK_BTN) {
            int action = event.getAction();
            if (action == MotionEvent.ACTION_DOWN) {
                unlockHoldSeconds = 0;
                lockHintView.setText("Segurando... 3s para desbloquear");
                handler.removeCallbacks(unlockTick);
                handler.postDelayed(unlockTick, 1000);
                return true;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                handler.removeCallbacks(unlockTick);
                if (isChildLocked) {
                    lockHintView.setText("Tela travada — segure o cadeado por 3 segundos");
                }
                return true;
            }
            return true;
        }

        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN) {
            v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(80)
                    .setInterpolator(new DecelerateInterpolator()).start();
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            v.animate().scaleX(1f).scaleY(1f).setDuration(130)
                    .setInterpolator(new OvershootInterpolator()).start();
        }
        return false;
    }

    @Override
    public void onClick(View v) {
        if (isChildLocked) return;
        Object tag = v.getTag();
        if (tag instanceof ShortcutTag) {
            ShortcutTag st = (ShortcutTag) tag;
            if (st.type == ShortcutTag.BOOK) {
                Intent it = new Intent(this, ReaderActivity.class);
                it.putExtra("book_path", st.path);
                startActivity(it);
            } else if (st.type == ShortcutTag.ROM) {
                openEmulator();
            } else if (st.type == ShortcutTag.VIDEO) {
                openVideoFile(new File(st.path));
            }
            return;
        }
        if (!(tag instanceof Integer)) return;
        int action = (Integer) tag;
        if (action == ACTION_YOUTUBE_APP) {
            startActivity(new Intent(this, KidsTubeActivity.class));
        } else if (action == ACTION_VIDEOS) {
            startActivity(new Intent(this, VideosActivity.class));
        } else if (action == ACTION_LIBRARY) {
            startActivity(new Intent(this, LibraryActivity.class));
        } else if (action == ACTION_GAMES) {
            startActivity(new Intent(this, GamesActivity.class));
        } else if (action == ACTION_FILES) {
            Toast.makeText(this, "Segure \"Arquivos\" para abrir", Toast.LENGTH_SHORT).show();
        } else if (action == ACTION_SETTINGS) {
            Toast.makeText(this, "Segure \"Configurações\" para abrir", Toast.LENGTH_SHORT).show();
        } else if (action == ACTION_BRIGHT_DOWN) {
            adjustBrightness(-35);
        } else if (action == ACTION_BRIGHT_UP) {
            adjustBrightness(35);
        } else if (action == ACTION_VOL_DOWN) {
            adjustVolume(-1);
        } else if (action == ACTION_VOL_UP) {
            adjustVolume(1);
        } else if (action == ACTION_CHILD_LOCK) {
            setChildLock(true);
        }
    }

    @Override
    public boolean onLongClick(View v) {
        if (isChildLocked) return true;
        Object tag = v.getTag();
        if (!(tag instanceof Integer)) return false;
        int action = (Integer) tag;
        if (action == ACTION_YOUTUBE_APP) {
            openEmbedCustomTab(this, "https://www.youtubekids.com");
            return true;
        } else if (action == ACTION_FILES) {
            launchPackage("com.cyanogenmod.filemanager", "Gerenciador de arquivos não encontrado");
            return true;
        } else if (action == ACTION_SETTINGS) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
            return true;
        }
        return false;
    }

    private View buildRootLayout() {
        Typeface rounded = UiIcons.getRoundedTypeface(this);
        FrameLayout frame = new FrameLayout(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(28), dp(18), dp(28), dp(14));
        root.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF090D16, 0xFF111A2E, 0xFF0B0F17}
        ));

        // Top Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        ambientTimeIconView = new UiIcons.AmbientTimeIconView(this);
        ambientTimeIconView.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));

        View topSpacer = new View(this);
        topSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, dp(1), 1f));

        LinearLayout quickControls = new LinearLayout(this);
        quickControls.setOrientation(LinearLayout.HORIZONTAL);
        quickControls.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams qcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        qcLp.rightMargin = dp(20);
        quickControls.setLayoutParams(qcLp);

        quickControls.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_BRIGHT_DOWN, ACTION_BRIGHT_DOWN, this, 0));
        quickControls.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_BRIGHT_UP, ACTION_BRIGHT_UP, this, 8));
        quickControls.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_VOL_DOWN, ACTION_VOL_DOWN, this, 14));
        quickControls.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_VOL_UP, ACTION_VOL_UP, this, 8));

        // Clean Status Icons (Wi-Fi + Battery + Clock)
        LinearLayout statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.HORIZONTAL);
        statusBox.setGravity(Gravity.CENTER_VERTICAL);
        statusBox.setPadding(dp(14), dp(7), dp(14), dp(7));
        GradientDrawable stBg = new GradientDrawable();
        stBg.setColor(0xFF161D29);
        stBg.setCornerRadius(dp(16));
        stBg.setStroke(dp(1), 0x26FFFFFF);
        statusBox.setBackground(stBg);

        wifiIconView = new UiIcons.WifiIconView(this);
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(dp(20), dp(20));
        wLp.rightMargin = dp(10);
        wifiIconView.setLayoutParams(wLp);
        statusBox.addView(wifiIconView);

        batteryIconView = new UiIcons.BatteryIconView(this);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(26), dp(16));
        bLp.rightMargin = dp(5);
        batteryIconView.setLayoutParams(bLp);
        statusBox.addView(batteryIconView);

        batteryPctView = new TextView(this);
        batteryPctView.setText("--%");
        batteryPctView.setTextColor(0xFFCBD5E1);
        batteryPctView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        batteryPctView.setTypeface(rounded, Typeface.BOLD);
        LinearLayout.LayoutParams bpLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        bpLp.rightMargin = dp(14);
        batteryPctView.setLayoutParams(bpLp);
        statusBox.addView(batteryPctView);

        clockView = new TextView(this);
        clockView.setTextColor(0xFFF8FAFC);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        clockView.setTypeface(rounded, Typeface.BOLD);
        statusBox.addView(clockView);

        topBar.addView(ambientTimeIconView);
        topBar.addView(topSpacer);
        topBar.addView(quickControls);
        topBar.addView(statusBox);
        root.addView(topBar);

        // Main Two-Column Dashboard
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        );
        bodyLp.topMargin = dp(16);
        bodyLp.bottomMargin = dp(12);
        body.setLayoutParams(bodyLp);

        // LEFT COLUMN: 4 Softened Main Activity Cards (2x2)
        LinearLayout leftCol = new LinearLayout(this);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 0.90f
        );
        leftLp.rightMargin = dp(16);
        leftCol.setLayoutParams(leftLp);

        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        );
        r1Lp.bottomMargin = dp(12);
        r1.setLayoutParams(r1Lp);

        ytSubView = new TextView(this);
        videosSubView = new TextView(this);
        librarySubView = new TextView(this);
        gamesSubView = new TextView(this);

        r1.addView(createActivityCard("YouTube", ytSubView,
                0xFFEF4444, ICON_YOUTUBE, dp(12), ACTION_YOUTUBE_APP, true));
        r1.addView(createActivityCard("Meus Vídeos", videosSubView,
                0xFF3B82F6, ICON_VIDEO, 0, ACTION_VIDEOS, false));

        LinearLayout r2 = new LinearLayout(this);
        r2.setOrientation(LinearLayout.HORIZONTAL);
        r2.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        r2.addView(createActivityCard("Biblioteca", librarySubView,
                0xFF10B981, ICON_BOOK, dp(12), ACTION_LIBRARY, false));
        r2.addView(createActivityCard("Jogos Retrô", gamesSubView,
                0xFF8B5CF6, ICON_GAME, 0, ACTION_GAMES, false));

        leftCol.addView(r1);
        leftCol.addView(r2);
        body.addView(leftCol);

        // RIGHT COLUMN: Clean 2-Row Showcase (Top = Books, Bottom = Local Videos)
        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setPadding(dp(18), dp(14), dp(18), dp(14));
        rightCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1.30f
        ));
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(0xFF161D29);
        panelBg.setCornerRadius(dp(16));
        panelBg.setStroke(dp(1), 0x26FFFFFF);
        rightCol.setBackground(panelBg);

        // TOP ROW: LIVROS EM DESTAQUE
        rightCol.addView(makePanelLabel("LIVROS EM DESTAQUE"));
        booksShelfRow = new LinearLayout(this);
        booksShelfRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.08f
        );
        bsLp.bottomMargin = dp(14);
        booksShelfRow.setLayoutParams(bsLp);
        rightCol.addView(booksShelfRow);

        // BOTTOM ROW: VÍDEOS LOCAIS PRONTOS
        rightCol.addView(makePanelLabel("VÍDEOS LOCAIS PRONTOS"));
        videosShelfRow = new LinearLayout(this);
        videosShelfRow.setOrientation(LinearLayout.HORIZONTAL);
        videosShelfRow.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.92f
        ));
        rightCol.addView(videosShelfRow);

        body.addView(rightCol);
        root.addView(body);

        // Clean Bottom Bar: discreet Canvas storage indicator on left + 3 controls on right
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout storageBox = new LinearLayout(this);
        storageBox.setOrientation(LinearLayout.HORIZONTAL);
        storageBox.setGravity(Gravity.CENTER_VERTICAL);
        storageBox.setPadding(dp(12), dp(6), dp(12), dp(6));
        GradientDrawable sbBg = new GradientDrawable();
        sbBg.setColor(0xAA161D29);
        sbBg.setCornerRadius(dp(14));
        sbBg.setStroke(dp(1), 0x1FFFFFFF);
        storageBox.setBackground(sbBg);

        storageBarView = new UiIcons.StorageBarView(this);
        LinearLayout.LayoutParams stBarLp = new LinearLayout.LayoutParams(dp(106), dp(18));
        stBarLp.rightMargin = dp(8);
        storageBarView.setLayoutParams(stBarLp);
        storageBox.addView(storageBarView);

        storageLabelView = new TextView(this);
        storageLabelView.setTextColor(0xFF94A3B8);
        storageLabelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        storageLabelView.setTypeface(rounded);
        storageLabelView.setText("-- livre");
        storageBox.addView(storageLabelView);

        bottomBar.addView(storageBox);

        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, dp(1), 1f));
        bottomBar.addView(spacer);

        bottomBar.addView(createProtectedPill("🔒 Travar Tela", dp(10), ACTION_CHILD_LOCK, false));
        bottomBar.addView(createProtectedPill("Arquivos", dp(10), ACTION_FILES, true));
        bottomBar.addView(createProtectedPill("Configurações", 0, ACTION_SETTINGS, true));

        root.addView(bottomBar);
        frame.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        // Child Lock Overlay
        lockOverlay = new LinearLayout(this);
        lockOverlay.setOrientation(LinearLayout.VERTICAL);
        lockOverlay.setGravity(Gravity.CENTER);
        lockOverlay.setBackgroundColor(0xEB070B14);
        lockOverlay.setClickable(true);
        lockOverlay.setVisibility(View.GONE);

        TextView unlockBtn = new TextView(this);
        unlockBtn.setText("🔒  Segurar 3s para Destravar");
        unlockBtn.setTextColor(Color.WHITE);
        unlockBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        unlockBtn.setTypeface(rounded, Typeface.BOLD);
        unlockBtn.setPadding(dp(28), dp(18), dp(28), dp(18));
        unlockBtn.setBackground(UiIcons.makeDarkPillBg(this, 16));
        unlockBtn.setTag(ACTION_UNLOCK_BTN);
        unlockBtn.setOnTouchListener(this);
        lockOverlay.addView(unlockBtn);

        lockHintView = new TextView(this);
        lockHintView.setText("Tela travada — segure o cadeado por 3 segundos");
        lockHintView.setTextColor(0xFF94A3B8);
        lockHintView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        lockHintView.setTypeface(rounded);
        LinearLayout.LayoutParams lhLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lhLp.topMargin = dp(16);
        lockHintView.setLayoutParams(lhLp);
        lockOverlay.addView(lockHintView);

        frame.addView(lockOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        return frame;
    }

    private void refreshLiveDashboard() {
        List<BookRepository.BookMeta> books = BookRepository.listBooks();
        List<File> roms = BookRepository.listRoms();
        List<File> videos = BookRepository.listVideos();

        ytSubView.setText("Desenhos online");
        videosSubView.setText(videos.isEmpty() ? "Nenhum vídeo salvo" : videos.size() + " desenhos offline");
        librarySubView.setText(books.size() + " livros e gibis");
        gamesSubView.setText(roms.isEmpty() ? "Abrir emulador" : roms.size() + " jogos clássicos");

        // 1. TOP ROW: 4 Featured Books (clean covers + 3dp bottom progress bar)
        booksShelfRow.removeAllViews();
        int maxBooks = Math.min(4, books.size());
        for (int i = 0; i < maxBooks; i++) {
            BookRepository.BookMeta b = books.get(i);
            int pct = BookRepository.getSavedPercent(this, b.id);
            booksShelfRow.addView(makeBookCoverCard(b, pct, i < maxBooks - 1));
        }

        // 2. BOTTOM ROW: 4 Local Offline Videos (real .jpg thumbs + duration badge, all async)
        videosShelfRow.removeAllViews();
        if (videos.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Adicione desenhos em /sdcard/Movies/ para aparecerem aqui");
            empty.setTextColor(0xFF94A3B8);
            empty.setGravity(Gravity.CENTER);
            empty.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT
            ));
            videosShelfRow.addView(empty);
        } else {
            int shown = 0;
            int targetCount = Math.min(4, videos.size());
            for (int i = videos.size() - 1; i >= 0 && shown < targetCount; i--) {
                File vf = videos.get(i);
                if (videos.size() > 4 && vf.getName().contains("Animais_da_Fazenda")) continue;
                videosShelfRow.addView(makeAsyncVideoCard(vf, shown < targetCount - 1));
                shown++;
            }
        }
        updateStorageIndicator();
    }

    private void updateStorageIndicator() {
        if (storageBarView == null || storageLabelView == null) return;
        try {
            StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
            long totalBytes = stat.getBlockCountLong() * stat.getBlockSizeLong();
            long availBytes = stat.getAvailableBlocksLong() * stat.getBlockSizeLong();
            if (totalBytes > 0) {
                long usedBytes = Math.max(0L, totalBytes - availBytes);
                float frac = (float) usedBytes / (float) totalBytes;
                storageBarView.setUsedFraction(frac);
                double availGb = availBytes / (1024.0 * 1024.0 * 1024.0);
                double usedGb = usedBytes / (1024.0 * 1024.0 * 1024.0);
                storageLabelView.setText(String.format(Locale.US, "%.1f GB livres • %.1f GB usados", availGb, usedGb));
            }
        } catch (Throwable ignored) {
        }
    }

    private View makeBookCoverCard(BookRepository.BookMeta b, int pct, boolean withRightMargin) {
        Typeface rounded = UiIcons.getRoundedTypeface(this);
        FrameLayout bCard = new FrameLayout(this);
        bCard.setClickable(true);
        bCard.setTag(new ShortcutTag(ShortcutTag.BOOK, b.filePath));
        bCard.setOnClickListener(this);
        bCard.setOnTouchListener(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
        );
        if (withRightMargin) lp.rightMargin = dp(12);
        bCard.setLayoutParams(lp);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xFF0E1420);
        cardBg.setCornerRadius(dp(16));
        cardBg.setStroke(dp(1), 0x26FFFFFF);
        bCard.setBackground(cardBg);

        Bitmap bBmp = BookRepository.loadScaledBitmap(BookRepository.getBookCoverPath(b.filePath), dp(180), dp(240));
        if (bBmp != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bBmp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            FrameLayout.LayoutParams ivLp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            );
            ivLp.setMargins(dp(1), dp(1), dp(1), dp(1));
            iv.setLayoutParams(ivLp);
            bCard.addView(iv);
        }

        LinearLayout scrim = new LinearLayout(this);
        scrim.setOrientation(LinearLayout.VERTICAL);
        scrim.setGravity(Gravity.BOTTOM);
        scrim.setPadding(dp(10), dp(24), dp(10), pct > 0 ? dp(10) : dp(8));
        scrim.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0x66070B14, 0xEE070B14}
        ));
        FrameLayout.LayoutParams scLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        );
        scLp.setMargins(dp(1), dp(1), dp(1), dp(1));
        scrim.setLayoutParams(scLp);

        TextView bt = new TextView(this);
        bt.setText(b.title);
        bt.setTextColor(Color.WHITE);
        bt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        bt.setTypeface(rounded, Typeface.BOLD);
        bt.setMaxLines(2);
        bt.setEllipsize(TextUtils.TruncateAt.END);

        TextView ba = new TextView(this);
        ba.setText(UiIcons.cleanAuthor(b.author));
        ba.setTextColor(0xFFCBD5E1);
        ba.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        ba.setTypeface(rounded);
        ba.setSingleLine(true);
        ba.setEllipsize(TextUtils.TruncateAt.END);

        scrim.addView(bt);
        scrim.addView(ba);
        bCard.addView(scrim);

        // Barra fina de progresso (3dp) rente a borda inferior da capa
        if (pct > 0) {
            LinearLayout track = new LinearLayout(this);
            track.setOrientation(LinearLayout.HORIZONTAL);
            track.setBackgroundColor(0x55000000);
            FrameLayout.LayoutParams trLp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, dp(3), Gravity.BOTTOM
            );
            trLp.setMargins(dp(2), 0, dp(2), dp(2));
            track.setLayoutParams(trLp);

            View fill = new View(this);
            fill.setBackgroundColor(0xFF10B981);
            fill.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, pct / 100f));

            View rest = new View(this);
            rest.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, (100 - pct) / 100f));

            track.addView(fill);
            track.addView(rest);
            bCard.addView(track);
        }

        return bCard;
    }

    private View makeAsyncVideoCard(File videoFile, boolean withRightMargin) {
        Typeface rounded = UiIcons.getRoundedTypeface(this);
        FrameLayout c = new FrameLayout(this);
        c.setClickable(true);
        c.setTag(new ShortcutTag(ShortcutTag.VIDEO, videoFile.getAbsolutePath()));
        c.setOnClickListener(this);
        c.setOnTouchListener(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
        );
        if (withRightMargin) lp.rightMargin = dp(12);
        c.setLayoutParams(lp);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xFF0E1420);
        cardBg.setCornerRadius(dp(16));
        cardBg.setStroke(dp(1), 0x26FFFFFF);
        c.setBackground(cardBg);

        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        FrameLayout.LayoutParams ivLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        );
        ivLp.setMargins(dp(1), dp(1), dp(1), dp(1));
        iv.setLayoutParams(ivLp);
        c.addView(iv);

        // Subtle play badge in top-left so thumbnail art stays unobstructed
        TextView playIcon = new TextView(this);
        playIcon.setText("▶");
        playIcon.setTextColor(Color.WHITE);
        playIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        playIcon.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams piLp = new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP | Gravity.START);
        piLp.setMargins(dp(8), dp(8), 0, 0);
        playIcon.setLayoutParams(piLp);
        GradientDrawable piBg = new GradientDrawable();
        piBg.setColor(0xAA0B0F17);
        piBg.setCornerRadius(dp(14));
        piBg.setStroke(dp(1), 0x44FFFFFF);
        playIcon.setBackground(piBg);
        c.addView(playIcon);

        // Bottom gradient scrim + title
        LinearLayout overlay = new LinearLayout(this);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setGravity(Gravity.BOTTOM);
        overlay.setPadding(dp(10), dp(14), dp(10), dp(8));
        overlay.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0x55070B14, 0xEE070B14}
        ));
        FrameLayout.LayoutParams ovLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        );
        ovLp.setMargins(dp(1), dp(1), dp(1), dp(1));
        overlay.setLayoutParams(ovLp);

        String cleanName = videoFile.getName().replaceAll("\\.[^.]+$", "").replace("_", " ");
        TextView name = new TextView(this);
        name.setText(cleanName);
        name.setTextColor(Color.WHITE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        name.setTypeface(rounded, Typeface.BOLD);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(0, 0, dp(34), 0); // espaco para badge de duracao
        overlay.addView(name);
        c.addView(overlay);

        // Discreet duration badge in bottom-right corner
        TextView durBadge = new TextView(this);
        durBadge.setTextColor(0xFFE2E8F0);
        durBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        durBadge.setTypeface(rounded, Typeface.BOLD);
        durBadge.setPadding(dp(6), dp(2), dp(6), dp(2));
        GradientDrawable dBg = new GradientDrawable();
        dBg.setColor(0xCC0B0F17);
        dBg.setCornerRadius(dp(6));
        durBadge.setBackground(dBg);
        FrameLayout.LayoutParams dLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END
        );
        dLp.setMargins(0, 0, dp(7), dp(7));
        durBadge.setLayoutParams(dLp);
        durBadge.setVisibility(View.GONE);
        c.addView(durBadge);

        String path = videoFile.getAbsolutePath();
        Bitmap cached = VIDEO_THUMB_CACHE.get(path);
        String cachedDur = VIDEO_DURATION_CACHE.get(path);
        if (cached != null) {
            iv.setImageBitmap(cached);
        }
        if (cachedDur != null && cachedDur.length() > 0) {
            durBadge.setText(cachedDur);
            durBadge.setVisibility(View.VISIBLE);
        }
        if (cached == null || cachedDur == null) {
            THUMB_EXECUTOR.execute(new AsyncVideoThumbTask(handler, iv, durBadge, path));
        }

        return c;
    }

    private TextView makePanelLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFF94A3B8);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(UiIcons.getRoundedTypeface(this), Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private View createActivityCard(
            String titleText,
            TextView subView,
            int accentColor,
            int iconType,
            int rightMarginPx,
            int actionTag,
            boolean enableLongClick
    ) {
        Typeface rounded = UiIcons.getRoundedTypeface(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setClickable(true);
        card.setFocusable(true);
        card.setTag(actionTag);
        card.setOnClickListener(this);
        card.setOnTouchListener(this);
        if (enableLongClick) card.setOnLongClickListener(this);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
        );
        lp.rightMargin = rightMarginPx;
        card.setLayoutParams(lp);
        card.setBackground(makeSoftAccentCardBackground(accentColor, dp(16)));

        // Large centered vector icon (doubled visual presence)
        CardIconView icon = new CardIconView(this, iconType, accentColor);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(84), dp(84));
        icon.setLayoutParams(iconLp);
        card.addView(icon);

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextColor(0xFFF8FAFC);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(rounded, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        tLp.topMargin = dp(12);
        title.setLayoutParams(tLp);
        card.addView(title);

        subView.setTextColor(0xFF94A3B8);
        subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        subView.setTypeface(rounded);
        subView.setGravity(Gravity.CENTER);
        subView.setMaxLines(1);
        subView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        sLp.topMargin = dp(3);
        subView.setLayoutParams(sLp);
        card.addView(subView);

        return card;
    }

    private StateListDrawable makeSoftAccentCardBackground(int accentColor, int radiusPx) {
        int strokePx = Math.max(2, Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 1.5f, getResources().getDisplayMetrics()
        )));
        int topTint = Color.rgb(
                (Color.red(0xFF161D29) * 84 + Color.red(accentColor) * 16) / 100,
                (Color.green(0xFF161D29) * 84 + Color.green(accentColor) * 16) / 100,
                (Color.blue(0xFF161D29) * 84 + Color.blue(accentColor) * 16) / 100
        );
        int borderNorm = Color.argb(190, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));

        GradientDrawable normal = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{topTint, 0xFF111722}
        );
        normal.setCornerRadius(radiusPx);
        normal.setStroke(strokePx, borderNorm);

        GradientDrawable pressed = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF1E293B, topTint}
        );
        pressed.setCornerRadius(radiusPx);
        pressed.setStroke(strokePx + 1, accentColor);

        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, pressed);
        states.addState(new int[]{}, normal);
        return states;
    }

    private View createProtectedPill(String label, int rightMarginPx, int actionTag, boolean longClick) {
        TextView btn = new TextView(this);
        btn.setText(label);
        btn.setTextColor(0xFFCBD5E1);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btn.setTypeface(UiIcons.getRoundedTypeface(this), Typeface.BOLD);
        btn.setPadding(dp(14), dp(8), dp(14), dp(8));
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setTag(actionTag);
        btn.setOnClickListener(this);
        if (longClick) btn.setOnLongClickListener(this);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.rightMargin = rightMarginPx;
        btn.setLayoutParams(lp);
        btn.setBackground(UiIcons.makeDarkPillBg(this, 16));
        return btn;
    }

    private String findInstalledPackage(String[] candidates) {
        PackageManager pm = getPackageManager();
        for (int i = 0; i < candidates.length; i++) {
            if (pm.getLaunchIntentForPackage(candidates[i]) != null) {
                return candidates[i];
            }
        }
        return null;
    }

    private void openEmulator() {
        String emu = findInstalledPackage(EMULATOR_PACKAGES);
        if (emu != null) {
            launchPackage(emu, "Emulador não encontrado");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Nenhum emulador instalado")
                .setMessage("Instale RetroArch (ARMv7) e coloque ROMs em /sdcard/ROMs/.")
                .setPositiveButton("Entendi", null)
                .show();
    }

    private void openVideoFile(File file) {
        Intent it = new Intent(this, VideoPlayerActivity.class);
        it.putExtra("video_path", file.getAbsolutePath());
        startActivity(it);
    }

    public static void openEmbedCustomTab(Context context, String url) {
        openUrlFallback(context, url, 0xFF0B0F17);
    }

    public static void openUrlFallback(Context context, String url, int toolbarColor) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        intent.setPackage("com.android.chrome");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        Bundle extras = new Bundle();
        extras.putBinder("android.support.customtabs.extra.SESSION", null);
        intent.putExtras(extras);
        intent.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR", toolbarColor);
        intent.putExtra("android.support.customtabs.extra.SECONDARY_TOOLBAR_COLOR", toolbarColor);
        intent.putExtra("android.support.customtabs.extra.ENABLE_URLBAR_HIDING", true);
        intent.putExtra("android.support.customtabs.extra.TITLE_VISIBILITY", 0);
        try {
            context.startActivity(intent);
            if (context instanceof Activity) {
                ((Activity) context).overridePendingTransition(0, 0);
            }
        } catch (Exception e) {
            Intent fallback = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            try {
                context.startActivity(fallback);
            } catch (Exception ex) {
                Toast.makeText(context, "Navegador não encontrado", Toast.LENGTH_SHORT).show();
            }
        }
    }

    void launchPackage(String packageName, String errorMsg) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(packageName);
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } else {
            Toast.makeText(this, errorMsg, Toast.LENGTH_SHORT).show();
        }
    }

    private void setChildLock(boolean locked) {
        isChildLocked = locked;
        lockOverlay.setVisibility(locked ? View.VISIBLE : View.GONE);
        lockHintView.setText("Tela travada — segure o cadeado por 3 segundos");
        if (!locked) {
            Toast.makeText(this, "Tela desbloqueada", Toast.LENGTH_SHORT).show();
        }
    }

    void onUnlockTick() {
        if (!isChildLocked) return;
        unlockHoldSeconds++;
        if (unlockHoldSeconds >= 3) {
            setChildLock(false);
        } else {
            lockHintView.setText("Segurando... " + (3 - unlockHoldSeconds) + "s para desbloquear");
            handler.postDelayed(unlockTick, 1000);
        }
    }

    private void adjustBrightness(int delta) {
        try {
            int cur = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 140);
            int next = Math.max(15, Math.min(255, cur + delta));
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, next);
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = next / 255f;
            getWindow().setAttributes(lp);
        } catch (Exception e) {
            Toast.makeText(this, "Não foi possível ajustar o brilho", Toast.LENGTH_SHORT).show();
        }
    }

    private void adjustVolume(int direction) {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am != null) {
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            int next = Math.max(0, Math.min(max, cur + direction));
            am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0);
        }
    }

    void updateStatusBar() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (ambientTimeIconView != null) {
            ambientTimeIconView.setHour(hour);
        }
        clockView.setText(timeFormat.format(new Date()));

        boolean wifiConnected = false;
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            NetworkInfo active = cm.getActiveNetworkInfo();
            wifiConnected = (active != null && active.isConnected()
                    && active.getType() == ConnectivityManager.TYPE_WIFI);
        }
        wifiIconView.setConnected(wifiConnected);
        if (batteryLevel >= 0) {
            batteryIconView.setBattery(batteryLevel, isCharging);
            batteryPctView.setText(batteryLevel + "%");
        }
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        ));
    }

    static class AsyncVideoThumbTask implements Runnable {
        private final Handler uiHandler;
        private final ImageView target;
        private final TextView durTarget;
        private final String videoPath;

        AsyncVideoThumbTask(Handler uiHandler, ImageView target, String videoPath) {
            this(uiHandler, target, null, videoPath);
        }

        AsyncVideoThumbTask(Handler uiHandler, ImageView target, TextView durTarget, String videoPath) {
            this.uiHandler = uiHandler;
            this.target = target;
            this.durTarget = durTarget;
            this.videoPath = videoPath;
        }

        @Override
        public void run() {
            Bitmap bmp = VIDEO_THUMB_CACHE.get(videoPath);
            if (bmp == null) {
                try {
                    int dot = videoPath.lastIndexOf('.');
                    if (dot > 0) {
                        File jpg = new File(videoPath.substring(0, dot) + ".jpg");
                        if (jpg.exists()) {
                            bmp = BookRepository.loadScaledBitmap(jpg.getAbsolutePath(), 360, 220);
                        }
                    }
                    if (bmp == null) {
                        bmp = ThumbnailUtils.createVideoThumbnail(
                                videoPath, MediaStore.Video.Thumbnails.MINI_KIND
                        );
                    }
                    if (bmp != null) {
                        VIDEO_THUMB_CACHE.put(videoPath, bmp);
                    }
                } catch (Throwable ignored) {
                }
            }
            if (bmp != null) {
                uiHandler.post(new SetImageUi(target, bmp));
            }

            if (durTarget != null) {
                String dur = VIDEO_DURATION_CACHE.get(videoPath);
                if (dur == null) {
                    MediaMetadataRetriever mmr = null;
                    try {
                        mmr = new MediaMetadataRetriever();
                        mmr.setDataSource(videoPath);
                        String raw = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                        if (raw != null) {
                            long ms = Long.parseLong(raw);
                            dur = UiIcons.formatDurationMs(ms);
                        }
                    } catch (Throwable ignored) {
                        dur = "";
                    } finally {
                        if (mmr != null) {
                            try {
                                mmr.release();
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                    if (dur == null) dur = "";
                    VIDEO_DURATION_CACHE.put(videoPath, dur);
                }
                if (dur.length() > 0) {
                    uiHandler.post(new SetDurationUi(durTarget, dur));
                }
            }
        }
    }

    private static class SetImageUi implements Runnable {
        private final ImageView iv;
        private final Bitmap bmp;

        SetImageUi(ImageView iv, Bitmap bmp) {
            this.iv = iv;
            this.bmp = bmp;
        }

        @Override
        public void run() {
            iv.setImageBitmap(bmp);
        }
    }

    private static class SetDurationUi implements Runnable {
        private final TextView tv;
        private final String dur;

        SetDurationUi(TextView tv, String dur) {
            this.tv = tv;
            this.dur = dur;
        }

        @Override
        public void run() {
            tv.setText(dur);
            tv.setVisibility(View.VISIBLE);
        }
    }

    private static class UnlockTick implements Runnable {
        private final MainActivity activity;

        UnlockTick(MainActivity activity) {
            this.activity = activity;
        }

        @Override
        public void run() {
            activity.onUnlockTick();
        }
    }

    private static class ClockTick implements Runnable {
        private final MainActivity activity;

        ClockTick(MainActivity activity) {
            this.activity = activity;
        }

        @Override
        public void run() {
            activity.updateStatusBar();
            activity.handler.postDelayed(this, 15000);
        }
    }

    private static class StatusReceiver extends BroadcastReceiver {
        private final MainActivity activity;

        StatusReceiver(MainActivity activity) {
            this.activity = activity;
        }

        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                if (level >= 0 && scale > 0) {
                    activity.batteryLevel = (level * 100) / scale;
                }
                activity.isCharging = (status == BatteryManager.BATTERY_STATUS_CHARGING
                        || status == BatteryManager.BATTERY_STATUS_FULL);
            }
            activity.updateStatusBar();
        }
    }

    private static class CardIconView extends View {
        private final int type;
        private final Paint outerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint accentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        CardIconView(Context context, int type, int themeColor) {
            super(context);
            this.type = type;
            outerPaint.setColor(Color.argb(46, Color.red(themeColor), Color.green(themeColor), Color.blue(themeColor)));
            ringPaint.setColor(Color.argb(128, Color.red(themeColor), Color.green(themeColor), Color.blue(themeColor)));
            ringPaint.setStyle(Paint.Style.STROKE);
            fgPaint.setColor(Color.WHITE);
            fgPaint.setStyle(Paint.Style.FILL);
            strokePaint.setColor(Color.WHITE);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            accentPaint.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            float r = Math.min(w, h) * 0.46f;

            canvas.drawCircle(cx, cy, r, outerPaint);
            ringPaint.setStrokeWidth(Math.max(2f, r * 0.055f));
            canvas.drawCircle(cx, cy, r * 0.94f, ringPaint);

            if (type == ICON_YOUTUBE) {
                float bw = r * 1.12f;
                float bh = r * 0.80f;
                RectF screen = new RectF(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f);
                accentPaint.setColor(0x38FFFFFF);
                canvas.drawRoundRect(screen, r * 0.24f, r * 0.24f, accentPaint);
                strokePaint.setStrokeWidth(r * 0.075f);
                canvas.drawRoundRect(screen, r * 0.24f, r * 0.24f, strokePaint);
                Path tri = new Path();
                float s = r * 0.34f;
                tri.moveTo(cx - s * 0.48f, cy - s * 0.72f);
                tri.lineTo(cx + s * 0.88f, cy);
                tri.lineTo(cx - s * 0.48f, cy + s * 0.72f);
                tri.close();
                canvas.drawPath(tri, fgPaint);
            } else if (type == ICON_VIDEO) {
                strokePaint.setStrokeWidth(r * 0.075f);
                float bw = r * 1.04f;
                float bh = r * 0.86f;
                float top = cy - bh / 2f;
                RectF body = new RectF(cx - bw / 2f, top, cx + bw / 2f, top + bh);
                canvas.drawRoundRect(body, r * 0.16f, r * 0.16f, strokePaint);
                float barY = top + bh * 0.28f;
                canvas.drawLine(cx - bw / 2f, barY, cx + bw / 2f, barY, strokePaint);
                canvas.drawLine(cx - bw * 0.22f, top, cx - bw * 0.08f, barY, strokePaint);
                canvas.drawLine(cx + bw * 0.08f, top, cx + bw * 0.22f, barY, strokePaint);
                Path tri = new Path();
                float s = r * 0.24f;
                float py = cy + bh * 0.14f;
                tri.moveTo(cx - s * 0.45f, py - s * 0.65f);
                tri.lineTo(cx + s * 0.80f, py);
                tri.lineTo(cx - s * 0.45f, py + s * 0.65f);
                tri.close();
                canvas.drawPath(tri, fgPaint);
            } else if (type == ICON_BOOK) {
                strokePaint.setStrokeWidth(r * 0.075f);
                float bw = r * 1.08f;
                float bh = r * 0.78f;
                float left = cx - bw / 2f;
                float right = cx + bw / 2f;
                float top = cy - bh / 2f;
                float bot = cy + bh / 2f;
                Path book = new Path();
                book.moveTo(cx, top + bh * 0.12f);
                book.quadTo(cx - bw * 0.25f, top - bh * 0.05f, left, top + bh * 0.08f);
                book.lineTo(left, bot);
                book.quadTo(cx - bw * 0.25f, bot - bh * 0.10f, cx, bot + bh * 0.05f);
                book.quadTo(cx + bw * 0.25f, bot - bh * 0.10f, right, bot);
                book.lineTo(right, top + bh * 0.08f);
                book.quadTo(cx + bw * 0.25f, top - bh * 0.05f, cx, top + bh * 0.12f);
                canvas.drawPath(book, strokePaint);
                canvas.drawLine(cx, top + bh * 0.12f, cx, bot + bh * 0.05f, strokePaint);
                accentPaint.setColor(0xFFFBBF24);
                RectF rib = new RectF(cx + bw * 0.14f, top + bh * 0.06f, cx + bw * 0.26f, top + bh * 0.56f);
                canvas.drawRect(rib, accentPaint);
            } else if (type == ICON_GAME) {
                strokePaint.setStrokeWidth(r * 0.075f);
                float bw = r * 1.14f;
                float bh = r * 0.68f;
                RectF pad = new RectF(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f);
                accentPaint.setColor(0x28FFFFFF);
                canvas.drawRoundRect(pad, r * 0.30f, r * 0.30f, accentPaint);
                canvas.drawRoundRect(pad, r * 0.30f, r * 0.30f, strokePaint);
                float dx = cx - bw * 0.25f;
                float dSize = r * 0.16f;
                canvas.drawLine(dx - dSize, cy, dx + dSize, cy, strokePaint);
                canvas.drawLine(dx, cy - dSize, dx, cy + dSize, strokePaint);
                canvas.drawLine(cx - r * 0.08f, cy + r * 0.10f, cx - r * 0.02f, cy + r * 0.10f, strokePaint);
                canvas.drawLine(cx + r * 0.04f, cy + r * 0.10f, cx + r * 0.10f, cy + r * 0.10f, strokePaint);
                float bx = cx + bw * 0.24f;
                accentPaint.setColor(0xFFFDE047);
                canvas.drawCircle(bx - r * 0.09f, cy + r * 0.07f, r * 0.08f, accentPaint);
                accentPaint.setColor(0xFF4ADE80);
                canvas.drawCircle(bx + r * 0.10f, cy - r * 0.07f, r * 0.08f, accentPaint);
            }
        }
    }
}
