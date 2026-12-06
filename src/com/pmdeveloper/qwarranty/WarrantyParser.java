package com.pmdeveloper.qwarranty;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline parser for receipts and warranty cards supporting Thai Buddhist Era (พ.ศ.) & Gregorian (ค.ศ.),
 * Serial/IMEI extraction, price totals, and warranty duration calculation.
 */
public final class WarrantyParser {
    private static final Pattern BBOX_PATTERN = Pattern.compile("<!--\\s*BBOX:[^>]*-->");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]+>");
    private static final Pattern SERIAL_PATTERN = Pattern.compile("(?i)(?:S/N|SN|Serial(?:\\s*No\\.?)?|IMEI(?:\\s*1)?)\\s*[:#\\-]?\\s*([A-Z0-9\\-]{6,24})");
    private static final Pattern DATE_YMD = Pattern.compile("(20[0-9]{2}|25[0-9]{2})[/\\-.]([0-9]{1,2})[/\\-.]([0-9]{1,2})");
    private static final Pattern DATE_DMY = Pattern.compile("([0-9]{1,2})[/\\-.]([0-9]{1,2})[/\\-.](20[0-9]{2}|25[0-9]{2}|[0-9]{2})");
    private static final Pattern WARRANTY_YEARS = Pattern.compile("(?i)(?:รับประกัน|warranty|guarantee|ประกัน)\\s*([0-9]+)\\s*(?:ปี|yr|yrs|year|years)");
    private static final Pattern WARRANTY_MONTHS = Pattern.compile("(?i)(?:รับประกัน|warranty|guarantee|ประกัน)\\s*([0-9]+)\\s*(?:เดือน|mo|mos|month|months)");
    private static final Pattern WARRANTY_DAYS = Pattern.compile("(?i)(?:รับประกัน|warranty|guarantee|ประกัน)\\s*([0-9]+)\\s*(?:วัน|day|days)");
    private static final Pattern PRICE_PATTERN = Pattern.compile("(?i)(?:รวมทั้งสิ้น|ยอดสุทธิ|grand\\s*total|total|amount|net|ราคา|฿)\\s*[:\\-]?\\s*฿?\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)");

    private WarrantyParser() {}

    public static WarrantyModels.WarrantyItem parse(String ocrText, String nlpJson) {
        String clean = sanitizeRawText(ocrText);
        List<String> lines = splitLines(clean);

        String store = extractStore(lines);
        String product = extractProduct(lines, store, nlpJson);
        String category = classifyCategory(clean);
        String serial = extractSerial(clean);
        String purchaseDate = extractDateIso(clean);
        int months = extractWarrantyMonths(clean);
        String expiryDate = addMonthsIso(purchaseDate, months);
        double price = extractPrice(clean);

        return new WarrantyModels.WarrantyItem(
                "war_" + System.currentTimeMillis(),
                product,
                store,
                category,
                serial,
                purchaseDate,
                months,
                expiryDate,
                price,
                "",
                System.currentTimeMillis()
        );
    }

    public static String sanitizeRawText(String raw) {
        if (raw == null) return "";
        String s = BBOX_PATTERN.matcher(raw).replaceAll(" ");
        s = HTML_TAG_PATTERN.matcher(s).replaceAll(" ");
        return s.replace("**", "").replace("__", "").replace("`", "").trim();
    }

    private static List<String> splitLines(String text) {
        List<String> out = new ArrayList<>();
        for (String ln : text.split("\\r?\\n")) {
            String c = ln.replaceFirst("^(#+|\\*|\\-|•)\\s*", "").trim();
            if (!c.isEmpty() && !c.startsWith("{") && !c.startsWith("}")) out.add(c);
        }
        return out;
    }

    private static String extractStore(List<String> lines) {
        for (String ln : lines) {
            String low = ln.toLowerCase(Locale.US);
            if (low.contains("advice") || low.contains("jib") || low.contains("banana") || low.contains("studio7")
                    || low.contains("istudio") || low.contains("power buy") || low.contains("powerbuy")
                    || low.contains("homepro") || low.contains("lotus") || low.contains("big c")
                    || low.contains("jaymart") || low.contains("shopee") || low.contains("lazada")
                    || low.contains("apple") || low.contains("samsung") || low.contains("b-quik")
                    || ln.contains("บริษัท") || ln.contains("ห้างหุ้นส่วน")) {
                return limitLen(ln, 44);
            }
        }
        return !lines.isEmpty() ? limitLen(lines.get(0), 44) : "Retail Store";
    }

    private static String extractProduct(List<String> lines, String store, String nlpJson) {
        for (String ln : lines) {
            if (ln.contains("สินค้า") || ln.toLowerCase(Locale.US).startsWith("item:") || ln.toLowerCase(Locale.US).startsWith("product:") || ln.toLowerCase(Locale.US).startsWith("model:")) {
                String v = ln.replaceFirst("(?i)^.*?(?:สินค้า|item|product|model)\\s*[:\\-]?\\s*", "").trim();
                if (v.length() >= 3) return limitLen(v, 56);
            }
        }
        for (String ln : lines) {
            if (ln.equals(store)) continue;
            String low = ln.toLowerCase(Locale.US);
            if (low.contains("tax id") || ln.contains("เลขประจำตัวผู้เสียภาษี") || ln.contains("ใบเสร็จ")
                    || low.contains("receipt") || low.contains("s/n") || low.contains("serial")
                    || low.contains("total") || ln.contains("รวมทั้งสิ้น")) continue;
            if (ln.matches(".*[A-Za-zก-ฮ].*") && ln.length() >= 4) {
                return limitLen(ln, 56);
            }
        }
        if (nlpJson != null && nlpJson.trim().startsWith("{")) {
            try {
                String t = new JSONObject(nlpJson).optString("title", "").trim();
                if (!t.isEmpty() && !t.contains("{")) return limitLen(t, 56);
            } catch (Throwable ignored) {}
        }
        return "Warranty Item";
    }

    public static String classifyCategory(String text) {
        String low = text.toLowerCase(Locale.US);
        if (low.contains("iphone") || low.contains("samsung") || low.contains("ipad") || low.contains("laptop")
                || low.contains("macbook") || low.contains("monitor") || low.contains("ssd") || low.contains("gpu")
                || low.contains("camera") || low.contains("phone") || text.contains("มือถือ") || text.contains("โน้ตบุ๊ก")) {
            return WarrantyModels.CAT_TECH;
        }
        if (low.contains("tv") || low.contains("air") || low.contains("fridge") || low.contains("washer")
                || low.contains("dyson") || low.contains("inverter") || text.contains("แอร์")
                || text.contains("ตู้เย็น") || text.contains("เครื่องซักผ้า") || text.contains("ทีวี") || text.contains("พัดลม")) {
            return WarrantyModels.CAT_APPLIANCE;
        }
        if (low.contains("tire") || low.contains("battery") || low.contains("b-quik") || text.contains("ยางรถยนต์")
                || text.contains("แบตเตอรี่") || text.contains("มอเตอร์ไซค์") || text.contains("รถยนต์")) {
            return WarrantyModels.CAT_AUTO;
        }
        return WarrantyModels.CAT_OTHER;
    }

    private static String extractSerial(String text) {
        Matcher m = SERIAL_PATTERN.matcher(text);
        if (m.find()) return m.group(1).trim();
        return "";
    }

    public static String extractDateIso(String text) {
        Matcher mYmd = DATE_YMD.matcher(text);
        if (mYmd.find()) {
            int y = toGregorianYear(Integer.parseInt(mYmd.group(1)));
            int mo = clamp(Integer.parseInt(mYmd.group(2)), 1, 12);
            int dy = clamp(Integer.parseInt(mYmd.group(3)), 1, 31);
            return String.format(Locale.US, "%04d-%02d-%02d", y, mo, dy);
        }
        Matcher mDmy = DATE_DMY.matcher(text);
        if (mDmy.find()) {
            int dy = clamp(Integer.parseInt(mDmy.group(1)), 1, 31);
            int mo = clamp(Integer.parseInt(mDmy.group(2)), 1, 12);
            int yRaw = Integer.parseInt(mDmy.group(3));
            if (yRaw < 100) yRaw = (yRaw >= 60 ? 2500 + yRaw : 2000 + yRaw);
            int y = toGregorianYear(yRaw);
            return String.format(Locale.US, "%04d-%02d-%02d", y, mo, dy);
        }
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private static int toGregorianYear(int y) {
        return y >= 2400 ? y - 543 : y;
    }

    public static int extractWarrantyMonths(String text) {
        Matcher my = WARRANTY_YEARS.matcher(text);
        if (my.find()) return Math.max(1, Integer.parseInt(my.group(1)) * 12);
        Matcher mm = WARRANTY_MONTHS.matcher(text);
        if (mm.find()) return Math.max(1, Integer.parseInt(mm.group(1)));
        Matcher md = WARRANTY_DAYS.matcher(text);
        if (md.find()) return Math.max(1, Math.round(Integer.parseInt(md.group(1)) / 30f));
        return 12;
    }

    public static String addMonthsIso(String isoDate, int months) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Date d = sdf.parse(isoDate);
            Calendar cal = Calendar.getInstance();
            cal.setTime(d != null ? d : new Date());
            cal.add(Calendar.MONTH, Math.max(1, months));
            return sdf.format(cal.getTime());
        } catch (Throwable t) {
            return isoDate;
        }
    }

    public static long daysUntilExpiry(String expiryIso) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Date exp = sdf.parse(expiryIso);
            Date today = sdf.parse(sdf.format(new Date()));
            if (exp == null || today == null) return 0L;
            return Math.round((exp.getTime() - today.getTime()) / 86400000.0);
        } catch (Throwable t) {
            return 0L;
        }
    }

    private static double extractPrice(String text) {
        Matcher m = PRICE_PATTERN.matcher(text);
        double best = 0.0;
        while (m.find()) {
            try {
                double val = Double.parseDouble(m.group(1).replace(",", ""));
                if (val > best) best = val;
            } catch (Throwable ignored) {}
        }
        return best;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    private static String limitLen(String s, int max) { return s.length() <= max ? s : s.substring(0, max - 1) + "…"; }
}
