package edu.cjlu.inventory;
import java.time.LocalDate;
public final class PerishableItem extends Item {
    private final LocalDate expiry;
    public PerishableItem(String sku, String name, int quantity, int reorderLevel, LocalDate expiry, int version) {
        super(sku, name, quantity, reorderLevel, version);
        if (expiry == null) throw new IllegalArgumentException("Expiry date is required for perishable items.");
        this.expiry = expiry;
    }
    @Override public String kind() { return "perishable"; }
    @Override public LocalDate expiry() { return expiry; }
}
