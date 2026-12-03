package edu.cjlu.inventory;

import org.junit.Test;

import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class InventoryFrameTest {
    @Test
    public void selectedHistoryIsUnavailableWithoutAnItem() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTable items = sampleItems();
            List<String> requested = new ArrayList<>();
            JButton history = InventoryFrame.selectedItemHistoryButton(items, requested::add);

            assertFalse(history.isEnabled());
            history.doClick(0);
            assertTrue(requested.isEmpty());

            items.setRowSelectionInterval(0, 0);
            assertTrue(history.isEnabled());
            items.clearSelection();
            assertFalse(history.isEnabled());
            history.doClick(0);
            assertTrue(requested.isEmpty());
        });
    }

    @Test
    public void selectedHistoryUsesTheSkuOfTheSortedRow() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTable items = sampleItems();
            items.setAutoCreateRowSorter(true);
            items.getRowSorter().toggleSortOrder(0);
            List<String> requested = new ArrayList<>();
            JButton history = InventoryFrame.selectedItemHistoryButton(items, requested::add);

            items.setRowSelectionInterval(0, 0);
            history.doClick(0);

            assertEquals(List.of("A-01"), requested);
        });
    }

    private static JTable sampleItems() {
        return new JTable(new Object[][] { {"B-02"}, {"A-01"} }, new Object[] {"SKU"});
    }
}
