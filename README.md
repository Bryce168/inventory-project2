# Inventory Management System — Project 2

This project extends the Project 1 inventory system with a Java Swing interface and an Apache Derby Embedded database. It uses Java 17+, Maven, JDBC, and JUnit 4.

## Build and run

From this folder:

```sh
mvn clean test package
mvn exec:java
```

Alternatively, after packaging, launch the shaded JAR with `java -jar target/inventory-gui-2.0.0.jar`. A graphical desktop is required. Maven downloads dependencies on the first build; no database server or manual schema setup is needed.

The database is created on first launch in `~/.cjlu-inventory-project2/inventory-db`. Data from the Project 1 TSV file is not imported automatically; Project 2 uses a separate database so the original data remains intact.

## Workflow

- **Inventory:** search, add standard or perishable items, edit name and reorder level, receive and issue stock, or archive an item once its quantity reaches zero.
- **Alerts:** view low stock and items with expiry dates within the next 30 days (including already expired items).
- **Movement history:** review all transactions or select an item in Inventory and choose **Selected item**.
- Invalid input is rejected with a message; cancelling a form leaves data unchanged. The database commits a stock quantity change and its movement history together.

## Structure

- `Main` starts the GUI and creates the embedded database on first run.
- `InventoryFrame` handles Swing input and display only.
- `InventoryService` validates stock rules and coordinates commands.
- `InventoryRepository` is the DAO interface; `DerbyInventoryRepository` owns SQL and transactions.
- `ItemFactory`, `Item`, `StandardItem`, and `PerishableItem` model the two product types.
- `InventoryServiceTest` covers database reads/writes and business rules using isolated Derby databases.

## Submission notes

The Git history in this folder records the actual AI-assisted work. Complete your own identity, contribution details, any required student-authored reflection, and demonstration video before submission. For pair work, add the genuine GitHub repository link and both students' actual contributions. Package the project folder with its `.git` directory, report, and video in one ZIP named with the Canvas group ID and student ID(s).
