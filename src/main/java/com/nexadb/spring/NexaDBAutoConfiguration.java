package com.nexadb.spring;

import com.nexadb.client.NexaClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import jakarta.annotation.PreDestroy;

/**
 * Spring Boot Auto-configuration for NexaDB.
 *
 * <p>Automatically creates and configures a NexaClient bean when the NexaDB client
 * library is on the classpath and no custom NexaClient bean is defined.
 *
 * <p>Configuration is provided through {@link NexaDBProperties} which can be set
 * in application.properties or application.yml.
 */
@AutoConfiguration
@ConditionalOnClass(NexaClient.class)
@EnableConfigurationProperties(NexaDBProperties.class)
public class NexaDBAutoConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(NexaDBAutoConfiguration.class);

    private NexaClient nexaClient;

    /**
     * Create and configure NexaClient bean.
     *
     * @param properties Configuration properties
     * @return Configured and connected NexaClient instance
     */
    @Bean
    @ConditionalOnMissingBean
    public NexaClient nexaClient(NexaDBProperties properties) {
        logger.info("Initializing NexaDB client: {}:{}", properties.getHost(), properties.getPort());

        nexaClient = new NexaClient.Builder()
            .host(properties.getHost())
            .port(properties.getPort())
            .username(properties.getUsername())
            .password(properties.getPassword())
            .timeout(properties.getTimeout())
            .maxRetries(properties.getMaxRetries())
            .build();

        try {
            nexaClient.connect();
            logger.info("Successfully connected to NexaDB at {}:{}", properties.getHost(), properties.getPort());
        } catch (Exception e) {
            logger.error("Failed to connect to NexaDB at {}:{}", properties.getHost(), properties.getPort(), e);
            throw new RuntimeException("Failed to initialize NexaDB connection", e);
        }

        return nexaClient;
    }

    /**
     * Cleanup: Disconnect from NexaDB when application shuts down.
     */
    @PreDestroy
    public void cleanup() {
        if (nexaClient != null && nexaClient.isConnected()) {
            logger.info("Disconnecting from NexaDB");
            nexaClient.disconnect();
        }
    }
}
