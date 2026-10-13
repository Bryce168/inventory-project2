package edu.cjlu.inventory;
import java.time.LocalDateTime;
public record StockMovement(long id, LocalDateTime time, String sku, int change, String reason) {}
