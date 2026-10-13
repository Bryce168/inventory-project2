package edu.cjlu.inventory;
import java.time.LocalDate;
/** One construction boundary, shared by user commands and database hydration. */
public final class ItemFactory {
    private ItemFactory() {}
    public static Item create(String kind, String sku, String name, int quantity, int reorder,
                              LocalDate expiry, int version) {
        if ("perishable".equals(kind)) return new PerishableItem(sku, name, quantity, reorder, expiry, version);
        if ("standard".equals(kind)) {
            if (expiry != null) throw new IllegalArgumentException("Standard items do not have expiry dates.");
            return new StandardItem(sku, name, quantity, reorder, version);
        }
        throw new IllegalArgumentException("Unknown item type: " + kind);
    }
}
