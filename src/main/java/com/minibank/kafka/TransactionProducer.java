package com.minibank.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.config.KafkaProperties;
import java.util.Map;
import java.util.concurrent.Future;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Profile("!test")
public class TransactionProducer implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(TransactionProducer.class);
    private final KafkaProducer<String, String> producer;
    private final KafkaProperties config;
    private final ObjectMapper mapper;

    public TransactionProducer(KafkaProperties config, ObjectMapper mapper) {
        this.config = config;
        this.mapper = mapper;
        producer = new KafkaProducer<>(Map.of(
                "bootstrap.servers", config.getBootstrapServers(),
                "acks", "all",
                "enable.idempotence", true,
                "max.block.ms", 10000
        ), new StringSerializer(), new StringSerializer());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCommitted(TransactionEvent event) {
        try {
            send(event);
        } catch (Exception ex) {
            log.error("Не удалось опубликовать перевод {}", event.eventId, ex);
        }
    }

    public Future<RecordMetadata> send(TransactionEvent event) throws JsonProcessingException {
        return sendRaw(config.getTransactionTopic(), event.eventId.toString(), mapper.writeValueAsString(event));
    }

    public Future<RecordMetadata> sendRaw(String topic, String key, String value) {
        return producer.send(new ProducerRecord<>(topic, key, value), (metadata, error) -> {
            if (error != null) log.error("Ошибка Kafka topic={} key={}", topic, key, error);
            else log.info("Запись {} key={} partition={} offset={}", topic, key, metadata.partition(), metadata.offset());
        });
    }

    @Override
    public void close() {
        producer.close();
    }
}
