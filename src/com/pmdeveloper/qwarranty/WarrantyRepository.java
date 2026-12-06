package com.pmdeveloper.qwarranty;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Local JSON persistence for QWarranty protected items and receipts.
 */
public final class WarrantyRepository {
    private static final String FILE_NAME = "qwarranty_vault.json";

    private WarrantyRepository() {}

    public static synchronized List<WarrantyModels.WarrantyItem> list(Context ctx) {
        List<WarrantyModels.WarrantyItem> out = new ArrayList<>();
        try {
            File f = new File(ctx.getFilesDir(), FILE_NAME);
            if (!f.exists()) return out;
            JSONArray arr = new JSONArray(readFile(f));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new WarrantyModels.WarrantyItem(
                        o.optString("id"),
                        o.optString("productName"),
                        o.optString("storeName", ""),
                        o.optString("category", WarrantyModels.CAT_TECH),
                        o.optString("serialNumber", ""),
                        o.optString("purchaseDate", "2026-01-01"),
                        o.optInt("warrantyMonths", 12),
                        o.optString("expiryDate", "2027-01-01"),
                        o.optDouble("priceAmount", 0.0),
                        o.optString("imagePath", ""),
                        o.optLong("createdAt", 0L)
                ));
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static synchronized void saveAll(Context ctx, List<WarrantyModels.WarrantyItem> items) {
        try {
            JSONArray arr = new JSONArray();
            for (WarrantyModels.WarrantyItem w : items) {
                JSONObject o = new JSONObject();
                o.put("id", w.id);
                o.put("productName", w.productName);
                o.put("storeName", w.storeName);
                o.put("category", w.category);
                o.put("serialNumber", w.serialNumber);
                o.put("purchaseDate", w.purchaseDate);
                o.put("warrantyMonths", w.warrantyMonths);
                o.put("expiryDate", w.expiryDate);
                o.put("priceAmount", w.priceAmount);
                o.put("imagePath", w.imagePath);
                o.put("createdAt", w.createdAt);
                arr.put(o);
            }
            writeFile(new File(ctx.getFilesDir(), FILE_NAME), arr.toString());
        } catch (Throwable ignored) {}
    }

    public static synchronized void upsert(Context ctx, WarrantyModels.WarrantyItem item) {
        List<WarrantyModels.WarrantyItem> items = list(ctx);
        boolean found = false;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id.equals(item.id)) {
                items.set(i, item);
                found = true;
                break;
            }
        }
        if (!found) items.add(0, item);
        saveAll(ctx, items);
    }

    public static synchronized void delete(Context ctx, String id) {
        List<WarrantyModels.WarrantyItem> items = list(ctx);
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).id.equals(id)) {
                String img = items.get(i).imagePath;
                if (img != null && !img.isEmpty()) {
                    try { new File(img).delete(); } catch (Throwable ignored) {}
                }
                items.remove(i);
            }
        }
        saveAll(ctx, items);
    }

    private static String readFile(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int read = 0;
            while (read < buf.length) {
                int r = fis.read(buf, read, buf.length - read);
                if (r < 0) break;
                read += r;
            }
            return new String(buf, 0, read, StandardCharsets.UTF_8);
        }
    }

    private static void writeFile(File f, String content) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            fos.flush();
        }
    }
}
