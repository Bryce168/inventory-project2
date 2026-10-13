package edu.cjlu.inventory;

import javax.swing.*;
import java.awt.*;
import java.nio.file.*;

/** Entry point; the database is created automatically on first launch. */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("A graphical desktop is required to run the inventory application.");
            return;
        }
        SwingUtilities.invokeLater(() -> {
            try {
                Path directory = Path.of(System.getProperty("user.home"), ".cjlu-inventory-project2");
                Files.createDirectories(directory);
                String url = "jdbc:derby:" + directory.resolve("inventory-db").toAbsolutePath() + ";create=true";
                InventoryService service = new InventoryService(new DerbyInventoryRepository(url));
                new InventoryFrame(service).setVisible(true);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(null, ex.getMessage(), "Startup error", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
