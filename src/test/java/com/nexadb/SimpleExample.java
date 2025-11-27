package com.nexadb;

import com.nexadb.client.NexaClient;

import java.util.List;
import java.util.Map;

/**
 * Simple example demonstrating NexaDB Java Client usage.
 */
public class SimpleExample {

    public static void main(String[] args) {
        System.out.println("=".repeat(70));
        System.out.println("NexaDB Java Client - Example Usage");
        System.out.println("=".repeat(70));

        // Create client using try-with-resources for automatic cleanup
        try (NexaClient client = new NexaClient("localhost", 6970, "root", "nexadb123")) {
            // Connect to server
            client.connect();
            System.out.println("\n✅ Connected to NexaDB!");

            // Ping server
            Map<String, Object> pong = client.ping();
            System.out.println("✅ Server responded: " + pong);

            // Create a document
            Map<String, Object> user = Map.of(
                "name", "Alice",
                "email", "alice@example.com",
                "age", 28
            );
            Map<String, Object> createResult = client.create("test_users", user);
            String docId = (String) createResult.get("document_id");
            System.out.println("\n✅ Created document: " + docId);

            // Query documents
            List<Map<String, Object>> users = client.query("test_users");
            System.out.println("✅ Found " + users.size() + " users");

            // Get document by ID
            Map<String, Object> retrieved = client.get("test_users", docId);
            System.out.println("✅ Retrieved user: " + retrieved.get("name"));

            // Update document
            client.update("test_users", docId, Map.of("age", 29));
            System.out.println("✅ Updated user age");

            // Count documents
            long count = client.count("test_users");
            System.out.println("✅ Total users: " + count);

            // Delete document
            client.delete("test_users", docId);
            System.out.println("✅ Deleted document");

            // Show stats
            Map<String, Long> stats = client.getStats();
            System.out.println("\n📊 Client Statistics:");
            stats.forEach((key, value) ->
                System.out.println("   " + key + ": " + value)
            );

        } catch (Exception e) {
            System.err.println("\n❌ Error: " + e.getMessage());
            e.printStackTrace();
        }

        System.out.println("\n" + "=".repeat(70));
    }
}
