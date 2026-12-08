package com.projeto.carlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

public class KidsTubeActivity extends Activity implements View.OnClickListener, TextView.OnEditorActionListener {

    private static final int BTN_BACK = 1;
    private static final int BTN_SEARCH = 2;
    private static final int BTN_PROXY = 3;

    private static final String PREFS_NAME = "kids_tube_prefs";
    private static final String KEY_PROXY_HOST = "local_proxy_host";

    private static final String[] CATEGORIES = new String[]{
            "Peppa Pig português",
            "BabyBus português",
            "Pica Pau 1999 português",
            "Mundo Bita",
            "Galinha Pintadinha",
            "Patrulha Canina português",
            "Bluey português",
            "Turma da Mônica"
    };

    private static final String[] CATEGORY_LABELS = new String[]{
            "Peppa Pig",
            "BabyBus",
            "Pica-Pau",
            "Mundo Bita",
            "Galinha Pintadinha",
            "Patrulha Canina",
            "Bluey",
            "Turma da Mônica"
    };

    static final class VideoItem {
        final String videoId;
        final String title;
        final String channel;
        final String duration;

        VideoItem(String videoId, String title, String channel, String duration) {
            this.videoId = videoId;
            this.title = title;
            this.channel = channel;
            this.duration = duration;
        }
    }

    private static final class ChipTag {
        final String query;

        ChipTag(String query) {
            this.query = query;
        }
    }

    private static final class VideoTag {
        final String videoId;
        final String title;

        VideoTag(String videoId, String title) {
            this.videoId = videoId;
            this.title = title;
        }
    }

    private EditText searchInput;
    private TextView statusBanner;
    private LinearLayout gridContainer;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private SSLSocketFactory tls12Factory;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersiveMode();
        initTls12();
        setContentView(buildLayout());
        runSearch(CATEGORIES[0]);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersiveMode();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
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

    private void initTls12() {
        try {
            SSLContext sc = SSLContext.getInstance("TLSv1.2");
            sc.init(null, null, null);
            tls12Factory = new Tls12SocketFactory(sc.getSocketFactory());
        } catch (Exception e) {
            tls12Factory = null;
        }
    }

    private String getLocalProxyHost() {
        SharedPreferences sp = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String val = sp.getString(KEY_PROXY_HOST, "");
        return val != null ? val.trim() : "";
    }

    void saveLocalProxyHost(String raw) {
        String clean = raw == null ? "" : raw.trim();
        if (clean.startsWith("http://")) clean = clean.substring(7);
        if (clean.startsWith("https://")) clean = clean.substring(8);
        while (clean.endsWith("/")) clean = clean.substring(0, clean.length() - 1);
        SharedPreferences sp = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        sp.edit().putString(KEY_PROXY_HOST, clean).apply();
        Toast.makeText(this,
                clean.length() > 0 ? "Proxy local ativado: " + clean : "Proxy local desativado",
                Toast.LENGTH_SHORT).show();
    }

    private void showProxyConfigDialog() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Ex: 192.168.1.10:8080 (vazio = desativado)");
        input.setText(getLocalProxyHost());
        input.setPadding(dp(18), dp(14), dp(18), dp(14));

        new AlertDialog.Builder(this)
                .setTitle("Proxy Local (yt-dlp)")
                .setMessage("Opcional: informe IP:porta do PC rodando /stream?id={videoId} para abrir no player nativo fullscreen. Se indisponível, usa o embed automaticamente.")
                .setView(input)
                .setPositiveButton("Salvar", new ProxySaveClick(this, input))
                .setNeutralButton("Desativar", new ProxyClearClick(this))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private static String buildPlayableWebUrl(String videoId) {
        // No Chrome 81 (ultimo disponivel para Android 4.4.4 KitKat), o bundle JS de
        // /embed/ fica em tela preta. O endpoint movel m.youtube.com/watch?v= carrega o
        // player HTML5 nativo do Chrome 81 e reproduz imediatamente (e sem barra lateral).
        return "https://m.youtube.com/watch?v=" + videoId + "&app=m";
    }

    private void openVideo(String videoId, String title) {
        String proxy = getLocalProxyHost();
        if (proxy.length() > 0) {
            executor.execute(new ProxyProbeTask(this, proxy, videoId, title));
        } else {
            MainActivity.openEmbedCustomTab(this, buildPlayableWebUrl(videoId));
        }
    }

