import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.*;
import org.springframework.kafka.test.EmbeddedKafkaKraftBroker;
import org.springframework.kafka.test.utils.ContainerTestUtils;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.backoff.FixedBackOff;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class KafkaDeliveryTest {
    /** Real local broker, bounded retry/DLT and committed offset; no external Kafka connection. */
    @Test void duplicateDeliveryAndPoisonRecoveryCommitOffsets() throws Exception {
        String topic = "orders-" + UUID.randomUUID();
        String dead = topic + ".DLT";
        String group = "projection-" + UUID.randomUUID();
        var broker = new EmbeddedKafkaKraftBroker(1, 1, topic, dead);
        broker.afterPropertiesSet();
        var producerFactory = new DefaultKafkaProducerFactory<String, String>(
            KafkaTestUtils.producerProps(broker), new StringSerializer(), new StringSerializer());
        var template = new KafkaTemplate<String, String>(producerFactory);
        var props = KafkaTestUtils.consumerProps(group, "false", broker);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        var consumerFactory = new DefaultKafkaConsumerFactory<String, String>(props,
            new StringDeserializer(), new StringDeserializer());
        var properties = new ContainerProperties(topic);
        properties.setAckMode(ContainerProperties.AckMode.RECORD);
        var container = new KafkaMessageListenerContainer<String, String>(consumerFactory, properties);
        var source = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(source);
        jdbc.execute("CREATE TABLE processed(id UUID PRIMARY KEY)");
        jdbc.execute("CREATE TABLE effects(id UUID PRIMARY KEY)");
        var transaction = new TransactionTemplate(new DataSourceTransactionManager(source));
        var shipped = new OrderCreatedConsumer(transaction, id -> {
            if (jdbc.queryForObject("SELECT count(*) FROM processed WHERE id=?", Integer.class, id) != 0) return false;
            jdbc.update("INSERT INTO processed VALUES (?)", id);
            return true;
        }, event -> jdbc.update("INSERT INTO effects VALUES (?)", event.orderId()));
        var attempts = new AtomicInteger();
        container.setupMessageListener((MessageListener<String, String>) record -> {
            if (record.value().equals("poison")) {
                attempts.incrementAndGet();
                throw new IllegalStateException("synthetic poison");
            }
            // Fixture wire format only; production JSON/schema and annotation wiring are separate checks.
            String[] fields = record.value().split(",");
            shipped.consume(new OrderCreated(UUID.fromString(fields[0]), UUID.fromString(fields[1]), 1));
        });
        var recoverer = new DeadLetterPublishingRecoverer(template,
            (record, error) -> new TopicPartition(dead, record.partition()));
        recoverer.setFailIfSendResultIsError(true);
        container.setCommonErrorHandler(new DefaultErrorHandler(recoverer, new FixedBackOff(0, 1)));
        var deadProps = KafkaTestUtils.consumerProps("dead-" + UUID.randomUUID(), "false", broker);
        try (var deadConsumer = new DefaultKafkaConsumerFactory<String, String>(deadProps,
                 new StringDeserializer(), new StringDeserializer()).createConsumer();
             var admin = AdminClient.create(Map.of("bootstrap.servers", broker.getBrokersAsString()))) {
            broker.consumeFromAnEmbeddedTopic(deadConsumer, dead);
            container.start();
            ContainerTestUtils.waitForAssignment(container, 1);
            String event = UUID.randomUUID() + "," + UUID.randomUUID();
            template.send(topic, event).get(10, java.util.concurrent.TimeUnit.SECONDS);
            template.send(topic, event).get(10, java.util.concurrent.TimeUnit.SECONDS);
            var poison = template.send(topic, "poison").get(10, java.util.concurrent.TimeUnit.SECONDS);
            ConsumerRecord<String, String> recovered = KafkaTestUtils.getSingleRecord(deadConsumer, dead, Duration.ofSeconds(20));
            assertEquals("poison", recovered.value());
            assertEquals(2, attempts.get());
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM effects", Integer.class));
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM processed", Integer.class));
            var partition = new TopicPartition(topic, poison.getRecordMetadata().partition());
            await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
                var offsets = admin.listConsumerGroupOffsets(group).partitionsToOffsetAndMetadata()
                    .get(5, java.util.concurrent.TimeUnit.SECONDS);
                assertNotNull(offsets.get(partition));
                assertEquals(poison.getRecordMetadata().offset() + 1, offsets.get(partition).offset());
            });
        } finally {
            container.stop();
            template.destroy();
            producerFactory.destroy();
            broker.destroy();
            jdbc.execute("SHUTDOWN");
        }
    }
}
