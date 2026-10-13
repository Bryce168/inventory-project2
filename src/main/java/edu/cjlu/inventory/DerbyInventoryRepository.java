package edu.cjlu.inventory;

import java.sql.*;
import java.time.*;
import java.util.*;

/** JDBC DAO; no network server and no SQL outside this class. */
public final class DerbyInventoryRepository implements InventoryRepository {
    private final String url;
    public DerbyInventoryRepository(String url) {
        if (url == null || !url.startsWith("jdbc:derby:") || url.startsWith("jdbc:derby://"))
            throw new IllegalArgumentException("An embedded Derby URL is required.");
        this.url = url;
        transaction(c -> {
            try (ResultSet tables = c.getMetaData().getTables(null, "APP", "ITEMS", new String[]{"TABLE"})) {
                if (!tables.next()) {
                    try (Statement s = c.createStatement()) {
                        s.executeUpdate("""
                            CREATE TABLE items (
                              sku VARCHAR(24) PRIMARY KEY,
                              item_name VARCHAR(120) NOT NULL,
                              kind VARCHAR(12) NOT NULL CHECK (kind IN ('standard','perishable')),
                              quantity INT NOT NULL CHECK (quantity >= 0),
                              reorder_level INT NOT NULL CHECK (reorder_level >= 0),
                              expiry_date DATE,
                              version INT NOT NULL DEFAULT 0 CHECK (version >= 0),
                              archived SMALLINT NOT NULL DEFAULT 0 CHECK (archived IN (0,1)),
                              CONSTRAINT expiry_kind CHECK ((kind='standard' AND expiry_date IS NULL)
                                OR (kind='perishable' AND expiry_date IS NOT NULL))
                            )""");
                        s.executeUpdate("""
                            CREATE TABLE movements (
                              movement_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                              occurred_at TIMESTAMP NOT NULL,
                              sku VARCHAR(24) NOT NULL REFERENCES items(sku),
                              quantity_change INT NOT NULL,
                              reason VARCHAR(240) NOT NULL
                            )""");
                        s.executeUpdate("CREATE INDEX movement_sku_idx ON movements(sku)");
                    }
                }
            }
            return null;
        });
    }
    @FunctionalInterface private interface Work<T> { T apply(Connection c) throws SQLException; }
    private <T> T transaction(Work<T> work) {
        try (Connection c = DriverManager.getConnection(url)) {
            c.setAutoCommit(false);
            try {
                T result = work.apply(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            }
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) throw new IllegalArgumentException("SKU already exists (including archived items).", e);
            throw new StorageException("Could not read or save inventory. Check the data folder and retry.", e);
        }
    }
    private Item item(ResultSet r) throws SQLException {
        java.sql.Date expiry = r.getDate("expiry_date");
        return ItemFactory.create(r.getString("kind"), r.getString("sku"), r.getString("item_name"),
            r.getInt("quantity"), r.getInt("reorder_level"), expiry == null ? null : expiry.toLocalDate(), r.getInt("version"));
    }
    private List<Item> query(String sql, Object... values) {
        return transaction(c -> {
            List<Item> result = new ArrayList<>();
            try (PreparedStatement s = c.prepareStatement(sql)) {
                for (int i = 0; i < values.length; i++) s.setObject(i + 1, values[i]);
                try (ResultSet r = s.executeQuery()) { while (r.next()) result.add(item(r)); }
            }
            return List.copyOf(result);
        });
    }
    @Override public List<Item> list() { return query("SELECT * FROM items WHERE archived=0 ORDER BY sku"); }
    @Override public Optional<Item> find(String sku) {
        return query("SELECT * FROM items WHERE sku=? AND archived=0", sku.toUpperCase(Locale.ROOT)).stream().findFirst();
    }
    @Override public List<Item> search(String term) {
        // Escape LIKE metacharacters so a user searching for '_' sees a literal underscore.
        String q = "%" + term.toUpperCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return query("SELECT * FROM items WHERE archived=0 AND (UPPER(sku) LIKE ? ESCAPE '!' OR UPPER(item_name) LIKE ? ESCAPE '!') ORDER BY sku", q, q);
    }
    @Override public List<Item> lowStock() { return query("SELECT * FROM items WHERE archived=0 AND quantity<=reorder_level ORDER BY sku"); }
    @Override public List<Item> expiring(LocalDate through) {
        return query("SELECT * FROM items WHERE archived=0 AND kind='perishable' AND expiry_date<=? ORDER BY expiry_date,sku", java.sql.Date.valueOf(through));
    }
    @Override public List<StockMovement> history(String sku) {
        return transaction(c -> {
            String sql = "SELECT * FROM movements" + (sku == null || sku.isBlank() ? "" : " WHERE sku=?") + " ORDER BY movement_id DESC";
            List<StockMovement> result = new ArrayList<>();
            try (PreparedStatement s = c.prepareStatement(sql)) {
                if (sku != null && !sku.isBlank()) s.setString(1, sku.toUpperCase(Locale.ROOT));
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) result.add(new StockMovement(r.getLong("movement_id"), r.getTimestamp("occurred_at").toLocalDateTime(),
                        r.getString("sku"), r.getInt("quantity_change"), r.getString("reason")));
                }
            }
            return List.copyOf(result);
        });
    }
    private void insertMovement(Connection c, StockMovement m) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("INSERT INTO movements (occurred_at,sku,quantity_change,reason) VALUES (?,?,?,?)")) {
            s.setTimestamp(1, Timestamp.valueOf(m.time())); s.setString(2, m.sku());
            s.setInt(3, m.change()); s.setString(4, m.reason()); s.executeUpdate();
        }
    }
    @Override public void insert(Item item) {
        transaction(c -> {
            try (PreparedStatement s = c.prepareStatement("INSERT INTO items (sku,item_name,kind,quantity,reorder_level,expiry_date) VALUES (?,?,?,?,?,?)")) {
                s.setString(1, item.sku()); s.setString(2, item.name()); s.setString(3, item.kind());
                s.setInt(4, item.quantity()); s.setInt(5, item.reorderLevel());
                if (item.expiry() == null) s.setNull(6, Types.DATE); else s.setDate(6, java.sql.Date.valueOf(item.expiry()));
                s.executeUpdate();
            }
            insertMovement(c, new StockMovement(0, LocalDateTime.now(), item.sku(), item.quantity(), "Opening balance"));
            return null;
        });
    }
    private void requireOne(int changed) {
        if (changed != 1) throw new IllegalArgumentException("Item changed since it was loaded. Refresh and try again.");
    }
    @Override public void updateDetails(Item updated, int expectedVersion) {
        transaction(c -> {
            try (PreparedStatement s = c.prepareStatement("UPDATE items SET item_name=?,reorder_level=?,version=version+1 WHERE sku=? AND version=? AND archived=0")) {
                s.setString(1, updated.name()); s.setInt(2, updated.reorderLevel());
                s.setString(3, updated.sku()); s.setInt(4, expectedVersion); requireOne(s.executeUpdate());
            }
            return null;
        });
    }
    @Override public void move(Item previous, int nextQuantity, StockMovement movement) {
        transaction(c -> {
            try (PreparedStatement s = c.prepareStatement("UPDATE items SET quantity=?,version=version+1 WHERE sku=? AND version=? AND archived=0")) {
                s.setInt(1, nextQuantity); s.setString(2, previous.sku()); s.setInt(3, previous.version()); requireOne(s.executeUpdate());
            }
            insertMovement(c, movement); // If this fails, the quantity UPDATE is rolled back as well.
            return null;
        });
    }
    @Override public void archive(Item item) {
        transaction(c -> {
            try (PreparedStatement s = c.prepareStatement("UPDATE items SET archived=1,version=version+1 WHERE sku=? AND version=? AND quantity=0 AND archived=0")) {
                s.setString(1, item.sku()); s.setInt(2, item.version()); requireOne(s.executeUpdate());
            }
            return null;
        });
    }
}
