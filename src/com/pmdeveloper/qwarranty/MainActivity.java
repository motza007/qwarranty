package com.pmdeveloper.qwarranty;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.qtensor.ocr.QTensorOcrNative;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * QWarranty MainActivity — Champagne Amber & Sapphire Indigo Dimensional 3D Liquid Glass UI,
 * Bento Protected-Value Grid, Expiry Countdown Rings, Claim PNG/CSV Export, & OpenThai OCR+NLP Receipt Vault.
 */
public class MainActivity extends Activity implements ProEntitlementManager.Listener {
    private static final String PREFS = "qwarranty_ui_prefs";
    private static final String KEY_LIGHT = "theme_light";
    private static final int REQ_PICK_IMAGE = 701;
    private static final int REQ_CAMERA = 702;
    private static final int REQ_CAMERA_PERM = 703;

    private static final int PAGE_VAULT = 0;
    private static final int PAGE_EXPIRING = 1;

    private static final String[] CATEGORIES = {
            WarrantyModels.CAT_TECH, WarrantyModels.CAT_APPLIANCE, WarrantyModels.CAT_AUTO, WarrantyModels.CAT_OTHER
    };

    private enum EngineState { LOADING, READY, ERROR }

    private boolean lightTheme = true;
    private int currentPage = PAGE_VAULT;
    private String selectedCat = "ALL";
    private String searchQuery = "";
    private boolean scanning = false;
    private boolean nlpReady = false;
    private EngineState engineState = EngineState.LOADING;
    private String engineError = "";

    private long nativeHandle = 0L;
    private QWarrantyModelManager modelManager;
    private ProEntitlementManager proManager;
    private AdMobRewardedManager adMobManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Uri pendingCameraUri;

