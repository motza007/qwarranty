package com.pmdeveloper.qwarranty;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Generates clean Claim Summary PNG packets and CSV asset backups locally.
 */
public final class ClaimPacketExporter {
    private ClaimPacketExporter() {}

    public static File exportClaimPng(Context ctx, WarrantyModels.WarrantyItem w) throws Exception {
        int W = 1080, H = 1520;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setShader(new LinearGradient(0, 0, W, H,
                Color.parseColor("#312E81"), Color.parseColor("#6D28D9"), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, bgPaint);

        Paint card = new Paint(Paint.ANTI_ALIAS_FLAG);
        card.setColor(Color.parseColor("#FAFFFFFF"));
        c.drawRoundRect(new RectF(56, 70, W - 56, H - 70), 42, 42, card);

        TextPaint h1 = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        h1.setColor(Color.parseColor("#0F172A"));
        h1.setTypeface(Typeface.DEFAULT_BOLD);
        h1.setTextSize(46f);
        c.drawText("QWarranty Claim Packet", 104, 164, h1);

        TextPaint prodP = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        prodP.setColor(Color.parseColor("#4F46E5"));
        prodP.setTypeface(Typeface.DEFAULT_BOLD);
        prodP.setTextSize(38f);
        c.drawText(w.productName.length() > 38 ? w.productName.substring(0, 37) + "…" : w.productName, 104, 232, prodP);

        TextPaint rowP = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        rowP.setColor(Color.parseColor("#334155"));
        rowP.setTextSize(29f);

        String[] rows = {
                AppLang.t(ctx, "Store / Brand") + ": " + w.storeName,
                AppLang.tf(ctx, "Serial: %s", w.serialNumber.isEmpty() ? "-" : w.serialNumber),
                AppLang.tf(ctx, "Purchased %s", w.purchaseDate),
                AppLang.tf(ctx, "Expires %s", w.expiryDate) + " (" + w.warrantyMonths + " mo)",
                AppLang.t(ctx, "Price Paid") + ": " + String.format(Locale.US, "฿%,.0f", w.priceAmount)
        };
        float y = 308f;
        for (String r : rows) {
            c.drawText(r, 104, y, rowP);
            y += 56f;
        }

        if (w.imagePath != null && !w.imagePath.isEmpty()) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 2;
            Bitmap thumb = BitmapFactory.decodeFile(w.imagePath, opts);
            if (thumb != null) {
                RectF dst = new RectF(104, y + 24, W - 104, H - 124);
                c.drawBitmap(thumb, null, dst, null);
                thumb.recycle();
            }
        }

        File out = new File(WarrantyShareProvider.getSharedDir(ctx), "QWarranty_Claim_" + System.currentTimeMillis() + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos);
            fos.flush();
        }
        bmp.recycle();
        return out;
    }

    public static File exportCsv(Context ctx, List<WarrantyModels.WarrantyItem> items) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("Product,Store,Category,Serial,PurchaseDate,Months,ExpiryDate,Price\n");
        for (WarrantyModels.WarrantyItem w : items) {
            sb.append(csvEsc(w.productName)).append(',')
                    .append(csvEsc(w.storeName)).append(',')
                    .append(csvEsc(w.category)).append(',')
                    .append(csvEsc(w.serialNumber)).append(',')
                    .append(csvEsc(w.purchaseDate)).append(',')
                    .append(w.warrantyMonths).append(',')
                    .append(csvEsc(w.expiryDate)).append(',')
                    .append(String.format(Locale.US, "%.2f", w.priceAmount)).append('\n');
        }
        File out = new File(WarrantyShareProvider.getSharedDir(ctx), "QWarranty_Vault_" + System.currentTimeMillis() + ".csv");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            fos.flush();
        }
        return out;
    }

    private static String csvEsc(String s) {
        String v = s == null ? "" : s.replace("\"", "\"\"");
        return "\"" + v + "\"";
    }
}
