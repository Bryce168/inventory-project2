package edu.cjlu.inventory;

import java.time.LocalDate;
import java.util.Locale;

/** Immutable values prevent callers from bypassing the service and database. */
public abstract class Item {
    private final String sku, name;
    private final int quantity, reorderLevel, version;
    protected Item(String sku, String name, int quantity, int reorderLevel, int version) {
        if (sku == null || !sku.matches("[A-Za-z0-9_-]{1,24}"))
            throw new IllegalArgumentException("SKU must be 1-24 letters, digits, _ or -.");
        if (name == null || name.isBlank() || name.trim().length() > 120)
            throw new IllegalArgumentException("Name must contain 1-120 characters.");
        if (quantity < 0 || reorderLevel < 0 || version < 0)
            throw new IllegalArgumentException("Quantity and reorder level cannot be negative.");
        this.sku = sku.toUpperCase(Locale.ROOT); this.name = name.trim();
        this.quantity = quantity; this.reorderLevel = reorderLevel; this.version = version;
    }
    public final String sku() { return sku; }
    public final String name() { return name; }
    public final int quantity() { return quantity; }
    public final int reorderLevel() { return reorderLevel; }
    public final int version() { return version; }
    public final boolean lowStock() { return quantity <= reorderLevel; }
    public abstract String kind();
    public LocalDate expiry() { return null; }
}
