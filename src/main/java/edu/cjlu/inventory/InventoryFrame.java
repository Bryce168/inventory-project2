package edu.cjlu.inventory;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;

/** View and controller; validation and persistence remain in the service and DAO. */
public final class InventoryFrame extends JFrame {
    private final InventoryService service;
    private final DefaultTableModel itemsModel = model("SKU", "Name", "Type", "Quantity", "Reorder at", "Expiry");
    private final DefaultTableModel alertsModel = model("Alert", "SKU", "Name", "Quantity", "Expiry");
    private final DefaultTableModel historyModel = model("Time", "SKU", "Change", "Reason");
    private final JTable itemsTable = table(itemsModel);
    private final JTable alertsTable = table(alertsModel);
    private final JTable historyTable = table(historyModel);
    private final JTextField search = new JTextField(18);
    private final JLabel status = new JLabel("Ready");

    public InventoryFrame(InventoryService service) {
        super("Inventory Management System");
        this.service = service;
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(900, 560));
        setSize(1050, 650);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(12, 12));
        getRootPane().setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JLabel heading = new JLabel("Inventory Management System");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 21f));
        add(heading, BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Inventory", inventoryPanel());
        tabs.addTab("Alerts", alertsPanel());
        tabs.addTab("Movement history", historyPanel());
        add(tabs, BorderLayout.CENTER);
        status.setBorder(BorderFactory.createEmptyBorder(4, 2, 0, 0));
        add(status, BorderLayout.SOUTH);
        refreshAll();
    }

    private static DefaultTableModel model(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
    }
    private static JTable table(DefaultTableModel model) {
        JTable t = new JTable(model);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setRowHeight(25);
        t.setAutoCreateRowSorter(true);
        t.setFillsViewportHeight(true);
        return t;
    }
    private static JButton button(String label, Runnable action) {
        JButton b = new JButton(label);
        b.addActionListener(e -> action.run());
        return b;
    }
    private JPanel inventoryPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Search SKU or name")); top.add(search);
        top.add(button("Search", this::refreshItems));
        top.add(button("Show all", () -> { search.setText(""); refreshItems(); }));
        search.addActionListener(e -> refreshItems());
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(itemsTable), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(button("Add item", this::addItem));
        actions.add(button("Edit details", this::editItem));
        actions.add(button("Receive stock", () -> changeStock(true)));
        actions.add(button("Issue stock", () -> changeStock(false)));
        actions.add(button("Archive zero stock", this::archiveItem));
        actions.add(button("Refresh", this::refreshAll));
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }
    private JPanel alertsPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Shows low stock and perishable items expiring within 30 days."));
        top.add(button("Refresh alerts", this::refreshAlerts));
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(alertsTable), BorderLayout.CENTER);
        return panel;
    }
    private JPanel historyPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Most recent movements first. Select a row in Inventory to enable the item filter."));
        top.add(selectedItemHistoryButton(itemsTable, this::refreshHistory));
        top.add(button("All movements", () -> refreshHistory(null)));
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(historyTable), BorderLayout.CENTER);
        return panel;
    }
    static JButton selectedItemHistoryButton(JTable items, Consumer<String> showHistory) {
        JButton history = button("Selected item", () -> showHistory.accept(selectedSku(items)));
        history.setEnabled(items.getSelectedRow() >= 0);
        items.getSelectionModel().addListSelectionListener(event ->
            history.setEnabled(items.getSelectedRow() >= 0));
        return history;
    }
    private static String selectedSku(JTable items) {
        int row = items.getSelectedRow();
        return row < 0 ? null : items.getModel().getValueAt(items.convertRowIndexToModel(row), 0).toString();
    }
    private String requiredSku() {
        String sku = selectedSku(itemsTable);
        if (sku == null) throw new IllegalArgumentException("Select an item in the Inventory table first.");
        return sku;
    }
    private void runAction(Runnable action) {
        try {
            action.run();
            refreshAll();
            status.setText("Saved successfully.");
        } catch (CancellationException ex) {
            status.setText("Action cancelled; no changes saved.");
        } catch (IllegalArgumentException | StorageException ex) {
            status.setText(ex.getMessage());
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Unable to complete action", JOptionPane.WARNING_MESSAGE);
        }
    }
    private static int number(String text, String field) {
        try { return Integer.parseInt(text.trim()); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException(field + " must be a whole number."); }
    }
    private static LocalDate date(String text) {
        try { return LocalDate.parse(text.trim()); }
        catch (DateTimeParseException ex) { throw new IllegalArgumentException("Expiry must be a valid date in YYYY-MM-DD format."); }
    }
    private void addItem() {
        JComboBox<String> kind = new JComboBox<>(new String[]{"standard", "perishable"});
        JTextField sku = new JTextField(), name = new JTextField(), quantity = new JTextField("0"), reorder = new JTextField("0"), expiry = new JTextField();
        Object[] fields = {"Type", kind, "SKU", sku, "Name", name, "Opening quantity", quantity,
            "Reorder level", reorder, "Expiry date YYYY-MM-DD (perishable only)", expiry};
        if (JOptionPane.showConfirmDialog(this, fields, "Add item", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        runAction(() -> service.add((String) kind.getSelectedItem(), sku.getText(), name.getText(), number(quantity.getText(), "Quantity"),
            number(reorder.getText(), "Reorder level"), expiry.getText().isBlank() ? null : date(expiry.getText())));
    }
    private void editItem() {
        runAction(() -> {
            Item old = service.find(requiredSku());
            JTextField name = new JTextField(old.name()), reorder = new JTextField(String.valueOf(old.reorderLevel()));
            Object[] fields = {"Name", name, "Reorder level", reorder};
            if (JOptionPane.showConfirmDialog(this, fields, "Edit " + old.sku(), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION)
                throw new CancellationException();
            service.edit(old.sku(), name.getText(), number(reorder.getText(), "Reorder level"));
        });
    }
    private void changeStock(boolean receive) {
        runAction(() -> {
            String sku = requiredSku();
            JTextField amount = new JTextField(), reason = new JTextField();
            Object[] fields = {"Amount", amount, "Reason", reason};
            String title = (receive ? "Receive" : "Issue") + " stock for " + sku;
            if (JOptionPane.showConfirmDialog(this, fields, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION)
                throw new CancellationException();
            int value = number(amount.getText(), "Amount");
            if (receive) service.receive(sku, value, reason.getText());
            else service.issue(sku, value, reason.getText());
        });
    }
    private void archiveItem() {
        runAction(() -> {
            String sku = requiredSku();
            int answer = JOptionPane.showConfirmDialog(this, "Archive " + sku + "? Its movement history will remain available.",
                "Confirm archive", JOptionPane.YES_NO_OPTION);
            if (answer != JOptionPane.YES_OPTION) throw new CancellationException();
            service.archive(sku);
        });
    }
    private void refreshAll() {
        try { refreshItems(); refreshAlerts(); refreshHistory(null); }
        catch (StorageException ex) { status.setText(ex.getMessage()); JOptionPane.showMessageDialog(this, ex.getMessage(), "Database error", JOptionPane.ERROR_MESSAGE); }
    }
    private void refreshItems() {
        List<Item> items = search.getText().isBlank() ? service.items() : service.search(search.getText());
        itemsModel.setRowCount(0);
        for (Item item : items) itemsModel.addRow(new Object[]{item.sku(), item.name(), item.kind(), item.quantity(),
            item.reorderLevel(), item.expiry() == null ? "" : item.expiry()});
        status.setText(items.size() + " item(s) shown.");
    }
    private void refreshAlerts() {
        alertsModel.setRowCount(0);
        for (Item item : service.lowStock()) alertsModel.addRow(new Object[]{"Low stock", item.sku(), item.name(), item.quantity(), item.expiry()});
        for (Item item : service.expiring(30)) alertsModel.addRow(new Object[]{"Expiring within 30 days", item.sku(), item.name(), item.quantity(), item.expiry()});
    }
    private void refreshHistory(String sku) {
        historyModel.setRowCount(0);
        for (StockMovement m : service.history(sku)) historyModel.addRow(new Object[]{m.time(), m.sku(), m.change(), m.reason()});
    }
}
