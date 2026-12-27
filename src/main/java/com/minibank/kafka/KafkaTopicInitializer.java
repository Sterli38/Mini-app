package com.minibank.kafka;

import com.minibank.config.KafkaProperties;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.errors.TopicExistsException;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
@Order(1)
public class KafkaTopicInitializer implements ApplicationRunner {
    private final KafkaProperties config;

    public KafkaTopicInitializer(KafkaProperties config) {
        this.config = config;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        try (AdminClient admin = AdminClient.create(Map.of("bootstrap.servers", config.getBootstrapServers()))) {
            for (NewTopic topic : List.of(new NewTopic(config.getTransactionTopic(), 3, (short) 1),
                    new NewTopic(config.getDlqTopic(), 1, (short) 1))) {
                try {
                    admin.createTopics(List.of(topic)).all().get();
                } catch (ExecutionException ex) {
                    if (!(ex.getCause() instanceof TopicExistsException)) throw ex;
                }
            }
        }
    }
}
