package com.projeto.carlauncher;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.File;
import java.util.Locale;

public class VideoPlayerActivity extends Activity implements
        View.OnClickListener, View.OnTouchListener,
        MediaPlayer.OnPreparedListener, MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener,
        SeekBar.OnSeekBarChangeListener {

    private static final int BTN_BACK = 1;
    private static final int BTN_PLAY_PAUSE = 2;
    private static final int BTN_REWIND = 3;
    private static final int BTN_FORWARD = 4;
    private static final int BTN_BRIGHT_DOWN = 5;
    private static final int BTN_BRIGHT_UP = 6;
    private static final int BTN_VOL_DOWN = 7;
    private static final int BTN_VOL_UP = 8;
    private static final int BTN_LOCK = 9;
    private static final int BTN_UNLOCK = 10;

    private VideoView videoView;
    private FrameLayout hudOverlay;
    private LinearLayout lockOverlay;
    private TextView lockHintView;
    private TextView playPauseBtn;
    private TextView timeView;
    private SeekBar seekBar;

    private final Handler handler = new Handler();
    private final ProgressTick progressTick = new ProgressTick(this);
    private final AutoHideHud autoHideHud = new AutoHideHud(this);
    private final UnlockTick unlockTick = new UnlockTick(this);

    private boolean isHudVisible = true;
    private boolean isChildLocked = false;
    private boolean isSeeking = false;
    private int unlockHoldSeconds = 0;
    private String videoPath;
    private String videoUrl;
    private String videoTitle = "Vídeo";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        applyImmersiveMode();

        videoPath = getIntent().getStringExtra("video_path");
        videoUrl = getIntent().getStringExtra("video_url");
        String customTitle = getIntent().getStringExtra("video_title");
        if (videoPath == null && videoUrl == null) {
            Toast.makeText(this, "Vídeo não informado", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        Uri mediaUri;
        if (videoUrl != null && videoUrl.length() > 0) {
            mediaUri = Uri.parse(videoUrl);
            videoTitle = (customTitle != null && customTitle.length() > 0) ? customTitle : "Vídeo Online";
        } else {
            File f = new File(videoPath);
            mediaUri = Uri.fromFile(f);
            videoTitle = (customTitle != null && customTitle.length() > 0)
                    ? customTitle
                    : f.getName().replaceAll("\\.[^.]+$", "").replace("_", " ");
        }

        setContentView(buildLayout());
        videoView.setOnPreparedListener(this);
        videoView.setOnCompletionListener(this);
        videoView.setOnErrorListener(this);
        videoView.setVideoURI(mediaUri);
        videoView.start();
        scheduleAutoHide();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersiveMode();
        handler.post(progressTick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(progressTick);
        handler.removeCallbacks(autoHideHud);
        handler.removeCallbacks(unlockTick);
        if (videoView != null && videoView.isPlaying()) {
            videoView.pause();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyImmersiveMode();
        }
    }

    @Override
    public void onBackPressed() {
        if (isChildLocked) {
            Toast.makeText(this, "Segure o cadeado por 3s para destravar", Toast.LENGTH_SHORT).show();
            return;
        }
        super.onBackPressed();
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
    public void onPrepared(MediaPlayer mp) {
        int dur = videoView.getDuration();
        if (dur > 0) {
            seekBar.setMax(dur);
        }
        updatePlayPauseLabel();
        handler.post(progressTick);
    }

    @Override
    public void onCompletion(MediaPlayer mp) {
        updatePlayPauseLabel();
        showHud();
    }

    @Override
    public boolean onError(MediaPlayer mp, int what, int extra) {
        Toast.makeText(this, "Formato de vídeo incompatível (use MP4 H.264 720p)", Toast.LENGTH_LONG).show();
        return true;
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        Object tag = v.getTag();
        if (tag instanceof Integer && ((Integer) tag) == BTN_UNLOCK) {
            int action = event.getAction();
            if (action == MotionEvent.ACTION_DOWN) {
                unlockHoldSeconds = 0;
                lockHintView.setText("Segurando... 3s para destravar");
                handler.removeCallbacks(unlockTick);
                handler.postDelayed(unlockTick, 1000);
                return true;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                handler.removeCallbacks(unlockTick);
                if (isChildLocked) {
                    lockHintView.setText("Segure por 3 segundos para destravar");
                }
                return true;
            }
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_DOWN && !isChildLocked) {
            if (isHudVisible) {
                hideHud();
            } else {
                showHud();
            }
            return true;
        }
        return false;
    }

    @Override
    public void onClick(View v) {
        if (isChildLocked) return;
        Object tag = v.getTag();
        if (!(tag instanceof Integer)) return;
        int id = (Integer) tag;
        scheduleAutoHide();
        if (id == BTN_BACK) {
            finish();
        } else if (id == BTN_PLAY_PAUSE) {
            if (videoView.isPlaying()) {
                videoView.pause();
            } else {
                videoView.start();
            }
            updatePlayPauseLabel();
        } else if (id == BTN_REWIND) {
            int pos = Math.max(0, videoView.getCurrentPosition() - 15000);
            videoView.seekTo(pos);
            updateProgress();
        } else if (id == BTN_FORWARD) {
            int dur = videoView.getDuration();
            int pos = Math.min(dur > 0 ? dur : Integer.MAX_VALUE, videoView.getCurrentPosition() + 15000);
            videoView.seekTo(pos);
            updateProgress();
        } else if (id == BTN_BRIGHT_DOWN) {
            adjustBrightness(-35);
        } else if (id == BTN_BRIGHT_UP) {
            adjustBrightness(35);
        } else if (id == BTN_VOL_DOWN) {
            adjustVolume(-1);
        } else if (id == BTN_VOL_UP) {
            adjustVolume(1);
        } else if (id == BTN_LOCK) {
            setChildLock(true);
        }
    }

    @Override
    public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
        if (fromUser && videoView != null) {
            videoView.seekTo(progress);
            updateTimeLabel(progress, videoView.getDuration());
        }
    }

    @Override
    public void onStartTrackingTouch(SeekBar sb) {
        isSeeking = true;
        handler.removeCallbacks(autoHideHud);
    }

    @Override
    public void onStopTrackingTouch(SeekBar sb) {
        isSeeking = false;
        scheduleAutoHide();
    }

    private View buildLayout() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        videoView = new VideoView(this);
        FrameLayout.LayoutParams vLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
        );
        videoView.setLayoutParams(vLp);
        root.addView(videoView);

        // Tap surface for showing/hiding HUD
        View tapLayer = new View(this);
        tapLayer.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        tapLayer.setOnTouchListener(this);
        root.addView(tapLayer);

        // HUD Overlay
        hudOverlay = new FrameLayout(this);
        hudOverlay.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        // Top Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(22), dp(14), dp(22), dp(14));
        topBar.setBackgroundColor(0xBB070B14);
        topBar.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
        ));

        topBar.addView(makeBtn("← Voltar", BTN_BACK, 0xFF334155));

        TextView title = new TextView(this);
        title.setText(videoTitle);
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(UiIcons.getRoundedTypeface(this), Typeface.BOLD);
        title.setSingleLine(true);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        tLp.leftMargin = dp(14);
        tLp.rightMargin = dp(12);
        title.setLayoutParams(tLp);
        topBar.addView(title);

        topBar.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_BRIGHT_DOWN, BTN_BRIGHT_DOWN, this, 6));
        topBar.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_BRIGHT_UP, BTN_BRIGHT_UP, this, 6));
        topBar.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_VOL_DOWN, BTN_VOL_DOWN, this, 6));
        topBar.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_VOL_UP, BTN_VOL_UP, this, 6));
        topBar.addView(makeBtn("🔒 Travar", BTN_LOCK, 0xFFDC2626));

        hudOverlay.addView(topBar);

        // Bottom Controls Bar
        LinearLayout botBar = new LinearLayout(this);
        botBar.setOrientation(LinearLayout.VERTICAL);
        botBar.setPadding(dp(26), dp(12), dp(26), dp(16));
        botBar.setBackgroundColor(0xCC070B14);
        botBar.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
        ));

        seekBar = new SeekBar(this);
        seekBar.setOnSeekBarChangeListener(this);
        botBar.addView(seekBar);

        LinearLayout ctrlRow = new LinearLayout(this);
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        ctrlRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        crLp.topMargin = dp(8);
        ctrlRow.setLayoutParams(crLp);

        ctrlRow.addView(makeBtn("⏪ -15s", BTN_REWIND, 0xFF334155));
        playPauseBtn = makeBtn("⏸ Pausar", BTN_PLAY_PAUSE, 0xFF2563EB);
        ctrlRow.addView(playPauseBtn);
        ctrlRow.addView(makeBtn("⏩ +15s", BTN_FORWARD, 0xFF334155));

        timeView = new TextView(this);
        timeView.setText("00:00 / 00:00");
        timeView.setTextColor(0xFFE2E8F0);
        timeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        timeView.setGravity(Gravity.END);
        timeView.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        ));
        ctrlRow.addView(timeView);

        botBar.addView(ctrlRow);
        hudOverlay.addView(botBar);
        root.addView(hudOverlay);

        // Child Lock Overlay (transparent so video keeps playing unobstructed, small padlock in corner!)
        lockOverlay = new LinearLayout(this);
        lockOverlay.setOrientation(LinearLayout.VERTICAL);
        lockOverlay.setGravity(Gravity.TOP | Gravity.END);
        lockOverlay.setPadding(dp(20), dp(18), dp(20), dp(18));
        lockOverlay.setClickable(true);
        lockOverlay.setVisibility(View.GONE);

        TextView unlockBtn = new TextView(this);
        unlockBtn.setText("🔒 Segurar 3s");
        unlockBtn.setTextColor(Color.WHITE);
        unlockBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        unlockBtn.setPadding(dp(16), dp(10), dp(16), dp(10));
        GradientDrawable uBg = new GradientDrawable();
        uBg.setColor(0xAA0F172A);
        uBg.setCornerRadius(dp(18));
        uBg.setStroke(dp(1), 0x66FFFFFF);
        unlockBtn.setBackground(uBg);
        unlockBtn.setTag(BTN_UNLOCK);
        unlockBtn.setOnTouchListener(this);
        lockOverlay.addView(unlockBtn);

        lockHintView = new TextView(this);
        lockHintView.setText("Segure por 3 segundos para destravar");
        lockHintView.setTextColor(0xCCFFFFFF);
        lockHintView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        lockHintView.setPadding(dp(6), dp(4), dp(6), dp(4));
        lockOverlay.addView(lockHintView);

        root.addView(lockOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        return root;
    }

    private TextView makeBtn(String label, int tagId, int color) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTypeface(UiIcons.getRoundedTypeface(this), Typeface.BOLD);
        tv.setPadding(dp(14), dp(9), dp(14), dp(9));
        tv.setClickable(true);
        tv.setTag(tagId);
        tv.setOnClickListener(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.leftMargin = dp(8);
        tv.setLayoutParams(lp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(14));
        tv.setBackground(bg);
        return tv;
    }

    void updateProgress() {
        if (videoView == null) return;
        if (!isSeeking) {
            int pos = videoView.getCurrentPosition();
            int dur = videoView.getDuration();
            if (dur > 0) {
                seekBar.setMax(dur);
                seekBar.setProgress(pos);
            }
            updateTimeLabel(pos, dur);
        }
        handler.postDelayed(progressTick, 1000);
    }

    private void updateTimeLabel(int posMs, int durMs) {
        timeView.setText(formatMs(posMs) + " / " + formatMs(durMs));
    }

    private String formatMs(int ms) {
        if (ms < 0) ms = 0;
        int totalSec = ms / 1000;
        int min = totalSec / 60;
        int sec = totalSec % 60;
        return String.format(Locale.US, "%02d:%02d", min, sec);
    }

    private void updatePlayPauseLabel() {
        if (playPauseBtn != null && videoView != null) {
            playPauseBtn.setText(videoView.isPlaying() ? "⏸ Pausar" : "▶ Reproduzir");
        }
    }

    private void showHud() {
        isHudVisible = true;
        hudOverlay.setVisibility(View.VISIBLE);
        scheduleAutoHide();
    }

    void hideHud() {
        isHudVisible = false;
        hudOverlay.setVisibility(View.GONE);
    }

    private void scheduleAutoHide() {
        handler.removeCallbacks(autoHideHud);
        handler.postDelayed(autoHideHud, 4500);
    }

    private void setChildLock(boolean locked) {
        isChildLocked = locked;
        if (locked) {
            hideHud();
            lockOverlay.setVisibility(View.VISIBLE);
            lockHintView.setText("Segure por 3 segundos para destravar");
        } else {
            lockOverlay.setVisibility(View.GONE);
            showHud();
            Toast.makeText(this, "Controles destravados", Toast.LENGTH_SHORT).show();
        }
    }

    void onUnlockTick() {
        if (!isChildLocked) return;
        unlockHoldSeconds++;
        if (unlockHoldSeconds >= 3) {
            setChildLock(false);
        } else {
            lockHintView.setText("Segurando... " + (3 - unlockHoldSeconds) + "s para destravar");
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
        } catch (Exception ignored) {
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

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        ));
    }

    private static class ProgressTick implements Runnable {
        private final VideoPlayerActivity activity;

        ProgressTick(VideoPlayerActivity activity) {
            this.activity = activity;
        }

        @Override
        public void run() {
            activity.updateProgress();
        }
    }

    private static class AutoHideHud implements Runnable {
        private final VideoPlayerActivity activity;

        AutoHideHud(VideoPlayerActivity activity) {
            this.activity = activity;
        }

        @Override
        public void run() {
            activity.hideHud();
        }
    }

    private static class UnlockTick implements Runnable {
        private final VideoPlayerActivity activity;

        UnlockTick(VideoPlayerActivity activity) {
            this.activity = activity;
        }

        @Override
        public void run() {
            activity.onUnlockTick();
        }
    }
}
