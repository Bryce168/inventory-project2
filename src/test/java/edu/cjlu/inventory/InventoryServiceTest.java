package edu.cjlu.inventory;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.time.*;

import static org.junit.Assert.*;

/** Integration tests use a fresh embedded Derby database for each test. */
public class InventoryServiceTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    private InventoryService service() throws Exception {
        String url = "jdbc:derby:" + temp.newFolder("db-parent").toPath().resolve("inventory") + ";create=true";
        return new InventoryService(new DerbyInventoryRepository(url), Clock.fixed(Instant.parse("2026-10-13T08:00:00Z"), ZoneOffset.UTC));
    }

    @Test public void addPersistsAcrossRepositoryReopen() throws Exception {
        String url = "jdbc:derby:" + temp.newFolder("db-parent").toPath().resolve("inventory") + ";create=true";
        new InventoryService(new DerbyInventoryRepository(url)).add("standard", "a-1", "Cable", 5, 2, null);
        InventoryService reopened = new InventoryService(new DerbyInventoryRepository(url));
        assertEquals(5, reopened.find("A-1").quantity());
        assertEquals(1, reopened.history("A-1").size());
    }

    @Test public void duplicateSkuIsRejectedCaseInsensitively() throws Exception {
        InventoryService s = service();
        s.add("standard", "ab_1", "First", 0, 1, null);
        try { s.add("standard", "AB_1", "Second", 0, 1, null); fail("duplicate allowed"); }
        catch (IllegalArgumentException expected) { assertEquals(1, s.items().size()); }
    }

    @Test public void receiveAndIssuePersistWithHistory() throws Exception {
        InventoryService s = service();
        s.add("standard", "SKU1", "Cable", 2, 1, null);
        s.receive("SKU1", 5, "Delivery");
        s.issue("SKU1", 3, "Installed");
        assertEquals(4, s.find("SKU1").quantity());
        assertEquals(3, s.history("SKU1").size());
        assertEquals(-3, s.history("SKU1").get(0).change());
    }

    @Test public void excessIssueDoesNotChangeStockOrHistory() throws Exception {
        InventoryService s = service();
        s.add("standard", "SKU1", "Cable", 2, 1, null);
        try { s.issue("SKU1", 3, "Too many"); fail("negative stock allowed"); }
        catch (IllegalArgumentException expected) {
            assertEquals(2, s.find("SKU1").quantity());
            assertEquals(1, s.history("SKU1").size());
        }
    }

    @Test public void editAndSearchUseDatabase() throws Exception {
        InventoryService s = service();
        s.add("standard", "PART_1", "Blue Cable", 4, 1, null);
        s.edit("PART_1", "Green Cable", 5);
        assertEquals("Green Cable", s.find("PART_1").name());
        assertEquals(1, s.search("green").size());
        assertEquals(1, s.search("PART_1").size());
        assertEquals(1, s.lowStock().size());
    }

    @Test public void expiryAlertsIncludeOnlyMatchingPerishables() throws Exception {
        InventoryService s = service();
        s.add("perishable", "MILK", "Milk", 4, 2, LocalDate.of(2026, 10, 20));
        s.add("perishable", "JUICE", "Juice", 4, 2, LocalDate.of(2026, 12, 1));
        s.add("standard", "BOX", "Box", 4, 2, null);
        assertEquals(1, s.expiring(30).size());
        assertEquals("MILK", s.expiring(30).get(0).sku());
    }

    @Test public void archiveRequiresZeroStockAndKeepsHistory() throws Exception {
        InventoryService s = service();
        s.add("standard", "SKU1", "Cable", 2, 1, null);
        try { s.archive("SKU1"); fail("nonzero item archived"); }
        catch (IllegalArgumentException expected) { assertEquals(1, s.items().size()); }
        s.issue("SKU1", 2, "Used");
        s.archive("SKU1");
        assertTrue(s.items().isEmpty());
        assertEquals(2, s.history("SKU1").size());
    }

    @Test public void invalidAmountsAndNamesLeaveDatabaseUnchanged() throws Exception {
        InventoryService s = service();
        s.add("standard", "SKU1", "Cable", 2, 1, null);
        try { s.receive("SKU1", 0, "Delivery"); fail("zero amount allowed"); }
        catch (IllegalArgumentException expected) { /* expected */ }
        try { s.edit("SKU1", " ", 1); fail("blank name allowed"); }
        catch (IllegalArgumentException expected) { /* expected */ }
        assertEquals(2, s.find("SKU1").quantity());
        assertEquals("Cable", s.find("SKU1").name());
        assertEquals(1, s.history("SKU1").size());
    }
}
