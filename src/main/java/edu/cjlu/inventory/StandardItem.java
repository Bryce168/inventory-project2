package edu.cjlu.inventory;
public final class StandardItem extends Item {
    public StandardItem(String sku, String name, int quantity, int reorderLevel, int version) {
        super(sku, name, quantity, reorderLevel, version);
    }
    @Override public String kind() { return "standard"; }
}
