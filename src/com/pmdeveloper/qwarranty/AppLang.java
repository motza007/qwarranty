package com.pmdeveloper.qwarranty;

import android.content.Context;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 1-tap EN/TH localization dictionary for QWarranty Offline Receipt & Warranty Vault.
 */
public final class AppLang {
    private static final String PREFS = "qwarranty_lang_prefs";
    private static final String KEY_LANG = "app_lang";
    public static final String EN = "en";
    public static final String TH = "th";

    private static volatile String cachedLang = null;
    private static final Map<String, String> EN_TO_TH;

    static {
        Map<String, String> m = new HashMap<>();
        m.put("Free %d/5 today", "ฟรีวันนี้ %d/5");
        m.put("Pro Active", "Pro พร้อมใช้งาน");
        m.put("Vault", "คลังประกัน");
        m.put("Scan Bill", "สแกนใบเสร็จ");
        m.put("Expiring", "ใกล้หมดอายุ");

        m.put("PROTECTED VALUE", "มูลค่าสินค้าในประกัน");
        m.put("ACTIVE ITEMS", "สินค้ายังไม่หมดประกัน");
        m.put("%d Expiring <=60d", "ใกล้หมด %d รายการ (<=60วัน)");
        m.put("Export CSV", "ส่งออก CSV");
        m.put("All clear", "ยังอยู่ในประกันทั้งหมด");

        m.put("All", "ทั้งหมด");
        m.put("Mobile & Tech", "มือถือ/ไอที");
        m.put("Appliances", "เครื่องใช้ไฟฟ้า");
        m.put("Auto & Bike", "รถยนต์/อะไหล่");
        m.put("Other", "อื่นๆ");

        m.put("%dd left", "เหลือ %d วัน");
        m.put("Expired %dd", "หมดอายุ %d วัน");
        m.put("Expires %s", "หมดประกัน %s");
        m.put("Purchased %s", "ซื้อวันที่ %s");
        m.put("Serial: %s", "ซีเรียล: %s");

        m.put("Reading receipt & warranty terms...", "กำลังอ่านใบเสร็จและระยะประกันด้วย AI ออฟไลน์...");
        m.put("No warranty records yet — tap + Scan Bill below", "ยังไม่มีใบรับประกัน — แตะ + สแกนใบเสร็จ ด้านล่างได้เลย");
        m.put("No items expiring within 60 days", "ไม่มีสินค้าที่จะหมดประกันภายใน 60 วันนี้");
        m.put("Search product, store, or serial...", "ค้นหาชื่อสินค้า ร้านค้า หรือหมายเลขซีเรียล...");

        m.put("Scan Receipt / Warranty Card", "สแกนใบเสร็จ / ใบรับประกัน");
        m.put("Take Receipt Photo", "ถ่ายรูปใบเสร็จ / ใบรับประกัน");
        m.put("Select Receipt Photo", "เลือกรูปใบเสร็จในเครื่อง");
        m.put("Add Warranty Manually", "กรอกข้อมูลรับประกันเอง");

        m.put("Review & Save Warranty", "ตรวจสอบและบันทึกใบรับประกัน");
        m.put("Product Name", "ชื่อสินค้า / รุ่น");
        m.put("Store / Brand", "ร้านค้า / ยี่ห้อ");
        m.put("Category", "หมวดหมู่สินค้า");
        m.put("Serial / IMEI Number", "หมายเลข Serial / IMEI");
        m.put("Purchase Date (YYYY-MM-DD)", "วันที่ซื้อ (YYYY-MM-DD)");
        m.put("Warranty Months (e.g., 12, 24)", "ระยะประกันเป็นเดือน (เช่น 12, 24)");
        m.put("Price Paid", "ราคาสินค้า");
        m.put("Save Warranty", "บันทึกเข้าตู้เซฟ");
        m.put("Warranty saved", "บันทึกใบรับประกันเรียบร้อยแล้ว");

        m.put("Share Claim Card (PNG)", "แชร์การ์ดเคลม (PNG)");
        m.put("Attached Receipt Photo", "รูปใบเสร็จต้นฉบับที่แนบ");
        m.put("Tap photo to zoom", "แตะรูปเพื่อขยายเต็มจอ");
        m.put("Zoom 100%", "ซูม 100%");
        m.put("Fit Screen", "พอดีหน้าจอ");
        m.put("Edit", "แก้ไข");
        m.put("Delete", "ลบ");
        m.put("Close", "ปิด");
        m.put("Cancel", "ยกเลิก");

        m.put("More & Settings", "เมนูเพิ่มเติม & ตั้งค่า");
        m.put("Switch to Midnight Sapphire", "สลับเป็นธีม Midnight Sapphire");
        m.put("Switch to Champagne Glass", "สลับเป็นธีม Champagne Glass");
        m.put("Language: English -> ไทย", "Language: English -> ไทย");
        m.put("ภาษา: ไทย -> English", "ภาษา: ไทย -> English");
        m.put("Unlock QWarranty Pro (%s Lifetime)", "ปลดล็อก QWarranty Pro (%s ตลอดชีพ)");
        m.put("QWarranty Pro Active (Unlimited)", "QWarranty Pro ใช้งานอยู่ (ไม่จำกัด)");
        m.put("Restore Purchase", "กู้คืนสิทธิ์การซื้อ (Restore Purchase)");
        m.put("Offline Receipt AI Engine", "ระบบ AI อ่านใบประกันออฟไลน์");
        m.put("Thai/EN Receipt AI Ready 100%", "AI อ่านใบเสร็จไทย/อังกฤษ พร้อมใช้งาน 100%");
        m.put("Preparing offline Thai/EN receipt AI...", "กำลังเตรียมระบบ AI อ่านใบเสร็จ...");
        m.put("Failed to load AI model: %s", "โหลดโมเดล AI ไม่สำเร็จ: %s");
        m.put("Receipts, serials & claim files stay 100% on your phone. Zero cloud uploads.", "รูปใบเสร็จ เลขซีเรียล และยอดซื้อเก็บในเครื่อง 100% ไม่มีการส่งขึ้นคลาวด์");

        m.put("Unlock QWarranty Pro (%s · One-Time)", "ปลดล็อก QWarranty Pro (%s · จ่ายครั้งเดียว)");
        m.put("Protect every receipt before the thermal ink fades — unlimited scans, claim PNG cards & CSV vault export.", "เก็บใบเสร็จสำคัญก่อนหมึกจางหาย — สแกนไม่จำกัด ส่งออกการ์ดเคลมประกัน PNG และบัญชี CSV ครบจบ");
        m.put("Unlimited thermal receipt & warranty card OCR scans", "สแกนใบเสร็จความร้อนและใบรับประกันได้ไม่จำกัด");
        m.put("1-tap Warranty Claim PNG packet & full CSV asset export", "ส่งออกใบสรุปเคลมประกัน PNG และไฟล์ CSV แตะเดียว");
        m.put("Ad-free forever — 100% private offline vault", "ตู้เซฟส่วนตัวออฟไลน์ 100% ไร้โฆษณาถาวร");
        m.put("Buy Lifetime Pro (%s)", "ซื้อสิทธิ์ Pro ตลอดชีพ (%s)");

        m.put("Checking Play Store...", "กำลังตรวจสอบ Play Store...");
        m.put("Play Store unavailable offline — check connection to buy or restore", "ไม่สามารถเชื่อมต่อ Play Store ได้ — กรุณาเช็กอินเทอร์เน็ตเพื่อซื้อหรือกู้คืนสิทธิ์");
        m.put("Pro license restored!", "กู้คืนสิทธิ์ Pro เรียบร้อยแล้ว!");
        m.put("Pro unlocked!", "ปลดล็อกสิทธิ์ Pro เรียบร้อยแล้ว!");
        m.put("Watch Ad for +2 Free Credits", "ดูโฆษณาสั้น รับเพิ่ม +2 ครั้งฟรี");
        m.put("Earned +2 free credits!", "รับสิทธิ์เพิ่มฟรี +2 ครั้งแล้ว!");
        m.put("Ad loading... please try again in a moment", "กำลังโหลดโฆษณา กรุณาลองอีกครั้งสักครู่");
        m.put("No previous purchase found for this Google account", "ไม่พบประวัติการสั่งซื้อในบัญชี Google นี้");
        m.put("Camera permission is required to scan receipts", "ต้องอนุญาตใช้กล้องเพื่อถ่ายรูปใบเสร็จ");
        m.put("Daily free limit (5/5) reached — Unlock Pro for unlimited scans", "ใช้สิทธิ์สแกนฟรีครบ 5 ครั้งวันนี้แล้ว — ปลดล็อก Pro เพื่อสแกนไม่จำกัด");
        m.put("Export failed: %s", "ส่งออกไม่สำเร็จ: %s");
        EN_TO_TH = Collections.unmodifiableMap(m);
    }

    private AppLang() {}

    public static String get(Context ctx) {
        if (cachedLang != null) return cachedLang;
        if (ctx != null) {
            String saved = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANG, null);
            if (EN.equals(saved) || TH.equals(saved)) {
                cachedLang = saved;
                return cachedLang;
            }
        }
        String sys = Locale.getDefault().getLanguage();
        cachedLang = "th".equalsIgnoreCase(sys) ? TH : EN;
        return cachedLang;
    }

    public static boolean isThai(Context ctx) { return TH.equals(get(ctx)); }

    public static void toggle(Context ctx) {
        String next = isThai(ctx) ? EN : TH;
        cachedLang = next;
        if (ctx != null) {
            ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putString(KEY_LANG, next).apply();
        }
    }

    public static String t(Context ctx, String en) {
        if (en == null) return "";
        if (!isThai(ctx)) return en;
        String mapped = EN_TO_TH.get(en);
        return mapped != null ? mapped : en;
    }

    public static String tf(Context ctx, String enFmt, Object... args) {
        return String.format(isThai(ctx) ? Locale.forLanguageTag("th-TH") : Locale.US, t(ctx, enFmt), args);
    }
}