    void onProxyProbeDone(String videoId, String title, String streamUrl) {
        if (isFinishing()) return;
        if (streamUrl != null) {
            Intent it = new Intent(this, VideoPlayerActivity.class);
            it.putExtra("video_url", streamUrl);
            it.putExtra("video_title", title);
            startActivity(it);
        } else {
            MainActivity.openEmbedCustomTab(this, buildPlayableWebUrl(videoId));
        }
    }

    @Override
    public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
        if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
            triggerSearchFromInput();
            return true;
        }
        return false;
    }

    @Override
    public void onClick(View v) {
        Object tag = v.getTag();
        if (tag instanceof Integer) {
            int id = (Integer) tag;
            if (id == BTN_BACK) {
                finish();
            } else if (id == BTN_SEARCH) {
                triggerSearchFromInput();
            } else if (id == BTN_PROXY) {
                showProxyConfigDialog();
            }
        } else if (tag instanceof ChipTag) {
            String q = ((ChipTag) tag).query;
            searchInput.setText(q);
            hideKeyboard();
            runSearch(q);
        } else if (tag instanceof VideoTag) {
            VideoTag vt = (VideoTag) tag;
            openVideo(vt.videoId, vt.title);
        }
    }

    private void triggerSearchFromInput() {
        String q = searchInput.getText().toString().trim();
        if (q.length() == 0) {
            Toast.makeText(this, "Digite o nome do desenho ou vídeo", Toast.LENGTH_SHORT).show();
            return;
        }
        hideKeyboard();
        runSearch(q);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && searchInput != null) {
            imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        }
    }

    private View buildLayout() {
        Typeface rounded = UiIcons.getRoundedTypeface(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(26), dp(18), dp(26), dp(16));
        root.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF0B0F17, 0xFF1A1220, 0xFF0E1422}
        ));

        // Header + Search Bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = makePill("← Início", 0xFF161D29, true);
        back.setTag(BTN_BACK);
        back.setOnClickListener(this);
        header.addView(back);

        TextView title = new TextView(this);
        title.setText("Vídeos Kids");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(rounded, Typeface.BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        tLp.leftMargin = dp(14);
        tLp.rightMargin = dp(18);
        title.setLayoutParams(tLp);
        header.addView(title);

        searchInput = new EditText(this);
        searchInput.setHint("Pesquisar desenho ou vídeo...");
        searchInput.setHintTextColor(0xFF94A3B8);
        searchInput.setTextColor(Color.WHITE);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchInput.setTypeface(rounded);
        searchInput.setSingleLine(true);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setOnEditorActionListener(this);
        searchInput.setPadding(dp(16), dp(10), dp(16), dp(10));
        GradientDrawable inBg = new GradientDrawable();
        inBg.setColor(0xFF161D29);
        inBg.setCornerRadius(dp(16));
        inBg.setStroke(dp(1), 0x26FFFFFF);
        searchInput.setBackground(inBg);
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        inLp.rightMargin = dp(10);
        searchInput.setLayoutParams(inLp);
        header.addView(searchInput);

        TextView searchBtn = makePill("Buscar", 0xFFDC2626, false);
        searchBtn.setTag(BTN_SEARCH);
        searchBtn.setOnClickListener(this);
        header.addView(searchBtn);

        TextView proxyBtn = makePill("Proxy", 0xFF161D29, true);
        LinearLayout.LayoutParams pxLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        pxLp.leftMargin = dp(8);
        proxyBtn.setLayoutParams(pxLp);
        proxyBtn.setTag(BTN_PROXY);
        proxyBtn.setOnClickListener(this);
        header.addView(proxyBtn);

        root.addView(header);

        // Category Chips Row
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cLp.topMargin = dp(12);
        cLp.bottomMargin = dp(10);
        chips.setLayoutParams(cLp);

        for (int i = 0; i < CATEGORIES.length; i++) {
            TextView chip = makePill(CATEGORY_LABELS[i], 0xFF161D29, true);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            chip.setPadding(dp(12), dp(7), dp(12), dp(7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.rightMargin = dp(8);
            chip.setLayoutParams(lp);
            chip.setTag(new ChipTag(CATEGORIES[i]));
            chip.setOnClickListener(this);
            chips.addView(chip);
        }
        root.addView(chips);

        statusBanner = new TextView(this);
        statusBanner.setText("Carregando vídeos...");
        statusBanner.setTextColor(0xFF94A3B8);
        statusBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statusBanner.setTypeface(rounded);
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        sbLp.bottomMargin = dp(8);
        statusBanner.setLayoutParams(sbLp);
        root.addView(statusBanner);

        // Video Grid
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

    private void runSearch(String query) {
        statusBanner.setText("Buscando \"" + query + "\"...");
        gridContainer.removeAllViews();
        executor.execute(new SearchTask(this, query));
    }

    void onSearchResult(String query, List<VideoItem> items, String error) {
        if (isFinishing() || executor.isShutdown()) return;
        if (error != null) {
            statusBanner.setText("Erro ao buscar: " + error + " (verifique o Wi-Fi)");
            return;
        }
        if (items.isEmpty()) {
            statusBanner.setText("Nenhum vídeo encontrado para \"" + query + "\".");
            return;
        }
        statusBanner.setText("Resultados para \"" + query + "\" (" + items.size() + " vídeos) — toque para assistir");
        gridContainer.removeAllViews();

        int cols = 3;
        for (int i = 0; i < items.size(); i += cols) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            rLp.bottomMargin = dp(12);
            row.setLayoutParams(rLp);

            for (int c = 0; c < cols; c++) {
                int idx = i + c;
                if (idx < items.size()) {
                    row.addView(createVideoCard(items.get(idx), c < cols - 1));
                } else {
                    View spacer = new View(this);
                    spacer.setLayoutParams(new LinearLayout.LayoutParams(0, dp(10), 1f));
                    row.addView(spacer);
                }
            }
            gridContainer.addView(row);
        }
    }

    private View createVideoCard(VideoItem item, boolean withRightMargin) {
        Typeface rounded = UiIcons.getRoundedTypeface(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setTag(new VideoTag(item.videoId, item.title));
        card.setOnClickListener(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        if (withRightMargin) lp.rightMargin = dp(12);
        card.setLayoutParams(lp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF161D29);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0x26FFFFFF);
        card.setBackground(bg);

        FrameLayout thumbBox = new FrameLayout(this);
        thumbBox.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(156)
        ));
        thumbBox.setBackgroundColor(0xFF0B0F17);

        ImageView thumb = new ImageView(this);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));
        thumbBox.addView(thumb);

        if (item.duration != null && item.duration.length() > 0) {
            TextView dur = new TextView(this);
            dur.setText(item.duration);
            dur.setTextColor(Color.WHITE);
            dur.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            dur.setTypeface(rounded, Typeface.BOLD);
            dur.setPadding(dp(7), dp(3), dp(7), dp(3));
            GradientDrawable dBg = new GradientDrawable();
            dBg.setColor(0xCC0B0F17);
            dBg.setCornerRadius(dp(6));
            dur.setBackground(dBg);
            FrameLayout.LayoutParams dLp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.END
            );
            dLp.setMargins(dp(6), dp(6), dp(8), dp(8));
            dur.setLayoutParams(dLp);
            thumbBox.addView(dur);
        }

        card.addView(thumbBox);

        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        meta.setPadding(dp(12), dp(10), dp(12), dp(10));

        TextView t = new TextView(this);
        t.setText(item.title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setTypeface(rounded, Typeface.BOLD);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);

        TextView ch = new TextView(this);
        ch.setText(item.channel);
        ch.setTextColor(0xFF94A3B8);
        ch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        ch.setTypeface(rounded);
        ch.setSingleLine(true);
        ch.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        chLp.topMargin = dp(3);
        ch.setLayoutParams(chLp);

        meta.addView(t);
        meta.addView(ch);
        card.addView(meta);

        executor.execute(new ThumbTask(this, thumb, "https://i.ytimg.com/vi/" + item.videoId + "/mqdefault.jpg"));
        return card;
    }

    private TextView makePill(String text, int color, boolean withBorder) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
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

    HttpsURLConnection openTlsConnection(String urlStr) throws Exception {
        HttpsURLConnection conn = (HttpsURLConnection) new URL(urlStr).openConnection();
        if (tls12Factory != null) {
            conn.setSSLSocketFactory(tls12Factory);
        }
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(12000);
        return conn;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        ));
    }

    private static class ProxySaveClick implements DialogInterface.OnClickListener {
        private final KidsTubeActivity activity;
        private final EditText input;

        ProxySaveClick(KidsTubeActivity activity, EditText input) {
            this.activity = activity;
            this.input = input;
        }

        @Override
        public void onClick(DialogInterface dialog, int which) {
            activity.saveLocalProxyHost(input.getText().toString());
        }
    }

    private static class ProxyClearClick implements DialogInterface.OnClickListener {
        private final KidsTubeActivity activity;

        ProxyClearClick(KidsTubeActivity activity) {
            this.activity = activity;
        }

        @Override
        public void onClick(DialogInterface dialog, int which) {
            activity.saveLocalProxyHost("");
        }
    }

    private static class ProxyProbeTask implements Runnable {
        private final KidsTubeActivity activity;
        private final String proxyHost;
        private final String videoId;
        private final String title;

        ProxyProbeTask(KidsTubeActivity activity, String proxyHost, String videoId, String title) {
            this.activity = activity;
            this.proxyHost = proxyHost;
            this.videoId = videoId;
            this.title = title;
        }

        @Override
        public void run() {
            String urlStr = "http://" + proxyHost + "/stream?id=" + videoId;
            String validUrl = null;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setRequestMethod("HEAD");
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(1200);
                conn.setReadTimeout(1500);
                int code = conn.getResponseCode();
                if (code >= 200 && code < 400) {
                    validUrl = urlStr;
                }
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
            activity.uiHandler.post(new ProxyProbeUi(activity, videoId, title, validUrl));
        }
    }

    private static class ProxyProbeUi implements Runnable {
        private final KidsTubeActivity activity;
        private final String videoId;
        private final String title;
        private final String streamUrl;

        ProxyProbeUi(KidsTubeActivity activity, String videoId, String title, String streamUrl) {
            this.activity = activity;
            this.videoId = videoId;
            this.title = title;
            this.streamUrl = streamUrl;
        }

        @Override
        public void run() {
            activity.onProxyProbeDone(videoId, title, streamUrl);
        }
    }

    private static class SearchTask implements Runnable {
        private final KidsTubeActivity activity;
        private final String query;

        SearchTask(KidsTubeActivity activity, String query) {
            this.activity = activity;
            this.query = query;
        }

        @Override
        public void run() {
            final List<VideoItem> results = new ArrayList<VideoItem>();
            String err = null;
            try {
                HttpsURLConnection conn = activity.openTlsConnection("https://www.youtube.com/youtubei/v1/search?prettyPrint=false");
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36");

                JSONObject client = new JSONObject();
                client.put("clientName", "WEB");
                client.put("clientVersion", "2.20250101.00.00");
                client.put("hl", "pt");
                client.put("gl", "BR");
                JSONObject context = new JSONObject();
                context.put("client", client);
                JSONObject body = new JSONObject();
                body.put("context", context);
                body.put("query", query);

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes("UTF-8"));
                os.flush();
                os.close();

                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
                br.close();
                conn.disconnect();

                JSONObject root = new JSONObject(sb.toString());
                collectVideos(root, results, 18);
            } catch (Exception e) {
                err = e.getClass().getSimpleName() + ": " + e.getMessage();
            }
            final String finalErr = err;
            activity.uiHandler.post(new SearchResultUi(activity, query, results, finalErr));
        }

        private boolean isLiveOrRestricted(JSONObject vr, String duration) {
            // Vídeos ao vivo ou estreias não possuem lengthText normal e costumam bloquear embed
            if (duration == null || duration.trim().length() == 0) {
                return true;
            }
            String durLow = duration.toLowerCase(Locale.US);
            if (durLow.contains("live") || durLow.contains("ao vivo") || durLow.contains("estreia")) {
                return true;
            }
            JSONArray badges = vr.optJSONArray("badges");
            if (badges != null) {
                for (int i = 0; i < badges.length(); i++) {
                    String bStr = badges.optString(i, "").toUpperCase(Locale.US);
                    if (bStr.contains("BADGE_STYLE_TYPE_LIVE_NOW")
                            || bStr.contains("AO VIVO")
                            || bStr.contains("\"LIVE\"")
                            || bStr.contains("MEMBERS_ONLY")
                            || bStr.contains("UPCOMING")
                            || bStr.contains("PREMIERE")) {
                        return true;
                    }
                }
            }
            JSONArray overlays = vr.optJSONArray("thumbnailOverlays");
            if (overlays != null) {
                for (int i = 0; i < overlays.length(); i++) {
                    String oStr = overlays.optString(i, "").toUpperCase(Locale.US);
                    if (oStr.contains("\"STYLE\":\"LIVE\"") || oStr.contains("\"STYLE\":\"UPCOMING\"")) {
                        return true;
                    }
                }
            }
            if (vr.has("upcomingEventData")) {
                return true;
            }
            return false;
        }

        private void collectVideos(Object node, List<VideoItem> out, int limit) {
            if (out.size() >= limit || node == null) return;
            if (node instanceof JSONObject) {
                JSONObject obj = (JSONObject) node;
                if (obj.has("videoRenderer")) {
                    JSONObject vr = obj.optJSONObject("videoRenderer");
                    if (vr != null) {
                        String vid = vr.optString("videoId", "");
                        if (vid.length() == 11) {
                            String title = extractText(vr.optJSONObject("title"));
                            String channel = extractText(vr.optJSONObject("ownerText"));
                            String dur = extractText(vr.optJSONObject("lengthText"));
                            if (title.length() > 0 && !isLiveOrRestricted(vr, dur)) {
                                out.add(new VideoItem(vid, title, channel, dur));
                            }
                        }
                    }
                    return;
                }
                JSONArray names = obj.names();
                if (names != null) {
                    for (int i = 0; i < names.length() && out.size() < limit; i++) {
                        String key = names.optString(i);
                        collectVideos(obj.opt(key), out, limit);
                    }
                }
            } else if (node instanceof JSONArray) {
                JSONArray arr = (JSONArray) node;
                for (int i = 0; i < arr.length() && out.size() < limit; i++) {
                    collectVideos(arr.opt(i), out, limit);
                }
            }
        }

        private String extractText(JSONObject obj) {
            if (obj == null) return "";
            if (obj.has("simpleText")) return obj.optString("simpleText", "");
            JSONArray runs = obj.optJSONArray("runs");
            if (runs != null && runs.length() > 0) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < runs.length(); i++) {
                    JSONObject r = runs.optJSONObject(i);
                    if (r != null) sb.append(r.optString("text", ""));
                }
                return sb.toString();
            }
            return "";
        }
    }

    private static class SearchResultUi implements Runnable {
        private final KidsTubeActivity activity;
        private final String query;
        private final List<VideoItem> items;
        private final String error;

        SearchResultUi(KidsTubeActivity activity, String query, List<VideoItem> items, String error) {
            this.activity = activity;
            this.query = query;
            this.items = items;
            this.error = error;
        }

        @Override
        public void run() {
            activity.onSearchResult(query, items, error);
        }
    }

    private static class ThumbTask implements Runnable {
        private final KidsTubeActivity activity;
        private final ImageView target;
        private final String url;

        ThumbTask(KidsTubeActivity activity, ImageView target, String url) {
            this.activity = activity;
            this.target = target;
            this.url = url;
        }

        @Override
        public void run() {
            try {
                HttpsURLConnection conn = activity.openTlsConnection(url);
                InputStream is = conn.getInputStream();
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap bmp = BitmapFactory.decodeStream(is, null, opts);
                is.close();
                conn.disconnect();
                if (bmp != null) {
                    activity.uiHandler.post(new SetBitmapUi(target, bmp));
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static class SetBitmapUi implements Runnable {
        private final ImageView target;
        private final Bitmap bmp;

        SetBitmapUi(ImageView target, Bitmap bmp) {
            this.target = target;
            this.bmp = bmp;
        }

        @Override
        public void run() {
            target.setImageBitmap(bmp);
        }
    }

    private static class Tls12SocketFactory extends SSLSocketFactory {
        private static final String[] TLS_V12_ONLY = new String[]{"TLSv1.2"};
        private final SSLSocketFactory delegate;

        Tls12SocketFactory(SSLSocketFactory base) {
            this.delegate = base;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return delegate.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return delegate.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws java.io.IOException {
            return patch(delegate.createSocket(s, host, port, autoClose));
        }

        @Override
        public Socket createSocket(String host, int port) throws java.io.IOException {
            return patch(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws java.io.IOException {
            return patch(delegate.createSocket(host, port, localHost, localPort));
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws java.io.IOException {
            return patch(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws java.io.IOException {
            return patch(delegate.createSocket(address, port, localAddress, localPort));
        }

        private Socket patch(Socket s) {
            if (s instanceof SSLSocket) {
                ((SSLSocket) s).setEnabledProtocols(TLS_V12_ONLY);
            }
            return s;
        }
    }
}
