package com.minibank.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "minibank.kafka")
public class KafkaProperties {
    private String bootstrapServers = "localhost:9092";
    private String transactionTopic = "transaction-events";
    private String dlqTopic = "transaction-events-dlq";

    public String getBootstrapServers() { return bootstrapServers; }
    public void setBootstrapServers(String value) { bootstrapServers = value; }
    public String getTransactionTopic() { return transactionTopic; }
    public void setTransactionTopic(String value) { transactionTopic = value; }
    public String getDlqTopic() { return dlqTopic; }
    public void setDlqTopic(String value) { dlqTopic = value; }
}
