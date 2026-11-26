package mx.com.bienestarpos.model;

public record TicketConfiguration(String businessName, String address, String phone, String email, String taxId,
                                  String ticketMessage, String logoPath, boolean showCashier,
                                  boolean showDateTime, boolean showFolio, boolean showProductDetails,
                                  boolean showDiscounts, String paperFormat) { }
