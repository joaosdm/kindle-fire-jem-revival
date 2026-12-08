package com.projeto.carlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class ReaderActivity extends Activity implements View.OnClickListener, View.OnTouchListener {

    private static final int BTN_BACK = 1;
    private static final int BTN_TOC = 2;
    private static final int BTN_SMALLER = 3;
    private static final int BTN_BIGGER = 4;
    private static final int BTN_THEME = 5;
    private static final int BTN_BRIGHT_DOWN = 6;
    private static final int BTN_BRIGHT_UP = 7;
    private static final int BTN_VOL_DOWN = 8;
    private static final int BTN_VOL_UP = 9;
    private static final int BTN_PREV_PAGE = 10;
    private static final int BTN_NEXT_PAGE = 11;
    private static final int BTN_ROTATE = 12;

    private boolean isPortraitMode = false;

    private static final String[] THEME_NAMES = new String[]{"Sépia", "Papel", "Noturno", "AMOLED"};

    private LinearLayout root;
    private TextView titleView;
    private LinearLayout bookSpread;
    private View spineView;

    // Left & Right page containers (used for BOTH illustrated spread and 2-page text spread!)
    private LinearLayout leftPageBox;
    private LinearLayout rightPageBox;
    private ImageView illustrationView;
    private ImageView rightIllustrationView;
    private TextView leftPageHeader;
    private TextView leftPageBody;
    private TextView rightPageHeader;
    private TextView rightPageBody;

    private TextView progressTextView;
    private View progressFillView;
    private TextView prevBtn;
    private TextView nextBtn;

    private int fontSizeSp = 19;
    private int themeMode = 0; // 0 = Sépia, 1 = Papel, 2 = Noturno, 3 = AMOLED

    private String bookPath;
    private String bookId;
    private String bookTitle = "Leitura";
    private List<BookRepository.Chapter> chapters = new ArrayList<BookRepository.Chapter>();
    private int currentChapter = 0;

    // Paginated text spreads inside the current chapter (each spread = 2 pages: left + right)
    private List<String> chapterPages = new ArrayList<String>();
    private int currentSpread = 0; // spread 0 = pages 0 & 1, spread 1 = pages 2 & 3 ...

    private float touchDownX = 0f;
    private float touchDownY = 0f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersiveMode();

        bookPath = getIntent().getStringExtra("book_path");
        int savedSpread = 0;

        if (bookPath != null) {
            BookRepository.FullBook full = BookRepository.loadFullBook(bookPath);
            if (full != null && !full.chapters.isEmpty()) {
                bookId = full.meta.id;
                bookTitle = full.meta.title;
                chapters = full.chapters;
                currentChapter = Math.min(BookRepository.getSavedChapter(this, bookId), chapters.size() - 1);
                savedSpread = BookRepository.getSavedScroll(this, bookId);
            }
        }

        if (chapters.isEmpty()) {
            String title = getIntent().getStringExtra("title");
            String content = getIntent().getStringExtra("content");
            if (title != null) bookTitle = title;
            if (content == null) content = "Conteúdo indisponível.";
            content = content.replace("\\r\\n", "\n").replace("\\n", "\n");
            chapters.add(new BookRepository.Chapter(bookTitle, content, null));
            currentChapter = 0;
        }

        setContentView(buildLayout());
        applyTheme();

        final int initSpread = Math.max(0, savedSpread);
        bookSpread.post(new InitialRenderTask(this, initSpread));
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersiveMode();
    }

    @Override
    protected void onPause() {
        super.onPause();
        persistProgress();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyImmersiveMode();
        if (bookSpread != null) {
            bookSpread.post(new InitialRenderTask(this, currentSpread));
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

    private void persistProgress() {
        if (bookPath != null && bookId != null && !chapters.isEmpty()) {
            BookRepository.saveProgress(this, bookPath, bookId, currentChapter, currentSpread, chapters.size());
        }
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN) {
            touchDownX = event.getX();
            touchDownY = event.getY();
            return true;
        } else if (action == MotionEvent.ACTION_UP) {
            float dx = event.getX() - touchDownX;
            float dy = Math.abs(event.getY() - touchDownY);
            if (Math.abs(dx) > dp(45) && Math.abs(dx) > dy) {
                if (dx < 0) {
                    goNextPage();
                } else {
                    goPrevPage();
                }
                return true;
            }
            // Toque simples na esquerda ou direita da página também folheia!
            if (Math.abs(dx) < dp(20) && dy < dp(20)) {
                int w = v.getWidth();
                if (w > 0) {
                    if (event.getX() < w * 0.35f) {
                        goPrevPage();
                    } else if (event.getX() > w * 0.65f) {
                        goNextPage();
                    }
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public void onClick(View v) {
        Object tag = v.getTag();
        if (!(tag instanceof Integer)) return;
        int id = (Integer) tag;
        if (id == BTN_BACK) {
            persistProgress();
            finish();
        } else if (id == BTN_TOC) {
            showTableOfContents();
        } else if (id == BTN_SMALLER) {
            if (fontSizeSp > 14) {
                fontSizeSp -= 2;
                paginateAndRender(0, 0);
            }
        } else if (id == BTN_BIGGER) {
            if (fontSizeSp < 30) {
                fontSizeSp += 2;
                paginateAndRender(0, 0);
            }
        } else if (id == BTN_THEME) {
            themeMode = (themeMode + 1) % 4;
            applyTheme();
            Toast.makeText(this, "Tema: " + THEME_NAMES[themeMode], Toast.LENGTH_SHORT).show();
        } else if (id == BTN_BRIGHT_DOWN) {
            adjustBrightness(-35);
        } else if (id == BTN_BRIGHT_UP) {
            adjustBrightness(35);
        } else if (id == BTN_VOL_DOWN) {
            adjustVolume(-1);
        } else if (id == BTN_VOL_UP) {
            adjustVolume(1);
        } else if (id == BTN_PREV_PAGE) {
            goPrevPage();
        } else if (id == BTN_NEXT_PAGE) {
            goNextPage();
        } else if (id == BTN_ROTATE) {
            isPortraitMode = !isPortraitMode;
            setRequestedOrientation(isPortraitMode
                    ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            Toast.makeText(this, isPortraitMode ? "Modo Vertical (1 página grande)" : "Modo Horizontal (2 páginas)", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean isComicBook() {
        if (chapters.isEmpty()) return false;
        BookRepository.Chapter ch = chapters.get(currentChapter);
        return ch.imagePath != null && (ch.content == null || ch.content.trim().length() == 0);
    }

    private void goNextPage() {
        BookRepository.Chapter ch = chapters.get(currentChapter);
        if (isComicBook()) {
            int step = isPortraitMode ? 1 : 2;
            if (currentChapter + step < chapters.size()) {
                currentChapter += step;
                paginateAndRender(0, 1);
                persistProgress();
            } else if (currentChapter + 1 < chapters.size()) {
                currentChapter = chapters.size() - 1;
                paginateAndRender(0, 1);
                persistProgress();
            }
            return;
        }
        if (ch.imagePath != null) {
            if (currentChapter < chapters.size() - 1) {
                currentChapter++;
                paginateAndRender(0, 1);
                persistProgress();
            }
            return;
        }
        int perSpread = isPortraitMode ? 1 : 2;
        int totalSpreads = Math.max(1, (chapterPages.size() + perSpread - 1) / perSpread);
        if (currentSpread < totalSpreads - 1) {
            currentSpread++;
            renderCurrentSpread(1);
            persistProgress();
        } else if (currentChapter < chapters.size() - 1) {
            currentChapter++;
            paginateAndRender(0, 1);
            persistProgress();
        }
    }

    private void goPrevPage() {
        BookRepository.Chapter ch = chapters.get(currentChapter);
        if (isComicBook()) {
            int step = isPortraitMode ? 1 : 2;
            if (currentChapter > 0) {
                currentChapter = Math.max(0, currentChapter - step);
                paginateAndRender(0, -1);
                persistProgress();
            }
            return;
        }
        if (ch.imagePath != null) {
            if (currentChapter > 0) {
                currentChapter--;
                paginateAndRender(0, -1);
                persistProgress();
            }
            return;
        }
        if (currentSpread > 0) {
            currentSpread--;
            renderCurrentSpread(-1);
            persistProgress();
        } else if (currentChapter > 0) {
            currentChapter--;
            paginateAndRender(9999, -1);
            persistProgress();
        }
    }

    private void showTableOfContents() {
        if (chapters.size() <= 1) {
            Toast.makeText(this, "Este livro possui apenas 1 seção", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[chapters.size()];
        for (int i = 0; i < chapters.size(); i++) {
            String prefix = (i == currentChapter) ? "▶ " : "";
            names[i] = prefix + (i + 1) + ". " + chapters.get(i).title;
        }
        new AlertDialog.Builder(this)
                .setTitle("Sumário — " + bookTitle)
                .setItems(names, new TocItemClick(this))
                .setNegativeButton("Fechar", null)
                .show();
    }

    void jumpToChapter(int index) {
        if (index >= 0 && index < chapters.size()) {
            currentChapter = index;
            paginateAndRender(0, 1);
            persistProgress();
        }
    }

    void paginateAndRender(int targetSpread, int animDir) {
        BookRepository.Chapter ch = chapters.get(currentChapter);
        titleView.setText(bookTitle);

        if (ch.imagePath != null) {
            chapterPages.clear();
            chapterPages.add(ch.content);
            currentSpread = 0;
            renderIllustratedPage(ch, animDir);
            return;
        }

        // Pagina o texto do capítulo para caber 100% visível em cada folha (sem scroll!)
        int cols = isPortraitMode ? 1 : 2;
        int pageW = Math.max(dp(260), (bookSpread.getWidth() / cols) - dp(68));
        int pageH = Math.max(dp(240), bookSpread.getHeight() - dp(96));
        chapterPages = splitTextIntoPages(ch.content, pageW, pageH);

        int totalSpreads = Math.max(1, (chapterPages.size() + cols - 1) / cols);
        currentSpread = Math.max(0, Math.min(targetSpread, totalSpreads - 1));
        renderCurrentSpread(animDir);
    }

    private List<String> splitTextIntoPages(String text, int widthPx, int heightPx) {
        List<String> pages = new ArrayList<String>();
        if (text == null || text.trim().length() == 0) {
            pages.add("");
            return pages;
        }
        TextPaint paint = new TextPaint();
        paint.setTypeface(Typeface.SERIF);
        paint.setTextSize(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, fontSizeSp, getResources().getDisplayMetrics()
        ));

        StaticLayout layout = new StaticLayout(
                text, paint, widthPx, Layout.Alignment.ALIGN_NORMAL, 1.38f, dp(3), true
        );
        int totalLines = layout.getLineCount();
        int startLine = 0;
        while (startLine < totalLines) {
            int startY = layout.getLineTop(startLine);
            int endLine = startLine;
            while (endLine < totalLines && (layout.getLineBottom(endLine) - startY) <= heightPx) {
                endLine++;
            }
            if (endLine == startLine) {
                endLine = startLine + 1;
            }
            int charStart = layout.getLineStart(startLine);
            int charEnd = layout.getLineEnd(endLine - 1);
            String chunk = text.substring(charStart, charEnd).trim();
            if (chunk.length() > 0) {
                pages.add(chunk);
            }
            startLine = endLine;
        }
        if (pages.isEmpty()) {
            pages.add(text);
        }
        return pages;
    }

    private void renderIllustratedPage(BookRepository.Chapter ch, int animDir) {
        if (isComicBook()) {
            leftPageBox.setPadding(dp(8), dp(8), dp(8), dp(8));
            rightPageBox.setPadding(dp(6), dp(8), dp(8), dp(8));
            illustrationView.setVisibility(View.VISIBLE);
            leftPageHeader.setVisibility(View.GONE);
            leftPageBody.setVisibility(View.GONE);
            rightPageHeader.setVisibility(View.GONE);
            rightPageBody.setVisibility(View.GONE);

            if (isPortraitMode) {
                // Modo Vertical: 1 página inteira gigante ocupando 100% da tela!
                spineView.setVisibility(View.GONE);
                rightPageBox.setVisibility(View.GONE);
                Bitmap leftBmp = BookRepository.loadScaledBitmap(ch.imagePath, dp(720), dp(1050));
                if (leftBmp != null) {
                    illustrationView.setImageBitmap(leftBmp);
                }
                int total = chapters.size();
                int pct = Math.min(100, Math.round(((currentChapter + 1) * 100f) / total));
                progressTextView.setText("Página " + (currentChapter + 1) + " de " + total + " (Vertical) • Deslize para folhear");
                updateProgressUI(pct, currentChapter > 0, currentChapter + 1 < total);
                animatePageTurn(animDir);
                return;
            }

            // Modo Horizontal: folha dupla (2 páginas lado a lado!)
            spineView.setVisibility(View.VISIBLE);
            rightPageBox.setVisibility(View.VISIBLE);
            Bitmap leftBmp = BookRepository.loadScaledBitmap(ch.imagePath, dp(520), dp(620));
            if (leftBmp != null) {
                illustrationView.setImageBitmap(leftBmp);
            }

            if (currentChapter + 1 < chapters.size() && chapters.get(currentChapter + 1).imagePath != null) {
                rightIllustrationView.setVisibility(View.VISIBLE);
                Bitmap rightBmp = BookRepository.loadScaledBitmap(chapters.get(currentChapter + 1).imagePath, dp(520), dp(620));
                if (rightBmp != null) {
                    rightIllustrationView.setImageBitmap(rightBmp);
                }
            } else {
                rightIllustrationView.setVisibility(View.GONE);
            }

            int total = chapters.size();
            int rightNum = Math.min(total, currentChapter + 2);
            int pct = Math.min(100, Math.round((rightNum * 100f) / total));
            progressTextView.setText("Páginas " + (currentChapter + 1) + "–" + rightNum + " de " + total + "  •  Deslize ou toque nas bordas para folhear");
            updateProgressUI(pct, currentChapter > 0, currentChapter + 2 < total);
            animatePageTurn(animDir);
            return;
        }

        spineView.setVisibility(View.VISIBLE);
        rightPageBox.setVisibility(View.VISIBLE);
        leftPageBox.setPadding(dp(28), dp(22), dp(26), dp(22));
        rightPageBox.setPadding(dp(26), dp(22), dp(28), dp(22));
        illustrationView.setVisibility(View.VISIBLE);
        rightIllustrationView.setVisibility(View.GONE);
        leftPageHeader.setVisibility(View.GONE);
        leftPageBody.setVisibility(View.GONE);
        rightPageHeader.setVisibility(View.VISIBLE);
        rightPageBody.setVisibility(View.VISIBLE);

        leftPageBox.setGravity(Gravity.CENTER);
        rightPageBox.setGravity(Gravity.CENTER);

        Bitmap bmp = BookRepository.loadScaledBitmap(ch.imagePath, dp(520), dp(460));
        if (bmp != null) {
            illustrationView.setImageBitmap(bmp);
        }
        rightPageHeader.setText(ch.title);
        rightPageHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        rightPageHeader.setGravity(Gravity.CENTER);

        rightPageBody.setText(ch.content);
        rightPageBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(24, fontSizeSp + 6));
        rightPageBody.setGravity(Gravity.CENTER);

        int total = chapters.size();
        int pct = Math.min(100, Math.round(((currentChapter + 1) * 100f) / total));
        progressTextView.setText("Página " + (currentChapter + 1) + " de " + total + "  •  Deslize ou toque nas bordas para folhear");
        updateProgressUI(pct, currentChapter > 0, currentChapter < total - 1);
        animatePageTurn(animDir);
    }

    private void renderCurrentSpread(int animDir) {
        BookRepository.Chapter ch = chapters.get(currentChapter);

        leftPageBox.setPadding(dp(28), dp(22), dp(26), dp(22));
        rightPageBox.setPadding(dp(26), dp(22), dp(28), dp(22));
        illustrationView.setVisibility(View.GONE);
        rightIllustrationView.setVisibility(View.GONE);
        leftPageHeader.setVisibility(View.VISIBLE);
        leftPageBody.setVisibility(View.VISIBLE);

        leftPageBox.setGravity(Gravity.TOP);
        rightPageBox.setGravity(Gravity.TOP);

        int perSpread = isPortraitMode ? 1 : 2;
        int leftIdx = currentSpread * perSpread;
        int rightIdx = leftIdx + 1;

        leftPageHeader.setText(leftIdx == 0 ? ch.title : (bookTitle + " • Pág. " + (leftIdx + 1)));
        leftPageHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, leftIdx == 0 ? 21 : 13);
        leftPageBody.setText(leftIdx < chapterPages.size() ? chapterPages.get(leftIdx) : "");
        leftPageBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp);
        leftPageBody.setGravity(Gravity.START);

        if (isPortraitMode) {
            spineView.setVisibility(View.GONE);
            rightPageBox.setVisibility(View.GONE);
        } else {
            spineView.setVisibility(View.VISIBLE);
            rightPageBox.setVisibility(View.VISIBLE);
            rightPageHeader.setVisibility(View.VISIBLE);
            rightPageBody.setVisibility(View.VISIBLE);
            if (rightIdx < chapterPages.size()) {
                rightPageHeader.setText("Pág. " + (rightIdx + 1) + " de " + chapterPages.size());
                rightPageHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                rightPageHeader.setGravity(Gravity.END);
                rightPageBody.setText(chapterPages.get(rightIdx));
                rightPageBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp);
                rightPageBody.setGravity(Gravity.START);
            } else {
                rightPageHeader.setText("");
                rightPageBody.setText("");
            }
        }

        int totalCh = chapters.size();
        int totalSpreads = Math.max(1, (chapterPages.size() + perSpread - 1) / perSpread);
        int pct = Math.min(100, Math.round(((currentChapter + 1) * 100f) / totalCh));
        progressTextView.setText("Cap. " + (currentChapter + 1) + "/" + totalCh
                + "  •  Folha " + (currentSpread + 1) + "/" + totalSpreads
                + "  (" + pct + "%)");

        boolean hasPrev = currentSpread > 0 || currentChapter > 0;
        boolean hasNext = currentSpread < totalSpreads - 1 || currentChapter < totalCh - 1;
        updateProgressUI(pct, hasPrev, hasNext);
        animatePageTurn(animDir);
    }

    private void updateProgressUI(int pct, boolean hasPrev, boolean hasNext) {
        LinearLayout.LayoutParams fillLp = (LinearLayout.LayoutParams) progressFillView.getLayoutParams();
        fillLp.weight = Math.max(0.02f, pct / 100f);
        progressFillView.setLayoutParams(fillLp);
        prevBtn.setAlpha(hasPrev ? 1f : 0.35f);
        nextBtn.setAlpha(hasNext ? 1f : 0.35f);
    }

    private void animatePageTurn(int dir) {
        if (dir == 0 || bookSpread == null) return;
        float startX = (dir > 0) ? dp(48) : -dp(48);
        bookSpread.setTranslationX(startX);
        bookSpread.setAlpha(0.25f);
        bookSpread.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(190)
                .setInterpolator(new DecelerateInterpolator())
                .start();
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
            int pct = Math.round((next / 255f) * 100f);
            Toast.makeText(this, "Brilho: " + pct + "%", Toast.LENGTH_SHORT).show();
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
            int pct = (max > 0) ? Math.round((next * 100f) / max) : 0;
            Toast.makeText(this, "Volume: " + pct + "%", Toast.LENGTH_SHORT).show();
        }
    }

    private View buildLayout() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(26), dp(14), dp(26), dp(14));

        // Top toolbar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        bar.addView(makeControlBtn("← Biblioteca", BTN_BACK));
        bar.addView(makeControlBtn("Sumário", BTN_TOC));

        titleView = new TextView(this);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        titleView.setTypeface(UiIcons.getRoundedTypeface(this), Typeface.BOLD);
        titleView.setSingleLine(true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        tlp.leftMargin = dp(14);
        tlp.rightMargin = dp(10);
        titleView.setLayoutParams(tlp);
        bar.addView(titleView);

        bar.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_BRIGHT_DOWN, BTN_BRIGHT_DOWN, this, 6));
        bar.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_BRIGHT_UP, BTN_BRIGHT_UP, this, 6));
        bar.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_VOL_DOWN, BTN_VOL_DOWN, this, 6));
        bar.addView(UiIcons.createControlIconButton(this, UiIcons.ICON_VOL_UP, BTN_VOL_UP, this, 6));
        bar.addView(makeControlBtn("A-", BTN_SMALLER));
        bar.addView(makeControlBtn("A+", BTN_BIGGER));
        bar.addView(makeControlBtn("📱 Girar", BTN_ROTATE));
        bar.addView(makeControlBtn("Tema", BTN_THEME));

        root.addView(bar);

        // Open Book 2-Page Spread (NO ScrollView! Swipe/Tap to turn page!)
        bookSpread = new LinearLayout(this);
        bookSpread.setOrientation(LinearLayout.HORIZONTAL);
        bookSpread.setClickable(true);
        bookSpread.setOnTouchListener(this);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        );
        spLp.topMargin = dp(12);
        spLp.bottomMargin = dp(12);
        bookSpread.setLayoutParams(spLp);

        // Left Page
        leftPageBox = new LinearLayout(this);
        leftPageBox.setOrientation(LinearLayout.VERTICAL);
        leftPageBox.setPadding(dp(28), dp(22), dp(26), dp(22));
        leftPageBox.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
        ));

        illustrationView = new ImageView(this);
        illustrationView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        illustrationView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT
        ));
        illustrationView.setVisibility(View.GONE);
        leftPageBox.addView(illustrationView);

        leftPageHeader = new TextView(this);
        leftPageHeader.setTypeface(Typeface.SERIF, Typeface.BOLD);
        LinearLayout.LayoutParams lhLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lhLp.bottomMargin = dp(12);
        leftPageHeader.setLayoutParams(lhLp);
        leftPageBox.addView(leftPageHeader);

        leftPageBody = new TextView(this);
        leftPageBody.setTypeface(Typeface.SERIF);
        leftPageBody.setLineSpacing(dp(3), 1.38f);
        leftPageBox.addView(leftPageBody);

        // Center Book Spine Crease
        spineView = new View(this);
        spineView.setLayoutParams(new LinearLayout.LayoutParams(dp(12), LinearLayout.LayoutParams.MATCH_PARENT));

        // Right Page
        rightPageBox = new LinearLayout(this);
        rightPageBox.setOrientation(LinearLayout.VERTICAL);
        rightPageBox.setPadding(dp(26), dp(22), dp(28), dp(22));
        rightPageBox.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
        ));

        rightIllustrationView = new ImageView(this);
        rightIllustrationView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        rightIllustrationView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT
        ));
        rightIllustrationView.setVisibility(View.GONE);
        rightPageBox.addView(rightIllustrationView);

        rightPageHeader = new TextView(this);
        rightPageHeader.setTypeface(Typeface.SERIF, Typeface.BOLD);
        LinearLayout.LayoutParams rhLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rhLp.bottomMargin = dp(12);
        rightPageHeader.setLayoutParams(rhLp);
        rightPageBox.addView(rightPageHeader);

        rightPageBody = new TextView(this);
        rightPageBody.setTypeface(Typeface.SERIF);
        rightPageBody.setLineSpacing(dp(3), 1.38f);
        rightPageBox.addView(rightPageBody);

        bookSpread.addView(leftPageBox);
        bookSpread.addView(spineView);
        bookSpread.addView(rightPageBox);
        root.addView(bookSpread);

        // Bottom page turn bar
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);

        prevBtn = makeControlBtn("← Página Anterior", BTN_PREV_PAGE);
        bottomBar.addView(prevBtn);

        LinearLayout progBox = new LinearLayout(this);
        progBox.setOrientation(LinearLayout.VERTICAL);
        progBox.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        progLp.leftMargin = dp(18);
        progLp.rightMargin = dp(18);
        progBox.setLayoutParams(progLp);

        progressTextView = new TextView(this);
        progressTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        progressTextView.setGravity(Gravity.CENTER);
        progBox.addView(progressTextView);

        LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(6)
        );
        trackLp.topMargin = dp(5);
        track.setLayoutParams(trackLp);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(0x4464748B);
        trackBg.setCornerRadius(dp(4));
        track.setBackground(trackBg);

        progressFillView = new View(this);
        progressFillView.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.1f));
        GradientDrawable fillBg = new GradientDrawable();
        fillBg.setColor(0xFF10B981);
        fillBg.setCornerRadius(dp(4));
        progressFillView.setBackground(fillBg);

        View rest = new View(this);
        rest.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.9f));
        track.addView(progressFillView);
        track.addView(rest);
        progBox.addView(track);
        bottomBar.addView(progBox);

        nextBtn = makeControlBtn("Próxima Página →", BTN_NEXT_PAGE);
        bottomBar.addView(nextBtn);

        root.addView(bottomBar);
        return root;
    }

    private TextView makeControlBtn(String label, int tagId) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(UiIcons.getRoundedTypeface(this), Typeface.BOLD);
        tv.setPadding(dp(12), dp(8), dp(12), dp(8));
        tv.setClickable(true);
        tv.setTag(tagId);
        tv.setOnClickListener(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.leftMargin = dp(6);
        tv.setLayoutParams(lp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF161D29);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0x26FFFFFF);
        tv.setBackground(bg);
        return tv;
    }

    private void applyTheme() {
        int outerBg, pageBg, borderCol, titleCol, bodyCol, subCol, spineMid;
        if (themeMode == 0) { // Sépia (livro clássico aconchegante)
            outerBg = 0xFFE6D5B8;
            pageBg = 0xFFFAF3E3;
            borderCol = 0xFFD4BE98;
            titleCol = 0xFF3E2723;
            bodyCol = 0xFF2D1E12;
            subCol = 0xFF5D4037;
            spineMid = 0x55A1887F;
        } else if (themeMode == 1) { // Papel
            outerBg = 0xFFE2E8F0;
            pageBg = 0xFFFFFFFF;
            borderCol = 0xFFCBD5E1;
            titleCol = 0xFF0F172A;
            bodyCol = 0xFF1E293B;
            subCol = 0xFF475569;
            spineMid = 0x4464748B;
        } else if (themeMode == 2) { // Noturno
            outerBg = 0xFF090D16;
            pageBg = 0xFF131C31;
            borderCol = 0xFF1E293B;
            titleCol = 0xFFF8FAFC;
            bodyCol = 0xFFE2E8F0;
            subCol = 0xFF94A3B8;
            spineMid = 0x88000000;
        } else { // AMOLED
            outerBg = 0xFF000000;
            pageBg = 0xFF0A0A0A;
            borderCol = 0xFF1F2937;
            titleCol = 0xFFF8FAFC;
            bodyCol = 0xFFD1D5DB;
            subCol = 0xFF9CA3AF;
            spineMid = 0xAA000000;
        }

        root.setBackgroundColor(outerBg);
        GradientDrawable spreadBg = new GradientDrawable();
        spreadBg.setColor(pageBg);
        spreadBg.setCornerRadius(dp(18));
        spreadBg.setStroke(dp(2), borderCol);
        bookSpread.setBackground(spreadBg);

        spineView.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00000000, spineMid, 0x00000000}
        ));

        titleView.setTextColor(titleCol);
        leftPageHeader.setTextColor(titleCol);
        leftPageBody.setTextColor(bodyCol);
        rightPageHeader.setTextColor(titleCol);
        rightPageBody.setTextColor(bodyCol);
        progressTextView.setTextColor(subCol);
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        ));
    }

    private static class InitialRenderTask implements Runnable {
        private final ReaderActivity activity;
        private final int initSpread;

        InitialRenderTask(ReaderActivity activity, int initSpread) {
            this.activity = activity;
            this.initSpread = initSpread;
        }

        @Override
        public void run() {
            activity.paginateAndRender(initSpread, 0);
        }
    }

    private static class TocItemClick implements DialogInterface.OnClickListener {
        private final ReaderActivity activity;

        TocItemClick(ReaderActivity activity) {
            this.activity = activity;
        }

        @Override
        public void onClick(DialogInterface dialog, int which) {
            activity.jumpToChapter(which);
        }
    }
}
