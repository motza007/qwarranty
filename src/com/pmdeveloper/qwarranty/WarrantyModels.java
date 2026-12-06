package com.pmdeveloper.qwarranty;

/**
 * Data model for QWarranty tracked products, purchase dates, serial numbers & warranty durations.
 */
public final class WarrantyModels {
    public static final String CAT_TECH = "Mobile & Tech";
    public static final String CAT_APPLIANCE = "Appliances";
    public static final String CAT_AUTO = "Auto & Bike";
    public static final String CAT_OTHER = "Other";

    private WarrantyModels() {}

    public static class WarrantyItem {
        public String id;
        public String productName;
        public String storeName;
        public String category;
        public String serialNumber;
        public String purchaseDate; // yyyy-MM-dd
        public int warrantyMonths;
        public String expiryDate;   // yyyy-MM-dd
        public double priceAmount;
        public String imagePath;
        public long createdAt;

        public WarrantyItem() {}

        public WarrantyItem(String id, String productName, String storeName, String category,
                            String serialNumber, String purchaseDate, int warrantyMonths,
                            String expiryDate, double priceAmount, String imagePath, long createdAt) {
            this.id = id;
            this.productName = productName;
            this.storeName = storeName != null ? storeName : "";
            this.category = category != null ? category : CAT_TECH;
            this.serialNumber = serialNumber != null ? serialNumber : "";
            this.purchaseDate = purchaseDate;
            this.warrantyMonths = Math.max(1, warrantyMonths);
            this.expiryDate = expiryDate;
            this.priceAmount = Math.max(0.0, priceAmount);
            this.imagePath = imagePath != null ? imagePath : "";
            this.createdAt = createdAt;
        }
    }
}
