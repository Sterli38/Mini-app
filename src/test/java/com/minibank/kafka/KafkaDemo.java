package com.minibank.kafka;

import com.minibank.config.KafkaProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;

public class KafkaDemo {
    public static void main(String[] args) throws Exception {
        KafkaProperties config = new KafkaProperties();
        config.setBootstrapServers(System.getenv().getOrDefault("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092"));
        if (!"true".equals(System.getenv("DEMO_STANDARD_TOPICS"))) {
            String prefix = "demo-" + UUID.randomUUID() + "-";
            config.setTransactionTopic(prefix + config.getTransactionTopic());
            config.setDlqTopic(prefix + config.getDlqTopic());
        }
        new KafkaTopicInitializer(config).run(null);
        ObjectMapper mapper = new ObjectMapper();
        TransactionEvent first = TransactionEvent.create(1L, 2L, BigDecimal.TEN);
        TransactionEvent next = TransactionEvent.create(1L, 2L, BigDecimal.ONE);
        String broken = "broken-" + UUID.randomUUID();
        try (TransactionProducer producer = new TransactionProducer(config, mapper);
             TransactionConsumer consumer = new TransactionConsumer(config, mapper, producer);
             KafkaConsumer<String, String> reader = new KafkaConsumer<>(Map.of(
                     "bootstrap.servers", config.getBootstrapServers(),
                     "group.id", "check-" + UUID.randomUUID(),
                     "enable.auto.commit", false, "auto.offset.reset", "earliest"
             ), new StringDeserializer(), new StringDeserializer())) {
            reader.subscribe(List.of(config.getDlqTopic()));
            consumer.run(null);
            producer.send(first).get();
            producer.send(first).get();
            String key = first.eventId.toString();
            producer.sendRaw(config.getTransactionTopic(), key, broken).get();
            producer.sendRaw(config.getTransactionTopic(), key, mapper.writeValueAsString(next)).get();
            long until = System.nanoTime() + Duration.ofSeconds(40).toNanos();
            while (System.nanoTime() < until) {
                for (var message : reader.poll(Duration.ofMillis(500))) {
                    if (broken.equals(message.value())) {
                        System.out.println("DLQ проверена чтением: " + broken);
                        Thread.sleep(2000);
                        return;
                    }
                }
            }
            throw new AssertionError("Сообщение отсутствует в DLQ");
        }
    }
}
