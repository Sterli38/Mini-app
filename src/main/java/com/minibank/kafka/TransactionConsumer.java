package com.minibank.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.config.KafkaProperties;
import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
@Order(2)
public class TransactionConsumer implements ApplicationRunner, AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(TransactionConsumer.class);
    private final Set<UUID> processed = new HashSet<>();
    private final KafkaProperties config;
    private final ObjectMapper mapper;
    private final TransactionProducer producer;
    private volatile boolean running = true;
    private Thread worker;

    public TransactionConsumer(KafkaProperties config, ObjectMapper mapper, TransactionProducer producer) {
        this.config = config;
        this.mapper = mapper;
        this.producer = producer;
    }

    @Override
    public void run(ApplicationArguments args) {
        worker = Thread.ofPlatform().name("minibank-notifications").start(() -> {
            while (running) {
                try {
                    consume();
                } catch (Exception ex) {
                    if (!running) return;
                    log.error("Ошибка Kafka. Повтор с сохранённого offset", ex);
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        });
    }

    private void consume() throws Exception {
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                "bootstrap.servers", config.getBootstrapServers(),
                "group.id", "minibank-notifications-" + config.getTransactionTopic(),
                "enable.auto.commit", false,
                "auto.offset.reset", "earliest"
        ), new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(config.getTransactionTopic()));
            while (running) {
                for (var message : consumer.poll(Duration.ofMillis(300))) {
                    if (!running) return;
                    handle(message);
                    var partition = new TopicPartition(message.topic(), message.partition());
                    consumer.commitSync(Map.of(partition, new OffsetAndMetadata(message.offset() + 1)));
                }
            }
        }
    }

    private void handle(ConsumerRecord<String, String> message) throws Exception {
        TransactionEvent event;
        try {
            event = mapper.readValue(message.value(), TransactionEvent.class);
            if (event == null) throw new IllegalArgumentException("Empty event");
        } catch (JsonProcessingException | IllegalArgumentException ex) {
            producer.sendRaw(config.getDlqTopic(), message.key(), message.value()).get();
            log.warn("Запись отправлена в DLQ partition={} offset={}", message.partition(), message.offset());
            return;
        }

        if (!processed.add(event.eventId)) {
            log.info("Дубликат пропущен eventId={}", event.eventId);
            return;
        }
        log.info("уведомление отправлено eventId={} amount={}", event.eventId, event.amount);
    }

    @Override
    public void close() throws InterruptedException {
        running = false;
        if (worker != null) worker.join();
    }
}
