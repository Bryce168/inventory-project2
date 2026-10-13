package edu.cjlu.inventory;

import java.time.*;
import java.util.*;

/** Stateless business layer: Derby is the source of truth on each command. */
public final class InventoryService {
    private final InventoryRepository repository;
    private final Clock clock;
    public InventoryService(InventoryRepository repository) { this(repository, Clock.systemDefaultZone()); }
    public InventoryService(InventoryRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository); this.clock = Objects.requireNonNull(clock);
    }
    public List<Item> items() { return repository.list(); }
    public Item find(String sku) {
        if (sku == null || sku.isBlank()) throw new IllegalArgumentException("Select an item first.");
        return repository.find(sku).orElseThrow(() -> new IllegalArgumentException("SKU not found: " + sku));
    }
    public List<Item> search(String term) { return repository.search(term == null ? "" : term.trim()); }
    public List<Item> lowStock() { return repository.lowStock(); }
    public List<Item> expiring(int days) {
        if (days < 0 || days > 3650) throw new IllegalArgumentException("Expiry window must be 0-3650 days.");
        return repository.expiring(LocalDate.now(clock).plusDays(days));
    }
    public List<StockMovement> history(String sku) { return repository.history(sku); }
    public void add(String kind, String sku, String name, int quantity, int reorder, LocalDate expiry) {
        repository.insert(ItemFactory.create(kind, sku, name, quantity, reorder, expiry, 0));
    }
    public void edit(String sku, String name, int reorder) {
        Item old = find(sku);
        Item next = ItemFactory.create(old.kind(), old.sku(), name, old.quantity(), reorder, old.expiry(), old.version());
        repository.updateDetails(next, old.version());
    }
    public void receive(String sku, int amount, String reason) { change(sku, amount, reason, true); }
    public void issue(String sku, int amount, String reason) { change(sku, amount, reason, false); }
    private void change(String sku, int amount, String reason, boolean receive) {
        if (amount <= 0) throw new IllegalArgumentException("Amount must be a positive whole number.");
        if (reason == null || reason.isBlank() || reason.trim().length() > 240)
            throw new IllegalArgumentException("Reason must contain 1-240 characters.");
        Item old = find(sku);
        long next = (long) old.quantity() + (receive ? amount : -(long) amount);
        if (next < 0) throw new IllegalArgumentException("Cannot issue more than the available stock (" + old.quantity() + ").");
        if (next > Integer.MAX_VALUE) throw new IllegalArgumentException("Resulting quantity is too large.");
        int delta = receive ? amount : -amount;
        repository.move(old, (int) next, new StockMovement(0, LocalDateTime.now(clock), old.sku(), delta, reason.trim()));
    }
    public void archive(String sku) {
        Item item = find(sku);
        if (item.quantity() != 0) throw new IllegalArgumentException("Only zero-stock items can be archived. Issue remaining stock first.");
        repository.archive(item);
    }
}
