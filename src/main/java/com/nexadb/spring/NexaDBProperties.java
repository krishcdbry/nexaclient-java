package com.nexadb.spring;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for NexaDB.
 *
 * <p>Configure in application.properties or application.yml:
 * <pre>
 * nexadb.host=localhost
 * nexadb.port=6970
 * nexadb.username=root
 * nexadb.password=nexadb123
 * nexadb.timeout=30000
 * nexadb.max-retries=3
 * </pre>
 */
@ConfigurationProperties(prefix = "nexadb")
public class NexaDBProperties {

    /**
     * NexaDB server host.
     */
    private String host = "localhost";

    /**
     * NexaDB server port.
     */
    private int port = 6970;

    /**
     * Username for authentication.
     */
    private String username = "root";

    /**
     * Password for authentication.
     */
    private String password = "nexadb123";

    /**
     * Socket timeout in milliseconds.
     */
    private int timeout = 30000;

    /**
     * Maximum reconnection attempts.
     */
    private int maxRetries = 3;

    // Getters and Setters

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getTimeout() {
        return timeout;
    }

    public void setTimeout(int timeout) {
        this.timeout = timeout;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }
}
