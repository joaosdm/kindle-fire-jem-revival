package com.projeto.carlauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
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

public class LibraryActivity extends Activity implements View.OnClickListener {

    private static final int CAT_ALL = 0;
    private static final int CAT_GIBIS = 1;
    private static final int CAT_INFANTIL = 2;
    private static final int CAT_CLASSICOS = 3;
    private static final int CAT_CIENCIA = 4;

    private static final class RowAction {
        static final int BACK = 0;
        static final int BOOK = 1;
        static final int PDF = 2;
        static final int URL = 3;
        static final int FILTER = 4;

        final int type;
        final int filterCat;
        final String bookPath;
        final File localFile;
        final String url;

        RowAction(int type, int filterCat, String bookPath, File localFile, String url) {
            this.type = type;
            this.filterCat = filterCat;
            this.bookPath = bookPath;
            this.localFile = localFile;
            this.url = url;
        }
    }

    private static final class UnifiedEntry {
        final int category;
        final boolean isPdf;
        final BookRepository.BookMeta book;
        final File pdfFile;
        final String displayTitle;
        final String displaySubtitle;
        final int accentColor;

        UnifiedEntry(int category, BookRepository.BookMeta book) {
            this.category = category;
            this.isPdf = false;
            this.book = book;
            this.pdfFile = null;
            this.displayTitle = book.title;
            this.displaySubtitle = UiIcons.cleanAuthor(book.author);
            this.accentColor = book.coverColor;
        }

        UnifiedEntry(int category, File pdfFile, String title, String subtitle, int color) {
            this.category = category;
            this.isPdf = true;
            this.book = null;
            this.pdfFile = pdfFile;
            this.displayTitle = title;
            this.displaySubtitle = subtitle;
            this.accentColor = color;
        }
    }

