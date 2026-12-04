package com.example.inventory;

import com.example.inventory.models.Item;
import com.example.inventory.services.InventoryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class InventoryServiceTest {
    private Connection connection;
    private InventoryService service;

    @BeforeEach
    void setup() throws Exception {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE vendors(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,contact_info TEXT)");
            statement.execute("CREATE TABLE items(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,quantity INTEGER NOT NULL CHECK(quantity>=0),vendor_id INTEGER)");
            statement.execute("CREATE TABLE stock_entries(id INTEGER PRIMARY KEY AUTOINCREMENT,item_id INTEGER,quantity INTEGER,type TEXT)");
        }
        service = new InventoryService(connection);
    }

    @AfterEach
    void close() throws Exception {
        service.close();
    }

    @Test
    void addRead() throws Exception {
        Item item = new Item(0, "Keyboard", 10, 0);
        service.addItem(item);
        assertTrue(item.getId() > 0);
        assertEquals("Keyboard", service.getItemById(item.getId()).getName());
    }

    @Test
    void stockFlow() throws Exception {
        Item item = new Item(0, "Mouse", 10, 0);
        service.addItem(item);
        service.adjustStock(item.getId(), 5, "IN");
        assertEquals(15, service.getItemById(item.getId()).getQuantity());
        service.adjustStock(item.getId(), 4, "OUT");
        assertEquals(11, service.getItemById(item.getId()).getQuantity());
    }

    @Test
    void preventsNegativeStock() throws Exception {
        Item item = new Item(0, "Monitor", 2, 0);
        service.addItem(item);
        assertThrows(IllegalArgumentException.class,
                () -> service.adjustStock(item.getId(), 3, "OUT"));
        assertEquals(2, service.getItemById(item.getId()).getQuantity());
    }

    @Test
    void rejectsNullStockMovementTypeWithoutChangingStock() throws Exception {
        Item item = new Item(0, "Mouse", 10, 0);
        service.addItem(item);

        assertThrows(IllegalArgumentException.class,
                () -> service.adjustStock(item.getId(), 2, null));

        assertEquals(10, service.getItemById(item.getId()).getQuantity());
        assertEquals(0, countStockEntries());
    }

    @Test
    void rejectsStockQuantityOverflowWithoutChangingStock() throws Exception {
        Item item = new Item(0, "Bulk item", Integer.MAX_VALUE - 1, 0);
        service.addItem(item);

        assertThrows(IllegalArgumentException.class,
                () -> service.adjustStock(item.getId(), 2, "IN"));

        assertEquals(Integer.MAX_VALUE - 1, service.getItemById(item.getId()).getQuantity());
        assertEquals(0, countStockEntries());
    }

    @Test
    void rejectsNegativeLowStockThreshold() {
        assertThrows(IllegalArgumentException.class, () -> service.getLowStockItems(-1));
    }

    @Test
    void lowStock() throws Exception {
        service.addItem(new Item(0, "Cable", 5, 0));
        service.addItem(new Item(0, "Dock", 8, 0));
        assertEquals(1, service.getLowStockItems(5).size());
    }

    private int countStockEntries() throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM stock_entries")) {
            assertTrue(result.next());
            return result.getInt(1);
        }
    }
}
