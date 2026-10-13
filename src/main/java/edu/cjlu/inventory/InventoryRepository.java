package edu.cjlu.inventory;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
/** DAO boundary. Every command is committed atomically by the implementation. */
public interface InventoryRepository {
    List<Item> list();
    Optional<Item> find(String sku);
    List<Item> search(String term);
    List<Item> lowStock();
    List<Item> expiring(LocalDate through);
    List<StockMovement> history(String sku);
    void insert(Item item);
    void updateDetails(Item updated, int expectedVersion);
    void move(Item previous, int nextQuantity, StockMovement movement);
    void archive(Item item);
}