    private LinearLayout vaultListHost;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        lightTheme = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_LIGHT, true);
        modelManager = new QWarrantyModelManager(this);
        proManager = new ProEntitlementManager(this, this);
        if (!ProEntitlementManager.isPro(this)) {
            adMobManager = new AdMobRewardedManager(this);
        }

        applySystemBars();
        rebuildUi();
        initEngineAsync();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent != null && Intent.ACTION_SEND.equals(intent.getAction())) {
            Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) processReceiptUri(uri);
        }
    }

    private void initEngineAsync() {
        executor.execute(() -> {
            try {
                ensureEngineLoaded();
            } catch (Throwable t) {
                engineState = EngineState.ERROR;
                engineError = t.getMessage() != null ? t.getMessage() : "init error";
                runOnUiThread(this::rebuildUi);
            }
        });
    }

    private synchronized void ensureEngineLoaded() throws Exception {
        if (nativeHandle != 0L && engineState == EngineState.READY) return;
        File textModel = modelManager.ensureTextModel();
        File nlpModel = modelManager.ensureNlpModel();
        long handle = QTensorOcrNative.nativeCreate(4);
        if (handle == 0L) throw new IllegalStateException("Failed to initialize AI engine");
        int tRc = QTensorOcrNative.nativeLoadText(handle, textModel.getAbsolutePath());
        QTensorOcrNative.nativeSetQualityMode(handle, false);
        int nRc = QTensorOcrNative.nativeLoadNlp(handle, nlpModel.getAbsolutePath());
        Log.i("QWarrantyAI", "nativeLoadText rc=" + tRc + " nativeLoadNlp rc=" + nRc);
        if (tRc != 0) throw new IllegalStateException("OCR model rc=" + tRc);
        nativeHandle = handle;
        nlpReady = (nRc == 0);
        engineState = EngineState.READY;
        runOnUiThread(this::rebuildUi);
    }

    @Override
    protected void onDestroy() {
        if (proManager != null) proManager.destroy();
        if (nativeHandle != 0L) {
            try { QTensorOcrNative.nativeDestroy(nativeHandle); } catch (Throwable ignored) {}
            nativeHandle = 0L;
        }
        executor.shutdownNow();
        super.onDestroy();
    }

    @Override public void onProStateChanged(boolean isPro) { runOnUiThread(this::rebuildUi); }
    @Override public void onBillingMessage(String msg) { runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show()); }

    private String t(String key) { return AppLang.t(this, key); }
    private String tf(String key, Object... args) { return AppLang.tf(this, key, args); }
    private int dp(int v) { return WarrantyTheme.dp(this, v); }

    private void applySystemBars() {
        Window w = getWindow();
        if (w == null) return;
        int col = WarrantyTheme.bg(lightTheme);
        w.setStatusBarColor(col);
        w.setNavigationBarColor(col);
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = w.getDecorView().getSystemUiVisibility();
            if (lightTheme) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    private void rebuildUi() {
        applySystemBars();
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(WarrantyTheme.bg(lightTheme));
        root.setFitsSystemWindows(true);
        root.setClipChildren(false);
        root.addView(new WarrantyCanvasViews.AuroraBackdropView(this, lightTheme),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setClipChildren(false);
        shell.setClipToPadding(false);
        shell.setPadding(dp(16), dp(10), dp(16), dp(8));

        shell.addView(buildTopHeader());
        shell.addView(spaceV(10));

        if (scanning) {
            LinearLayout banner = new LinearLayout(this);
            banner.setOrientation(LinearLayout.HORIZONTAL);
            banner.setGravity(Gravity.CENTER_VERTICAL);
            banner.setBackground(WarrantyTheme.amberBento(this, 16, lightTheme));
            banner.setElevation(dp(8));
            banner.setPadding(dp(14), dp(10), dp(14), dp(10));
            banner.addView(WarrantyTheme.vectorIcon(this, R.drawable.ic_shield_check, 18, WarrantyTheme.amberTxt(lightTheme)));
            banner.addView(spaceH(8));
            TextView st = new TextView(this);
            st.setText(t("Reading receipt & warranty terms..."));
            st.setTextSize(13f);
            st.setTypeface(Typeface.DEFAULT_BOLD);
            st.setTextColor(WarrantyTheme.amberTxt(lightTheme));
            banner.addView(st);
            shell.addView(banner);
            shell.addView(spaceV(10));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setClipChildren(false);
        body.setClipToPadding(false);
        body.setPadding(dp(2), dp(2), dp(2), dp(102));

        buildMainContent(body);

        scroll.addView(body);
        shell.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(shell, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View dock = buildFloatingDock();
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.gravity = Gravity.BOTTOM;
        dlp.setMargins(dp(16), 0, dp(16), dp(12));
        root.addView(dock, dlp);

        setContentView(root);
    }

    private View buildTopHeader() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);

        FrameLayout logo = new FrameLayout(this);
        logo.setElevation(dp(8));
        ImageView logoImg = new ImageView(this);
        logoImg.setImageResource(R.drawable.ic_app_logo_3d);
        logoImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.addView(logoImg, new FrameLayout.LayoutParams(dp(44), dp(44)));
        row.addView(logo, new LinearLayout.LayoutParams(dp(44), dp(44)));
        row.addView(spaceH(10));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView appTitle = new TextView(this);
        appTitle.setText("QWarranty");
        appTitle.setTextSize(20f);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        appTitle.setTextColor(WarrantyTheme.textPrimary(lightTheme));
        titles.addView(appTitle);

        boolean isPro = ProEntitlementManager.isPro(this);
        TextView quotaTv = new TextView(this);
        quotaTv.setText(isPro ? t("Pro Active") : tf("Free %d/5 today", DailyQuotaManager.getRemaining(this, false)));
        quotaTv.setTextSize(11.5f);
        quotaTv.setTextColor(isPro ? WarrantyTheme.primary(lightTheme) : WarrantyTheme.textMuted(lightTheme));
        titles.addView(quotaTv);
        row.addView(titles);

        FrameLayout menuBtn = new FrameLayout(this);
        WarrantyTheme.applyGlassDepth(menuBtn, 14, lightTheme, 8);
        WarrantyTheme.attachPressScale(menuBtn);
        menuBtn.addView(WarrantyTheme.vectorIcon(this, R.drawable.ic_menu, 20, WarrantyTheme.textPrimary(lightTheme)),
                new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        menuBtn.setClickable(true);
        menuBtn.setOnClickListener(v -> showMenuSheet());
        row.addView(menuBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
        return row;
    }

    private View buildFloatingDock() {
        FrameLayout container = new FrameLayout(this);
        container.setClipChildren(false);
        container.setClipToPadding(false);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(WarrantyTheme.floatingDockBg(this, lightTheme));
        bar.setPadding(dp(8), dp(6), dp(8), dp(6));
        bar.setElevation(dp(12));
        if (Build.VERSION.SDK_INT >= 28) {
            int sc = lightTheme ? Color.parseColor("#3B4F46E5") : Color.parseColor("#66000000");
            bar.setOutlineAmbientShadowColor(sc);
            bar.setOutlineSpotShadowColor(sc);
        }

        bar.addView(dockTab(R.drawable.ic_shield_check, t("Vault"), currentPage == PAGE_VAULT, () -> {
            if (currentPage != PAGE_VAULT) { currentPage = PAGE_VAULT; rebuildUi(); }
        }));
        bar.addView(spaceH(134));
        bar.addView(dockTab(R.drawable.ic_history, t("Expiring"), currentPage == PAGE_EXPIRING, () -> {
            if (currentPage != PAGE_EXPIRING) { currentPage = PAGE_EXPIRING; rebuildUi(); }
        }));

        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(62));
        barLp.gravity = Gravity.BOTTOM;
        barLp.topMargin = dp(10);
        container.addView(bar, barLp);

        LinearLayout fab = new LinearLayout(this);
        fab.setOrientation(LinearLayout.HORIZONTAL);
        fab.setGravity(Gravity.CENTER);
        fab.setBackground(WarrantyTheme.luminousPill(this, 24));
        fab.setPadding(dp(18), 0, dp(18), 0);
        fab.setElevation(dp(14));
        if (Build.VERSION.SDK_INT >= 28) {
            fab.setOutlineAmbientShadowColor(Color.parseColor("#664F46E5"));
            fab.setOutlineSpotShadowColor(Color.parseColor("#664F46E5"));
        }
        fab.setClickable(true);
        WarrantyTheme.attachPressScale(fab);
        fab.addView(WarrantyTheme.vectorIcon(this, R.drawable.ic_plus, 18, Color.WHITE));
        fab.addView(spaceH(6));
        TextView ft = new TextView(this);
        ft.setText(t("Scan Bill"));
        ft.setTextSize(13f);
        ft.setTypeface(Typeface.DEFAULT_BOLD);
        ft.setTextColor(Color.WHITE);
        fab.addView(ft);
        fab.setOnClickListener(v -> showScanChooserSheet());

        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48));
        fabLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        container.addView(fab, fabLp);
        return container;
    }

    private View dockTab(int iconRes, String label, boolean active, Runnable onTap) {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setGravity(Gravity.CENTER);
        tab.setClickable(true);
        tab.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        int col = active ? WarrantyTheme.primary(lightTheme) : WarrantyTheme.textMuted(lightTheme);

        ImageView iv = WarrantyTheme.vectorIcon(this, iconRes, 20, col);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(20), dp(20));
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        tab.addView(iv, ilp);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(col);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.CENTER_HORIZONTAL;
        tlp.topMargin = dp(2);
        tab.addView(tv, tlp);
        tab.setOnClickListener(v -> onTap.run());
        return tab;
    }

    private void buildMainContent(LinearLayout parent) {
        List<WarrantyModels.WarrantyItem> all = WarrantyRepository.list(this);
        double totalValue = 0.0;
        int activeCount = 0;
        int expiringCount = 0;
        for (WarrantyModels.WarrantyItem w : all) {
            long days = WarrantyParser.daysUntilExpiry(w.expiryDate);
            if (days > 0) {
                activeCount++;
                totalValue += w.priceAmount;
                if (days <= 60) expiringCount++;
            }
        }

        // 1. 2-Column Bento Protected-Value Grid
        LinearLayout bentoRow = new LinearLayout(this);
        bentoRow.setOrientation(LinearLayout.HORIZONTAL);
        bentoRow.setClipChildren(false);
        bentoRow.setClipToPadding(false);

        LinearLayout leftBento = new LinearLayout(this);
        leftBento.setOrientation(LinearLayout.VERTICAL);
        WarrantyTheme.applyGlassDepth(leftBento, 20, lightTheme, 10);
        leftBento.setPadding(dp(14), dp(14), dp(14), dp(14));
        TextView lbl1 = new TextView(this);
        lbl1.setText(t("PROTECTED VALUE"));
        lbl1.setTextSize(10.5f);
        lbl1.setTypeface(Typeface.DEFAULT_BOLD);
        lbl1.setTextColor(WarrantyTheme.textMuted(lightTheme));
        leftBento.addView(lbl1);
        TextView val1 = new TextView(this);
        val1.setText(String.format(Locale.US, "฿%,.0f", totalValue));
        val1.setTextSize(21f);
        val1.setTypeface(Typeface.DEFAULT_BOLD);
        val1.setTextColor(WarrantyTheme.primary(lightTheme));
        leftBento.addView(val1);
        TextView sub1 = new TextView(this);
        sub1.setText(activeCount + " " + t("ACTIVE ITEMS"));
        sub1.setTextSize(11f);
        sub1.setTextColor(WarrantyTheme.textMuted(lightTheme));
        leftBento.addView(sub1);

        LinearLayout rightBento = new LinearLayout(this);
        rightBento.setOrientation(LinearLayout.VERTICAL);
        rightBento.setBackground(WarrantyTheme.amberBento(this, 20, lightTheme));
        rightBento.setElevation(dp(10));
        rightBento.setPadding(dp(14), dp(14), dp(14), dp(14));
        TextView lbl2 = new TextView(this);
        lbl2.setText(t("Expiring"));
        lbl2.setTextSize(10.5f);
        lbl2.setTypeface(Typeface.DEFAULT_BOLD);
        lbl2.setTextColor(WarrantyTheme.amberTxt(lightTheme));
        rightBento.addView(lbl2);
        TextView val2 = new TextView(this);
        val2.setText(expiringCount > 0 ? tf("%d Expiring <=60d", expiringCount) : t("All clear"));
        val2.setTextSize(14f);
        val2.setTypeface(Typeface.DEFAULT_BOLD);
        val2.setTextColor(WarrantyTheme.textPrimary(lightTheme));
        rightBento.addView(val2);
        rightBento.addView(spaceV(6));
        TextView csvBtn = new TextView(this);
        csvBtn.setText(t("Export CSV"));
        csvBtn.setTextSize(11.5f);
        csvBtn.setTypeface(Typeface.DEFAULT_BOLD);
        csvBtn.setGravity(Gravity.CENTER);
        csvBtn.setTextColor(Color.WHITE);
        csvBtn.setBackground(WarrantyTheme.luminousPill(this, 12));
        csvBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        csvBtn.setClickable(true);
        WarrantyTheme.attachPressScale(csvBtn);
        csvBtn.setOnClickListener(v -> shareCsv(all));
        rightBento.addView(csvBtn);

        bentoRow.addView(leftBento, new LinearLayout.LayoutParams(0, dp(116), 1.05f));
        bentoRow.addView(spaceH(10));
        bentoRow.addView(rightBento, new LinearLayout.LayoutParams(0, dp(116), 1f));
        parent.addView(bentoRow);
        parent.addView(spaceV(12));

        // 2. Search Bar + Category Filter Strip
        LinearLayout searchCard = new LinearLayout(this);
        searchCard.setOrientation(LinearLayout.HORIZONTAL);
        searchCard.setGravity(Gravity.CENTER_VERTICAL);
        WarrantyTheme.applyGlassDepth(searchCard, 16, lightTheme, 8);
        searchCard.setPadding(dp(12), dp(2), dp(12), dp(2));
        searchCard.addView(WarrantyTheme.vectorIcon(this, R.drawable.ic_search, 18, WarrantyTheme.textMuted(lightTheme)));
        searchCard.addView(spaceH(8));

        EditText searchEt = new EditText(this);
        searchEt.setHint(t("Search product, store, or serial..."));
        searchEt.setText(searchQuery);
        searchEt.setSingleLine(true);
        searchEt.setBackground(null);
        searchEt.setTextSize(13.5f);
        searchEt.setTextColor(WarrantyTheme.textPrimary(lightTheme));
        searchEt.setHintTextColor(WarrantyTheme.textMuted(lightTheme));
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                searchQuery = s.toString();
                refreshList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        searchCard.addView(searchEt, new LinearLayout.LayoutParams(0, dp(42), 1f));
        parent.addView(searchCard);
        parent.addView(spaceV(10));

        if (currentPage == PAGE_VAULT) {
            HorizontalScrollView hsv = new HorizontalScrollView(this);
            hsv.setHorizontalScrollBarEnabled(false);
            hsv.setClipChildren(false);
            LinearLayout chipRow = new LinearLayout(this);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            chipRow.setClipChildren(false);
            chipRow.addView(filterChip("ALL", t("All")));
            for (String cat : CATEGORIES) {
                chipRow.addView(spaceH(6));
                chipRow.addView(filterChip(cat, t(cat)));
            }
            hsv.addView(chipRow);
            parent.addView(hsv);
            parent.addView(spaceV(12));
        }

        vaultListHost = new LinearLayout(this);
        vaultListHost.setOrientation(LinearLayout.VERTICAL);
        vaultListHost.setClipChildren(false);
        vaultListHost.setClipToPadding(false);
        parent.addView(vaultListHost);
        refreshList();
    }

    private void refreshList() {
        if (vaultListHost == null) return;
        vaultListHost.removeAllViews();
        List<WarrantyModels.WarrantyItem> all = WarrantyRepository.list(this);
        String q = searchQuery.trim().toLowerCase(Locale.US);
        int shown = 0;

        for (WarrantyModels.WarrantyItem w : all) {
            long daysLeft = WarrantyParser.daysUntilExpiry(w.expiryDate);
            if (currentPage == PAGE_EXPIRING && (daysLeft > 60)) continue;
            if (currentPage == PAGE_VAULT && !"ALL".equals(selectedCat) && !selectedCat.equals(w.category)) continue;
            if (!q.isEmpty() && !w.productName.toLowerCase(Locale.US).contains(q)
                    && !w.storeName.toLowerCase(Locale.US).contains(q)
                    && !w.serialNumber.toLowerCase(Locale.US).contains(q)) continue;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            WarrantyTheme.applyGlassDepth(card, 18, lightTheme, 9);
            WarrantyTheme.attachPressScale(card);
            card.setPadding(dp(12), dp(12), dp(14), dp(12));
            card.setClickable(true);
            card.setOnClickListener(v -> showItemDetailDialog(w));

            WarrantyCanvasViews.ExpiryRingView ring = new WarrantyCanvasViews.ExpiryRingView(this);
            ring.setState(daysLeft, w.warrantyMonths,
                    lightTheme ? Color.parseColor("#DDE2EC") : Color.parseColor("#33FFFFFF"),
                    WarrantyTheme.textPrimary(lightTheme));
            card.addView(ring, new LinearLayout.LayoutParams(dp(58), dp(58)));
            card.addView(spaceH(10));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView nm = new TextView(this);
            nm.setText(w.productName);
            nm.setTextSize(15f);
            nm.setTypeface(Typeface.DEFAULT_BOLD);
            nm.setTextColor(WarrantyTheme.textPrimary(lightTheme));
            nm.setMaxLines(1);
            nm.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(nm);

            TextView st = new TextView(this);
            String storeTxt = w.storeName.isEmpty() ? t(w.category) : w.storeName;
            st.setText(storeTxt + " · " + String.format(Locale.US, "฿%,.0f", w.priceAmount));
            st.setTextSize(12.5f);
            st.setTextColor(WarrantyTheme.textMuted(lightTheme));
            col.addView(st);

            TextView exp = new TextView(this);
            exp.setText((daysLeft > 0 ? tf("%dd left", daysLeft) : tf("Expired %dd", Math.abs(daysLeft))) + " · " + w.expiryDate);
            exp.setTextSize(11.5f);
            exp.setTypeface(Typeface.DEFAULT_BOLD);
            exp.setTextColor(WarrantyTheme.expiryColor(daysLeft));
            col.addView(exp);

            card.addView(col);
            vaultListHost.addView(card);
            vaultListHost.addView(spaceV(10));
            shown++;
        }

        if (shown == 0) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            WarrantyTheme.applyGlassDepth(empty, 20, lightTheme, 8);
            empty.setPadding(dp(20), dp(26), dp(20), dp(26));
            ImageView hero3d = new ImageView(this);
            hero3d.setImageResource(R.drawable.ic_app_logo_3d);
            hero3d.setScaleType(ImageView.ScaleType.FIT_CENTER);
            empty.addView(hero3d, new LinearLayout.LayoutParams(dp(74), dp(74)));
            empty.addView(spaceV(10));
            TextView et = new TextView(this);
            et.setText(t(currentPage == PAGE_EXPIRING
                    ? "No items expiring within 60 days"
                    : "No warranty records yet — tap + Scan Bill below"));
            et.setTextSize(13.5f);
            et.setGravity(Gravity.CENTER);
            et.setTextColor(WarrantyTheme.textMuted(lightTheme));
            empty.addView(et);
            vaultListHost.addView(empty);
        }
    }

    private View filterChip(String catKey, String label) {
        boolean sel = catKey.equals(selectedCat);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(sel ? Color.WHITE : WarrantyTheme.textPrimary(lightTheme));
        tv.setBackground(sel ? WarrantyTheme.luminousPill(this, 16) : WarrantyTheme.mutedPill(this, 16, lightTheme));
        tv.setElevation(sel ? dp(6) : dp(2));
        tv.setPadding(dp(14), dp(7), dp(14), dp(7));
        tv.setClickable(true);
        WarrantyTheme.attachPressScale(tv);
        tv.setOnClickListener(v -> { selectedCat = catKey; rebuildUi(); });
        return tv;
    }

    private void showItemDetailDialog(WarrantyModels.WarrantyItem w) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(WarrantyTheme.modalSurface(this, 24, lightTheme));
        outer.setElevation(dp(18));
        outer.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText(w.productName);
        title.setTextSize(18f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(WarrantyTheme.textPrimary(lightTheme));
        outer.addView(title);

        TextView sub = new TextView(this);
        sub.setText(w.storeName + " · " + String.format(Locale.US, "฿%,.0f", w.priceAmount));
        sub.setTextSize(13.5f);
        sub.setTypeface(Typeface.DEFAULT_BOLD);
        sub.setTextColor(WarrantyTheme.primary(lightTheme));
        outer.addView(sub);
        outer.addView(spaceV(10));

        LinearLayout infoBox = new LinearLayout(this);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setBackground(WarrantyTheme.modalInput(this, 14, lightTheme));
        infoBox.setPadding(dp(12), dp(10), dp(12), dp(10));
        TextView infoTv = new TextView(this);
        infoTv.setText(tf("Purchased %s", w.purchaseDate) + "\n"
                + tf("Expires %s", w.expiryDate) + " (" + w.warrantyMonths + "m)\n"
                + tf("Serial: %s", w.serialNumber.isEmpty() ? "-" : w.serialNumber));
        infoTv.setTextSize(13f);
        infoTv.setTextColor(WarrantyTheme.textPrimary(lightTheme));
        infoBox.addView(infoTv);
        outer.addView(infoBox);
        outer.addView(spaceV(10));

        if (w.imagePath != null && !w.imagePath.isEmpty()) {
            Bitmap thumb = decodeSampledBitmap(w.imagePath, 720, 420);
            if (thumb != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(thumb);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackground(WarrantyTheme.modalInput(this, 12, lightTheme));
                iv.setClipToOutline(true);
                iv.setClickable(true);
                iv.setOnClickListener(v -> showFullPhotoDialog(w.imagePath));
                outer.addView(iv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(130)));
                TextView hint = new TextView(this);
                hint.setText(t("Tap photo to zoom"));
                hint.setTextSize(11f);
                hint.setGravity(Gravity.CENTER);
                hint.setTextColor(WarrantyTheme.textMuted(lightTheme));
                outer.addView(hint);
                outer.addView(spaceV(10));
            }
        }

        outer.addView(actionButton(R.drawable.ic_share, t("Share Claim Card (PNG)"), true, v -> shareClaimPng(w)));
        outer.addView(spaceV(8));
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(actionButton(R.drawable.ic_edit, t("Edit"), false, v -> {
            dlg.dismiss();
            showEditDialog(w);
        }), new LinearLayout.LayoutParams(0, dp(46), 1f));
        actions.addView(spaceH(8));
        actions.addView(actionButton(R.drawable.ic_close, t("Delete"), false, v -> {
            WarrantyRepository.delete(this, w.id);
            dlg.dismiss();
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(46), 1f));
        outer.addView(actions);
        outer.addView(spaceV(8));
        outer.addView(actionButton(R.drawable.ic_check, t("Close"), false, v -> dlg.dismiss()));

        dlg.setContentView(outer);
        styleModalWindow(dlg, 390);
        dlg.show();
    }

    private void showEditDialog(WarrantyModels.WarrantyItem w) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(WarrantyTheme.modalSurface(this, 24, lightTheme));
        outer.setElevation(dp(18));
        outer.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView head = new TextView(this);
        head.setText(t("Review & Save Warranty"));
        head.setTextSize(17.5f);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setTextColor(WarrantyTheme.textPrimary(lightTheme));
        outer.addView(head);
        outer.addView(spaceV(10));

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        EditText prodEt = inputField(t("Product Name"), w.productName);
        EditText storeEt = inputField(t("Store / Brand"), w.storeName);
        EditText serialEt = inputField(t("Serial / IMEI Number"), w.serialNumber);
        EditText dateEt = inputField(t("Purchase Date (YYYY-MM-DD)"), w.purchaseDate);
        EditText monthsEt = inputField(t("Warranty Months (e.g., 12, 24)"), String.valueOf(w.warrantyMonths));
        EditText priceEt = inputField(t("Price Paid"), w.priceAmount > 0 ? String.valueOf(Math.round(w.priceAmount)) : "");

        box.addView(prodEt); box.addView(spaceV(8));
        box.addView(storeEt); box.addView(spaceV(8));

        final String[] pickedCat = { w.category != null ? w.category : WarrantyModels.CAT_TECH };
        HorizontalScrollView cHsv = new HorizontalScrollView(this);
        cHsv.setHorizontalScrollBarEnabled(false);
        LinearLayout cRow = new LinearLayout(this);
        TextView[] cViews = new TextView[CATEGORIES.length];
        Runnable paintCats = () -> {
            for (int i = 0; i < CATEGORIES.length; i++) {
                boolean sel = CATEGORIES[i].equals(pickedCat[0]);
                cViews[i].setBackground(sel ? WarrantyTheme.luminousPill(this, 14) : WarrantyTheme.modalInput(this, 14, lightTheme));
                cViews[i].setTextColor(sel ? Color.WHITE : WarrantyTheme.textPrimary(lightTheme));
            }
        };
        for (int i = 0; i < CATEGORIES.length; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(t(CATEGORIES[i]));
            tv.setTextSize(12f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setPadding(dp(12), dp(6), dp(12), dp(6));
            tv.setOnClickListener(v -> { pickedCat[0] = CATEGORIES[idx]; paintCats.run(); });
            cViews[i] = tv;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = dp(6);
            cRow.addView(tv, lp);
        }
        paintCats.run();
        cHsv.addView(cRow);
        box.addView(cHsv); box.addView(spaceV(8));

        box.addView(serialEt); box.addView(spaceV(8));
        box.addView(dateEt); box.addView(spaceV(8));
        box.addView(monthsEt); box.addView(spaceV(8));
        box.addView(priceEt);

        sv.addView(box);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(spaceV(10));

        outer.addView(actionButton(R.drawable.ic_save, t("Save Warranty"), true, v -> {
            String pn = prodEt.getText().toString().trim();
            w.productName = pn.isEmpty() ? "Warranty Item" : pn;
            w.storeName = storeEt.getText().toString().trim();
            w.category = pickedCat[0];
            w.serialNumber = serialEt.getText().toString().trim();
            String pd = dateEt.getText().toString().trim();
            if (!pd.isEmpty()) w.purchaseDate = pd;
            try { w.warrantyMonths = Math.max(1, Integer.parseInt(monthsEt.getText().toString().trim())); }
            catch (Throwable ignored) { w.warrantyMonths = 12; }
            w.expiryDate = WarrantyParser.addMonthsIso(w.purchaseDate, w.warrantyMonths);
            try { w.priceAmount = Math.max(0.0, Double.parseDouble(priceEt.getText().toString().replace(",", "").trim())); }
            catch (Throwable ignored) { w.priceAmount = 0.0; }
            WarrantyRepository.upsert(this, w);
            dlg.dismiss();
            Toast.makeText(this, t("Warranty saved"), Toast.LENGTH_SHORT).show();
            rebuildUi();
        }));
        outer.addView(spaceV(8));
        outer.addView(actionButton(R.drawable.ic_close, t("Cancel"), false, v -> dlg.dismiss()));

        dlg.setContentView(outer);
        styleModalWindow(dlg, 395);
        int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.85f);
        sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.min(maxH - dp(165), dp(370))));
        dlg.show();
    }

    private void showScanChooserSheet() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(WarrantyTheme.modalSurface(this, 24, lightTheme));
        sheet.setElevation(dp(18));
        sheet.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView head = new TextView(this);
        head.setText(t("Scan Receipt / Warranty Card"));
        head.setTextSize(16.5f);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setTextColor(WarrantyTheme.textPrimary(lightTheme));
        sheet.addView(head);
        sheet.addView(spaceV(12));

        sheet.addView(actionButton(R.drawable.ic_camera, t("Take Receipt Photo"), true, v -> { dlg.dismiss(); openCameraCapture(); }));
        sheet.addView(spaceV(8));
        sheet.addView(actionButton(R.drawable.ic_photo, t("Select Receipt Photo"), false, v -> { dlg.dismiss(); openGalleryPicker(); }));
        sheet.addView(spaceV(8));
        sheet.addView(actionButton(R.drawable.ic_plus, t("Add Warranty Manually"), false, v -> {
            dlg.dismiss();
            String today = WarrantyParser.extractDateIso("");
            showEditDialog(new WarrantyModels.WarrantyItem("war_" + System.currentTimeMillis(), "", "",
                    WarrantyModels.CAT_TECH, "", today, 12, WarrantyParser.addMonthsIso(today, 12), 0.0, "", System.currentTimeMillis()));
        }));

        dlg.setContentView(sheet);
        styleModalWindow(dlg, 360);
        dlg.show();
    }

    private void showMenuSheet() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(WarrantyTheme.modalSurface(this, 24, lightTheme));
        sheet.setElevation(dp(18));
        sheet.setPadding(dp(18), dp(16), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText(t("More & Settings"));
        title.setTextSize(16.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(WarrantyTheme.textPrimary(lightTheme));
        sheet.addView(title);
        sheet.addView(spaceV(12));

        sheet.addView(actionButton(R.drawable.ic_theme_moon,
                lightTheme ? t("Switch to Midnight Sapphire") : t("Switch to Champagne Glass"), false, v -> {
                    lightTheme = !lightTheme;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_LIGHT, lightTheme).apply();
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_language,
                AppLang.isThai(this) ? t("ภาษา: ไทย -> English") : t("Language: English -> ไทย"), false, v -> {
                    AppLang.toggle(this);
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        boolean isPro = ProEntitlementManager.isPro(this);
        String price = ProEntitlementManager.getDisplayPrice(this);
        if (!isPro) {
            sheet.addView(actionButton(R.drawable.ic_play, t("Watch Ad for +2 Free Credits"), false, v -> {
                dlg.dismiss();
                if (adMobManager == null) adMobManager = new AdMobRewardedManager(this);
                adMobManager.showRewardedAd(this, () -> {
                    DailyQuotaManager.grantBonus(this, 2);
                    rebuildUi();
                    Toast.makeText(this, t("Earned +2 free credits!"), Toast.LENGTH_LONG).show();
                }, msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
            }));
            sheet.addView(spaceV(8));
        }
        sheet.addView(actionButton(R.drawable.ic_crown,
                isPro ? t("QWarranty Pro Active (Unlimited)") : tf("Unlock QWarranty Pro (%s Lifetime)", price),
                !isPro, v -> { dlg.dismiss(); if (!isPro) showProPaywallDialog(); }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_crown, t("Restore Purchase"), false, v -> {
            dlg.dismiss();
            proManager.restorePurchases();
        }));
        sheet.addView(spaceV(12));

        LinearLayout engineCard = new LinearLayout(this);
        engineCard.setOrientation(LinearLayout.VERTICAL);
        engineCard.setBackground(WarrantyTheme.modalInput(this, 14, lightTheme));
        engineCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        TextView eh = new TextView(this);
        eh.setText(t("Offline Receipt AI Engine"));
        eh.setTextSize(13f);
        eh.setTypeface(Typeface.DEFAULT_BOLD);
        eh.setTextColor(WarrantyTheme.textPrimary(lightTheme));
        engineCard.addView(eh);
        TextView eb = new TextView(this);
        String statusStr = engineState == EngineState.READY ? t("Thai/EN Receipt AI Ready 100%")
                : (engineState == EngineState.LOADING ? t("Preparing offline Thai/EN receipt AI...")
                : tf("Failed to load AI model: %s", engineError));
        eb.setText(statusStr + "\n" + t("Receipts, serials & claim files stay 100% on your phone. Zero cloud uploads."));
        eb.setTextSize(12f);
        eb.setTextColor(WarrantyTheme.textMuted(lightTheme));
        engineCard.addView(eb);
        sheet.addView(engineCard);

        dlg.setContentView(sheet);
        styleModalWindow(dlg, 380);
        dlg.show();
    }

    private void showProPaywallDialog() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(WarrantyTheme.modalSurface(this, 24, lightTheme));
        box.setElevation(dp(18));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));

        String price = ProEntitlementManager.getDisplayPrice(this);
        TextView title = new TextView(this);
        title.setText(tf("Unlock QWarranty Pro (%s · One-Time)", price));
        title.setTextSize(17.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(WarrantyTheme.textPrimary(lightTheme));
        box.addView(title);
        box.addView(spaceV(6));

        TextView sub = new TextView(this);
        sub.setText(t("Protect every receipt before the thermal ink fades — unlimited scans, claim PNG cards & CSV vault export."));
        sub.setTextSize(13f);
        sub.setTextColor(WarrantyTheme.textMuted(lightTheme));
        box.addView(sub);
        box.addView(spaceV(12));

        String[] perks = {
                t("Unlimited thermal receipt & warranty card OCR scans"),
                t("1-tap Warranty Claim PNG packet & full CSV asset export"),
                t("Ad-free forever — 100% private offline vault")
        };
        for (String pk : perks) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(WarrantyTheme.vectorIcon(this, R.drawable.ic_check, 16, WarrantyTheme.primary(lightTheme)));
            row.addView(spaceH(8));
            TextView tv = new TextView(this);
            tv.setText(pk);
            tv.setTextSize(13f);
            tv.setTextColor(WarrantyTheme.textPrimary(lightTheme));
            row.addView(tv);
            box.addView(row);
            box.addView(spaceV(6));
        }

        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_play, t("Watch Ad for +2 Free Credits"), false, v -> {
            dlg.dismiss();
            if (adMobManager == null) adMobManager = new AdMobRewardedManager(this);
            adMobManager.showRewardedAd(this, () -> {
                DailyQuotaManager.grantBonus(this, 2);
                rebuildUi();
                Toast.makeText(this, t("Earned +2 free credits!"), Toast.LENGTH_LONG).show();
            }, msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_crown, tf("Buy Lifetime Pro (%s)", price), true, v -> {
            dlg.dismiss();
            proManager.launchPurchase();
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_close, t("Close"), false, v -> dlg.dismiss()));

        dlg.setContentView(box);
        styleModalWindow(dlg, 385);
        dlg.show();
    }

    private void showFullPhotoDialog(String imagePath) {
        if (imagePath == null || imagePath.isEmpty()) return;
        Bitmap bmp = decodeSampledBitmap(imagePath, 1600, 1600);
        if (bmp == null) return;
        Dialog dlg = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0B0E17"));
        root.setPadding(dp(12), dp(14), dp(12), dp(14));

        final boolean[] zoomed = { false };
        FrameLayout canvas = new FrameLayout(this);
        canvas.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        Runnable renderPhoto = () -> {
            canvas.removeAllViews();
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            if (!zoomed[0]) {
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                canvas.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } else {
                ScrollView vScroll = new ScrollView(this);
                HorizontalScrollView hScroll = new HorizontalScrollView(this);
                int targetW = Math.max(bmp.getWidth(), getResources().getDisplayMetrics().widthPixels * 2);
                int targetH = Math.round((float) targetW * bmp.getHeight() / Math.max(1, bmp.getWidth()));
                iv.setScaleType(ImageView.ScaleType.FIT_XY);
                hScroll.addView(iv, new ViewGroup.LayoutParams(targetW, targetH));
                vScroll.addView(hScroll);
                canvas.addView(vScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
        };
        renderPhoto.run();
        root.addView(canvas);
        root.addView(spaceV(10));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        TextView zoomBtn = new TextView(this);
        zoomBtn.setText(t("Zoom 100%"));
        zoomBtn.setGravity(Gravity.CENTER);
        zoomBtn.setTypeface(Typeface.DEFAULT_BOLD);
        zoomBtn.setTextColor(Color.WHITE);
        zoomBtn.setBackground(WarrantyTheme.solidPill(this, 16, Color.parseColor("#33FFFFFF")));
        zoomBtn.setOnClickListener(v -> {
            zoomed[0] = !zoomed[0];
            zoomBtn.setText(zoomed[0] ? t("Fit Screen") : t("Zoom 100%"));
            renderPhoto.run();
        });
        bar.addView(zoomBtn, new LinearLayout.LayoutParams(0, dp(46), 1f));
        bar.addView(spaceH(10));
        bar.addView(actionButton(R.drawable.ic_close, t("Close"), true, v -> dlg.dismiss()),
                new LinearLayout.LayoutParams(0, dp(46), 1f));
        root.addView(bar);
        dlg.setContentView(root);
        dlg.show();
    }

    private void shareClaimPng(WarrantyModels.WarrantyItem w) {
        executor.execute(() -> {
            try {
                File f = ClaimPacketExporter.exportClaimPng(this, w);
                Uri u = WarrantyShareProvider.getUriForFile(f);
                runOnUiThread(() -> startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("image/png")
                                .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        t("Share Claim Card (PNG)"))));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, tf("Export failed: %s", e.getMessage()), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void shareCsv(List<WarrantyModels.WarrantyItem> items) {
        if (items.isEmpty()) { showScanChooserSheet(); return; }
        executor.execute(() -> {
            try {
                File f = ClaimPacketExporter.exportCsv(this, items);
                Uri u = WarrantyShareProvider.getUriForFile(f);
                runOnUiThread(() -> startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("text/csv")
                                .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        t("Export CSV"))));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, tf("Export failed: %s", e.getMessage()), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void openGalleryPicker() {
        Intent i = Build.VERSION.SDK_INT >= 33
                ? new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*")
                : new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_PICK_IMAGE);
    }

    private void openCameraCapture() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERM);
            return;
        }
        File f = new File(WarrantyShareProvider.getSharedDir(this), "bill_" + System.currentTimeMillis() + ".jpg");
        pendingCameraUri = WarrantyShareProvider.getUriForFile(f);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraUri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        startActivityForResult(i, REQ_CAMERA);
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] perms, int[] res) {
        if (rc == REQ_CAMERA_PERM) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) openCameraCapture();
            else Toast.makeText(this, t("Camera permission is required to scan receipts"), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int rc, int resCode, Intent data) {
        if (resCode != RESULT_OK) return;
        if (rc == REQ_PICK_IMAGE && data != null && data.getData() != null) processReceiptUri(data.getData());
        else if (rc == REQ_CAMERA && pendingCameraUri != null) processReceiptUri(pendingCameraUri);
    }

    private void processReceiptUri(Uri uri) {
        boolean pro = ProEntitlementManager.isPro(this);
        if (!DailyQuotaManager.canScan(this, pro)) {
            Toast.makeText(this, t("Daily free limit (5/5) reached — Unlock Pro for unlimited scans"), Toast.LENGTH_LONG).show();
            showProPaywallDialog();
            return;
        }
        scanning = true;
        rebuildUi();
        executor.execute(() -> {
            try {
                ensureEngineLoaded();
                File photo = persistScanPhoto(uri);
                String ocr = QTensorOcrNative.nativeRunTextFile(nativeHandle, photo.getAbsolutePath());
                String nlpJson = nlpReady ? QTensorOcrNative.nativeAnalyzeNlpJson(nativeHandle, ocr) : "";
                WarrantyModels.WarrantyItem parsed = WarrantyParser.parse(ocr, nlpJson);
                parsed.imagePath = photo.getAbsolutePath();
                DailyQuotaManager.consumeOne(this, pro);
                runOnUiThread(() -> {
                    scanning = false;
                    rebuildUi();
                    showEditDialog(parsed);
                });
            } catch (Throwable t) {
                Log.e("QWarrantyScan", "scan failed", t);
                runOnUiThread(() -> {
                    scanning = false;
                    rebuildUi();
                    Toast.makeText(this, tf("Failed to load AI model: %s", t.getMessage()), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private File persistScanPhoto(Uri uri) throws Exception {
        File dir = new File(getFilesDir(), "receipt_photos");
        if (!dir.exists()) dir.mkdirs();
        File dst = new File(dir, "rcp_" + System.currentTimeMillis() + ".jpg");
        try (InputStream in = getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(dst)) {
            if (in == null) throw new IllegalStateException("Cannot open image");
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        }
        return dst;
    }

    private Bitmap decodeSampledBitmap(String path, int reqW, int reqH) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, opts);
        int inSampleSize = 1;
        while ((opts.outHeight / inSampleSize) > reqH && (opts.outWidth / inSampleSize) > reqW) inSampleSize *= 2;
        opts.inSampleSize = inSampleSize;
        opts.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(path, opts);
    }

    private EditText inputField(String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setTextSize(13.5f);
        et.setTextColor(WarrantyTheme.textPrimary(lightTheme));
        et.setHintTextColor(WarrantyTheme.textMuted(lightTheme));
        et.setBackground(WarrantyTheme.modalInput(this, 12, lightTheme));
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        return et;
    }

    private View actionButton(int iconRes, String label, boolean primary, View.OnClickListener click) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(primary ? WarrantyTheme.luminousPill(this, 16) : WarrantyTheme.modalInput(this, 16, lightTheme));
        b.setElevation(primary ? dp(6) : dp(2));
        b.setPadding(dp(14), dp(12), dp(14), dp(12));
        b.setClickable(true);
        WarrantyTheme.attachPressScale(b);
        b.addView(WarrantyTheme.vectorIcon(this, iconRes, 17, primary ? Color.WHITE : WarrantyTheme.textPrimary(lightTheme)));
        b.addView(spaceH(8));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(primary ? Color.WHITE : WarrantyTheme.textPrimary(lightTheme));
        b.addView(tv);
        b.setOnClickListener(click);
        return b;
    }

    private void styleModalWindow(Dialog dlg, int maxWidthDp) {
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.76f);
            if (Build.VERSION.SDK_INT >= 31) w.setBackgroundBlurRadius(dp(22));
            int screenW = getResources().getDisplayMetrics().widthPixels;
            w.setLayout(Math.min(screenW - dp(24), dp(maxWidthDp)), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private View spaceH(int dpVal) { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(dp(dpVal), 1)); return v; }
    private View spaceV(int dpVal) { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(dpVal))); return v; }
}