    private LinearLayout listContainer;
    private LinearLayout tabsRow;
    private int activeCategory = CAT_ALL;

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
        populateLibrary();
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
        if (!(tag instanceof RowAction)) return;
        RowAction action = (RowAction) tag;
        if (action.type == RowAction.BACK) {
            finish();
        } else if (action.type == RowAction.FILTER) {
            activeCategory = action.filterCat;
            renderTabs();
            populateLibrary();
        } else if (action.type == RowAction.BOOK) {
            Intent it = new Intent(this, ReaderActivity.class);
            it.putExtra("book_path", action.bookPath);
            startActivity(it);
        } else if (action.type == RowAction.PDF) {
            openPdfFile(action.localFile);
        } else if (action.type == RowAction.URL) {
            MainActivity.openUrlFallback(this, action.url, 0xFF0B0F17);
        }
    }

    private View buildLayout() {
        Typeface rounded = UiIcons.getRoundedTypeface(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(28), dp(18), dp(28), dp(16));
        root.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF090D16, 0xFF0E1D24, 0xFF0B0F17}
        ));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView backBtn = makePillButton("← Voltar", 0xFF161D29, true);
        backBtn.setClickable(true);
        backBtn.setTag(new RowAction(RowAction.BACK, 0, null, null, null));
        backBtn.setOnClickListener(this);
        header.addView(backBtn);

        TextView title = new TextView(this);
        title.setText("Biblioteca");
        title.setTextColor(0xFFF8FAFC);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(rounded, Typeface.BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        titleLp.leftMargin = dp(16);
        title.setLayoutParams(titleLp);
        header.addView(title);

        root.addView(header);

        // Category Filter Tabs
        tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        tLp.topMargin = dp(12);
        tLp.bottomMargin = dp(8);
        tabsRow.setLayoutParams(tLp);
        root.addView(tabsRow);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);
        root.addView(scroll);
        return root;
    }

    private void renderTabs() {
        if (tabsRow == null) return;
        tabsRow.removeAllViews();
        String[] labels = new String[]{"Todos", "Gibis & HQs", "Infantil Ilustrado", "Literatura & Clássicos", "Ciência & Filosofia"};
        int[] cats = new int[]{CAT_ALL, CAT_GIBIS, CAT_INFANTIL, CAT_CLASSICOS, CAT_CIENCIA};
        for (int i = 0; i < labels.length; i++) {
            boolean selected = (activeCategory == cats[i]);
            TextView tab = makePillButton(labels[i], selected ? 0xFF10B981 : 0xFF161D29, !selected);
            tab.setClickable(true);
            tab.setTag(new RowAction(RowAction.FILTER, cats[i], null, null, null));
            tab.setOnClickListener(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.rightMargin = dp(10);
            tab.setLayoutParams(lp);
            tabsRow.addView(tab);
        }
    }

    private int classifyBook(BookRepository.BookMeta b) {
        String low = (b.title + " " + b.author + " " + b.id).toLowerCase();
        if (low.contains("mônica") || low.contains("monica") || low.contains("mafalda")
                || low.contains("maluquinho") || low.contains("ziraldo") || low.contains("sesinho")
                || low.contains("saferdicas") || low.contains("santos dumont")
                || low.contains("amigo da água") || low.contains("trilhos")
                || low.contains("direitos das crianças") || low.contains("gibi")) {
            return CAT_GIBIS;
        }
        if (low.contains("kids_") || low.contains("2+ anos") || low.contains("galinha")
                || low.contains("papai noel") || low.contains("rato noe") || low.contains("formiga")
                || low.contains("cocô") || low.contains("coco") || low.contains("bia,")
                || low.contains("vendedora") || low.contains("pinheiro") || low.contains("infantis")
                || low.contains("porquinhos") || low.contains("trenzinho") || low.contains("cores do mundo")) {
            return CAT_INFANTIL;
        }
        return CAT_CLASSICOS;
    }

    private UnifiedEntry buildPdfEntry(File pdf) {
        String fname = pdf.getName();
        String raw = fname.toLowerCase();
        if (raw.contains("cronograma")) return null;
        if (raw.contains("alice")) {
            return new UnifiedEntry(CAT_INFANTIL, pdf, "Alice no País das Maravilhas", "Lewis Carroll • PDF", 0xFF0284C7);
        } else if (raw.contains("pequeno_principe") || raw.contains("principe")) {
            return new UnifiedEntry(CAT_INFANTIL, pdf, "O Pequeno Príncipe", "Saint-Exupéry • PDF", 0xFFEAB308);
        } else if (raw.contains("historias_infantis")) {
            return new UnifiedEntry(CAT_INFANTIL, pdf, "100 Histórias Infantis", "Coletânea Infantil • PDF", 0xFF10B981);
        } else if (raw.contains("arte_da_guerra")) {
            return new UnifiedEntry(CAT_CLASSICOS, pdf, "A Arte da Guerra", "Sun Tzu • PDF", 0xFFDC2626);
        }
        int cat = CAT_CLASSICOS;
        String sub = "Literatura • PDF";
        int col = 0xFF3B82F6;
        String clean = fname.replaceAll("\\.pdf$", "");
        if (clean.startsWith("d_gibi_")) {
            cat = CAT_GIBIS; sub = "Quadrinhos • PDF"; col = 0xFFEC4899; clean = clean.substring(7);
        } else if (clean.startsWith("d_infantil_")) {
            cat = CAT_INFANTIL; sub = "Infantil • PDF"; col = 0xFF10B981; clean = clean.substring(11);
        } else if (clean.startsWith("d_ciencia_")) {
            cat = CAT_CIENCIA; sub = "Ciência & Filosofia • PDF"; col = 0xFF8B5CF6; clean = clean.substring(10);
        } else if (clean.startsWith("d_classico_")) {
            cat = CAT_CLASSICOS; sub = "Clássicos • PDF"; col = 0xFF3B82F6; clean = clean.substring(11);
        } else if (clean.startsWith("u_")) {
            clean = clean.substring(2);
        }
        clean = clean.replace("_", " ").trim();
        return new UnifiedEntry(cat, pdf, clean, sub, col);
    }

    private void populateLibrary() {
        if (listContainer == null) return;
        listContainer.removeAllViews();

        List<UnifiedEntry> gibis = new ArrayList<UnifiedEntry>();
        List<UnifiedEntry> infantil = new ArrayList<UnifiedEntry>();
        List<UnifiedEntry> classicos = new ArrayList<UnifiedEntry>();
        List<UnifiedEntry> ciencia = new ArrayList<UnifiedEntry>();

        List<BookRepository.BookMeta> books = BookRepository.listBooks();
        for (int i = 0; i < books.size(); i++) {
            BookRepository.BookMeta b = books.get(i);
            int cat = classifyBook(b);
            UnifiedEntry entry = new UnifiedEntry(cat, b);
            if (cat == CAT_GIBIS) gibis.add(entry);
            else if (cat == CAT_INFANTIL) infantil.add(entry);
            else if (cat == CAT_CIENCIA) ciencia.add(entry);
            else classicos.add(entry);
        }

        List<File> pdfs = BookRepository.listLocalPdfsAndTxts();
        for (int i = 0; i < pdfs.size(); i++) {
            File f = pdfs.get(i);
            if (!f.getName().toLowerCase().endsWith(".pdf")) continue;
            UnifiedEntry pe = buildPdfEntry(f);
            if (pe == null) continue;
            if (pe.category == CAT_GIBIS) gibis.add(pe);
            else if (pe.category == CAT_INFANTIL) infantil.add(pe);
            else if (pe.category == CAT_CIENCIA) ciencia.add(pe);
            else classicos.add(pe);
        }

        if (activeCategory == CAT_ALL || activeCategory == CAT_GIBIS) {
            renderCategorySection("Gibis & Histórias em Quadrinhos (" + gibis.size() + ")", gibis);
        }
        if (activeCategory == CAT_ALL || activeCategory == CAT_INFANTIL) {
            renderCategorySection("Infantil & Livros Ilustrados (" + infantil.size() + ")", infantil);
        }
        if (activeCategory == CAT_ALL || activeCategory == CAT_CLASSICOS) {
            renderCategorySection("Literatura & Clássicos (" + classicos.size() + ")", classicos);
        }
        if (activeCategory == CAT_ALL || activeCategory == CAT_CIENCIA) {
            renderCategorySection("Ciência, Filosofia & História (" + ciencia.size() + ")", ciencia);
        }

        if (activeCategory == CAT_ALL) {
            listContainer.addView(makeSectionTitle("Bibliotecas Gratuitas Online"));
            listContainer.addView(makeOnlineRow(
                    "Domínio Público (Brasil)",
                    "Acervo oficial gratuito de literatura em português",
                    "http://www.dominiopublico.gov.br/pesquisa/PesquisaObraForm.jsp"
            ));
            listContainer.addView(makeOnlineRow(
                    "Project Gutenberg (Português)",
                    "Milhares de livros completos gratuitos em domínio público",
                    "https://www.gutenberg.org/browse/languages/pt"
            ));
        }
    }

    private void renderCategorySection(String heading, List<UnifiedEntry> items) {
        if (items.isEmpty()) return;
        listContainer.addView(makeSectionTitle(heading));

        // Grade 5 colunas com proporcao vertical 2:3 (capas inteiras sem cortes!)
        int cols = 5;
        for (int i = 0; i < items.size(); i += cols) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            rLp.bottomMargin = dp(14);
            row.setLayoutParams(rLp);

            for (int c = 0; c < cols; c++) {
                int idx = i + c;
                if (idx < items.size()) {
                    row.addView(makePortraitBookTile(items.get(idx), c < cols - 1));
                } else {
                    View spacer = new View(this);
                    LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                            0, dp(10), 1f
                    );
                    if (c < cols - 1) spLp.rightMargin = dp(12);
                    spacer.setLayoutParams(spLp);
                    row.addView(spacer);
                }
            }
            listContainer.addView(row);
        }
    }

    private View makePortraitBookTile(UnifiedEntry entry, boolean withRightMargin) {
        Typeface rounded = UiIcons.getRoundedTypeface(this);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        if (entry.isPdf) {
            card.setTag(new RowAction(RowAction.PDF, 0, null, entry.pdfFile, null));
        } else {
            card.setTag(new RowAction(RowAction.BOOK, 0, entry.book.filePath, null, null));
        }
        card.setOnClickListener(this);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        if (withRightMargin) lp.rightMargin = dp(12);
        card.setLayoutParams(lp);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xFF161D29);
        cardBg.setCornerRadius(dp(16));
        cardBg.setStroke(dp(1), 0x26FFFFFF);
        card.setBackground(cardBg);

        // Cover Frame in vertical 2:3 proportion (230dp wide x 310dp tall -> full uncropped cover)
        FrameLayout coverBox = new FrameLayout(this);
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(310)
        );
        cbLp.setMargins(dp(4), dp(4), dp(4), 0);
        coverBox.setLayoutParams(cbLp);

        GradientDrawable covBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0E1420, 0xFF0B0F17}
        );
        covBg.setCornerRadius(dp(12));
        coverBox.setBackground(covBg);

        String covPath = null;
        if (!entry.isPdf) {
            covPath = BookRepository.getBookCoverPath(entry.book.filePath);
        } else if (entry.pdfFile != null) {
            String p = entry.pdfFile.getAbsolutePath();
            int dot = p.lastIndexOf('.');
            if (dot > 0) {
                File jpg = new File(p.substring(0, dot) + ".jpg");
                if (jpg.exists()) covPath = jpg.getAbsolutePath();
            }
        }
        Bitmap bmp = (covPath != null) ? BookRepository.loadScaledBitmap(covPath, dp(220), dp(330)) : null;
        if (bmp != null) {
            ImageView covImg = new ImageView(this);
            covImg.setImageBitmap(bmp);
            // FIT_CENTER exibe 100% da capa sem cortar topo ou rodape dos gibis!
            covImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
            covImg.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
            ));
            coverBox.addView(covImg);
        } else {
            LinearLayout ph = new LinearLayout(this);
            ph.setOrientation(LinearLayout.VERTICAL);
            ph.setGravity(Gravity.CENTER);
            ph.setPadding(dp(14), dp(16), dp(14), dp(16));
            GradientDrawable phBg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{entry.accentColor, 0xFF0E1420}
            );
            phBg.setCornerRadius(dp(12));
            ph.setBackground(phBg);
            ph.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
            ));

            TextView badge = new TextView(this);
            badge.setText(entry.isPdf ? "PDF" : "LIVRO");
            badge.setTextColor(0xDDFFFFFF);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            badge.setTypeface(rounded, Typeface.BOLD);
            ph.addView(badge);

            TextView placeholder = new TextView(this);
            placeholder.setText(entry.displayTitle);
            placeholder.setTextColor(Color.WHITE);
            placeholder.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            placeholder.setTypeface(Typeface.SERIF, Typeface.BOLD);
            placeholder.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams plLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            plLp.topMargin = dp(8);
            placeholder.setLayoutParams(plLp);
            ph.addView(placeholder);

            coverBox.addView(ph);
        }

        // Thin 3dp progress bar flush at bottom of cover (no floating green pills!)
        int savedPct = (!entry.isPdf) ? BookRepository.getSavedPercent(this, entry.book.id) : 0;
        if (savedPct > 0) {
            LinearLayout track = new LinearLayout(this);
            track.setOrientation(LinearLayout.HORIZONTAL);
            track.setBackgroundColor(0x66000000);
            FrameLayout.LayoutParams trLp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, dp(3), Gravity.BOTTOM
            );
            track.setLayoutParams(trLp);

            View fill = new View(this);
            fill.setBackgroundColor(0xFF10B981);
            fill.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, savedPct / 100f));

            View rest = new View(this);
            rest.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, (100 - savedPct) / 100f));

            track.addView(fill);
            track.addView(rest);
            coverBox.addView(track);
        }

        card.addView(coverBox);

        // Clean title + author footer below the cover
        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        meta.setPadding(dp(10), dp(8), dp(10), dp(10));

        TextView t = new TextView(this);
        t.setText(entry.displayTitle);
        t.setTextColor(0xFFF8FAFC);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setTypeface(rounded, Typeface.BOLD);
        t.setMaxLines(2);
        t.setMinLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);

        TextView s = new TextView(this);
        s.setText(entry.displaySubtitle);
        s.setTextColor(0xFF94A3B8);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        s.setTypeface(rounded);
        s.setSingleLine(true);
        s.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        sLp.topMargin = dp(2);
        s.setLayoutParams(sLp);

        meta.addView(t);
        meta.addView(s);
        card.addView(meta);

        return card;
    }

    private View makeOnlineRow(String titleText, String subText, String url) {
        Typeface rounded = UiIcons.getRoundedTypeface(this);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), dp(13), dp(18), dp(13));
        row.setClickable(true);
        row.setTag(new RowAction(RowAction.URL, 0, null, null, url));
        row.setOnClickListener(this);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = dp(9);
        row.setLayoutParams(lp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF161D29);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0x26FFFFFF);
        row.setBackground(bg);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView t = new TextView(this);
        t.setText(titleText);
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setTypeface(rounded, Typeface.BOLD);
        TextView s = new TextView(this);
        s.setText(subText);
        s.setTextColor(0xFF94A3B8);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        s.setTypeface(rounded);
        col.addView(t);
        col.addView(s);
        row.addView(col);
        row.addView(makePillButton("Acessar", 0xFFD97706, false));
        return row;
    }

    private TextView makeSectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFFA7F3D0);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tv.setTypeface(UiIcons.getRoundedTypeface(this), Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.topMargin = dp(12);
        lp.bottomMargin = dp(10);
        tv.setLayoutParams(lp);
        return tv;
    }

    private TextView makePillButton(String text, int color, boolean withBorder) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(UiIcons.getRoundedTypeface(this), Typeface.BOLD);
        tv.setPadding(dp(16), dp(9), dp(16), dp(9));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(16));
        if (withBorder) {
            bg.setStroke(dp(1), 0x26FFFFFF);
        }
        tv.setBackground(bg);
        return tv;
    }

    private void openPdfFile(File file) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(Uri.fromFile(file), "application/pdf");
        intent.setPackage("com.rizwan.simplepdfreader2018");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Intent fallback = new Intent(Intent.ACTION_VIEW);
            fallback.setDataAndType(Uri.fromFile(file), "application/pdf");
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(fallback);
            } catch (Exception ex) {
                Toast.makeText(this, "Nenhum leitor de PDF instalado", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        ));
    }
}
