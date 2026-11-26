package mx.com.bienestarpos.model;

/** Preferencias persistidas del negocio y de presentación/operación del POS. */
public record AppSettings(BusinessInfo business, SalesPreferences sales, TicketPreferences ticket,
                          InventoryPreferences inventory) {
    public static AppSettings defaults() {
        return new AppSettings(new BusinessInfo("BIENESTARPOS", "", "", "", "", "", "¡Gracias por tu compra!", ""),
                new SalesPreferences(true, true), new TicketPreferences(true, true, true, true, true, "80mm"),
                new InventoryPreferences(true));
    }

    public record BusinessInfo(String name, String owner, String address, String phone, String email,
                               String taxId, String ticketMessage, String logoPath) { }
    public record SalesPreferences(boolean confirmBeforeSale, boolean confirmBeforeCancel) { }
    public record TicketPreferences(boolean showCashier, boolean showDateTime, boolean showFolio,
                                    boolean showProductDetails, boolean showDiscounts, String paperFormat) { }
    public record InventoryPreferences(boolean lowStockAlerts) { }
}
