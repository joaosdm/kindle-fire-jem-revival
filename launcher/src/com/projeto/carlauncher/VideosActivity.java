package com.projeto.carlauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.ThumbnailUtils;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class VideosActivity extends Activity implements View.OnClickListener {

    private static final int BTN_BACK = 1;
    private static final ExecutorService THUMB_EXEC = Executors.newSingleThreadExecutor();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private static final class VideoPathTag {
        final String path;

        VideoPathTag(String path) {
            this.path = path;
        }
    }

    private LinearLayout gridContainer;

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
        populateVideos();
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
        if (tag instanceof Integer && ((Integer) tag) == BTN_BACK) {
            finish();
        } else if (tag instanceof VideoPathTag) {
            Intent it = new Intent(this, VideoPlayerActivity.class);
            it.putExtra("video_path", ((VideoPathTag) tag).path);
            startActivity(it);
        }
    }

    private View buildLayout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(28), dp(18), dp(28), dp(16));
        root.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF070B14, 0xFF172554, 0xFF0F172A}
        ));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = new TextView(this);
        back.setText("← Início");
        back.setTextColor(Color.WHITE);
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        back.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        back.setPadding(dp(15), dp(9), dp(15), dp(9));
        back.setClickable(true);
        back.setTag(BTN_BACK);
        back.setOnClickListener(this);
        GradientDrawable bBg = new GradientDrawable();
        bBg.setColor(0xFF1E293B);
        bBg.setCornerRadius(dp(18));
        back.setBackground(bBg);
        header.addView(back);

        TextView title = new TextView(this);
        title.setText("Meus Vídeos Offline (Player Nativo)");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        tLp.leftMargin = dp(16);
        title.setLayoutParams(tLp);
        header.addView(title);

        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        );
        sLp.topMargin = dp(16);
        scroll.setLayoutParams(sLp);

        gridContainer = new LinearLayout(this);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(gridContainer);
        root.addView(scroll);
        return root;
    }

    private void populateVideos() {
        gridContainer.removeAllViews();
        List<File> videos = BookRepository.listVideos();
        if (videos.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Nenhum vídeo offline em /sdcard/Movies/.\n\nUse o script scripts/download_kids_videos.sh no PC para baixar episódios do YouTube em MP4 720p H.264 direto para o tablet!");
            empty.setTextColor(0xFFCBD5E1);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            empty.setPadding(dp(24), dp(24), dp(24), dp(24));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0x881E293B);
            bg.setCornerRadius(dp(16));
            empty.setBackground(bg);
            gridContainer.addView(empty);
            return;
        }

        int cols = 3;
        for (int i = 0; i < videos.size(); i += cols) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            rLp.bottomMargin = dp(14);
            row.setLayoutParams(rLp);

            for (int c = 0; c < cols; c++) {
                int idx = i + c;
                if (idx < videos.size()) {
                    row.addView(makeVideoCard(videos.get(idx), c < cols - 1));
                } else {
                    View sp = new View(this);
                    sp.setLayoutParams(new LinearLayout.LayoutParams(0, dp(10), 1f));
                    row.addView(sp);
                }
            }
            gridContainer.addView(row);
        }
    }

    private View makeVideoCard(File file, boolean withRightMargin) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setTag(new VideoPathTag(file.getAbsolutePath()));
        card.setOnClickListener(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        if (withRightMargin) lp.rightMargin = dp(12);
        card.setLayoutParams(lp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xCC1E293B);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0x33FFFFFF);
        card.setBackground(bg);

        FrameLayout thumbBox = new FrameLayout(this);
        thumbBox.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(164)
        ));
        thumbBox.setBackgroundColor(0xFF0F172A);

        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));
        thumbBox.addView(iv);

        String path = file.getAbsolutePath();
        Bitmap cached = MainActivity.VIDEO_THUMB_CACHE.get(path);
        if (cached != null) {
            iv.setImageBitmap(cached);
        } else {
            THUMB_EXEC.execute(new MainActivity.AsyncVideoThumbTask(uiHandler, iv, path));
        }

        TextView playBadge = new TextView(this);
        playBadge.setText("▶");
        playBadge.setTextColor(Color.WHITE);
        playBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        playBadge.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams pLp = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER);
        playBadge.setLayoutParams(pLp);
        GradientDrawable pBg = new GradientDrawable();
        pBg.setColor(0xAA2563EB);
        pBg.setCornerRadius(dp(24));
        playBadge.setBackground(pBg);
        thumbBox.addView(playBadge);

        card.addView(thumbBox);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(12), dp(10), dp(12), dp(10));

        TextView name = new TextView(this);
        name.setText(file.getName().replaceAll("\\.[^.]+$", ""));
        name.setTextColor(Color.WHITE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);

        long mb = Math.max(1, file.length() / (1024 * 1024));
        TextView meta = new TextView(this);
        meta.setText("Offline • " + mb + " MB • Toque para assistir");
        meta.setTextColor(0xFF94A3B8);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);

        info.addView(name);
        info.addView(meta);
        card.addView(info);
        return card;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        ));
    }
}
