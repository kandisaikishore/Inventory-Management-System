package com.example.inventory.services;

import com.example.inventory.dao.ItemDao;
import com.example.inventory.dao.VendorDao;
import com.example.inventory.models.Item;
import com.example.inventory.models.Vendor;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class InventoryService implements AutoCloseable {
    private final Connection connection;
    private final ItemDao itemDao;
    private final VendorDao vendorDao;

    public InventoryService(Connection connection) {
        this.connection = connection;
        this.itemDao = new ItemDao(connection);
        this.vendorDao = new VendorDao(connection);
    }

    public void addItem(Item item) throws SQLException { itemDao.addItem(item); }
    public void updateItem(Item item) throws SQLException { itemDao.updateItem(item); }
    public Item getItemById(int id) throws SQLException { return itemDao.getItem(id); }
    public List<Item> getAllItems() throws SQLException { return itemDao.getAllItems(); }
    public void removeItem(int id) throws SQLException { itemDao.deleteItem(id); }
    public void addVendor(Vendor vendor) throws SQLException { vendorDao.addVendor(vendor); }
    public void updateVendor(Vendor vendor) throws SQLException { vendorDao.updateVendor(vendor); }
    public List<Vendor> getAllVendors() throws SQLException { return vendorDao.getAllVendors(); }
    public void removeVendor(int id) throws SQLException { vendorDao.deleteVendor(id); }

    public void adjustStock(int id, int quantity, String type) throws SQLException {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        if (!"IN".equals(type) && !"OUT".equals(type)) {
            throw new IllegalArgumentException("Type must be IN or OUT");
        }

        connection.setAutoCommit(false);
        try {
            Item item = itemDao.getItem(id);
            if (item == null) {
                throw new IllegalArgumentException("Item not found");
            }

            int currentQuantity = item.getQuantity();
            final int updatedQuantity;
            if ("IN".equals(type)) {
                if (quantity > Integer.MAX_VALUE - currentQuantity) {
                    throw new IllegalArgumentException("Stock quantity exceeds the supported limit");
                }
                updatedQuantity = currentQuantity + quantity;
            } else {
                if (quantity > currentQuantity) {
                    throw new IllegalArgumentException("Insufficient stock");
                }
                updatedQuantity = currentQuantity - quantity;
            }

            item.setQuantity(updatedQuantity);
            itemDao.updateItem(item);

            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO stock_entries(item_id,quantity,type) VALUES(?,?,?)")) {
                statement.setInt(1, id);
                statement.setInt(2, quantity);
                statement.setString(3, type);
                statement.executeUpdate();
            }
            connection.commit();
        } catch (SQLException | RuntimeException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    public List<Item> getLowStockItems(int threshold) throws SQLException {
        if (threshold < 0) {
            throw new IllegalArgumentException("Threshold cannot be negative");
        }
        List<Item> lowStockItems = new ArrayList<>();
        for (Item item : getAllItems()) {
            if (item.getQuantity() <= threshold) {
                lowStockItems.add(item);
            }
        }
        return lowStockItems;
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
