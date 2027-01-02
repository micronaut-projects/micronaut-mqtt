package io.micronaut.mqtt.hivemq.v3.intercept

import io.micronaut.context.annotation.Requires
import io.micronaut.mqtt.annotation.v3.MqttPublisher
import io.micronaut.mqtt.test.MQTT3Test
import io.micronaut.mqtt.test.intercept.AsyncSubscriberClient
import io.micronaut.mqtt.test.intercept.AsyncSubscriberSpec
import org.junit.jupiter.api.Test

import static java.time.Duration.ofSeconds
import static org.awaitility.Awaitility.await

class V3AsyncSubscriberSpec extends AsyncSubscriberSpec implements MQTT3Test {

    // how many messages the broker sends before one is acknowledged: the default of max_inflight_messages in Mosquitto
    private static final int WINDOW = 20

    @Test
    void testMessageIsAcknowledgedOnceTheStageIsComplete() {
        startAsyncContext([:]).withCloseable { ctx ->
            def client = ctx.getBean(getClient())
            def stages = ctx.getBean(PendingSubscriber).stages

            (WINDOW + 2).times { client.pending("message $it") }

            await().atMost(ofSeconds(10)).until { stages.size() == WINDOW }
            await().during(ofSeconds(1)).atMost(ofSeconds(2)).until { stages.size() == WINDOW }

            stages[0].complete(null)
            await().atMost(ofSeconds(10)).until { stages.size() == WINDOW + 1 }

            // a failure is acknowledged as well, like an exception that the method throws
            stages[1].completeExceptionally(new IOException("failed"))
            await().atMost(ofSeconds(10)).until { stages.size() == WINDOW + 2 }
        }
    }

    @Test
    void testStageDoesNotAcknowledgeWithManualAcks() {
        startAsyncContext(["mqtt.client.manual-acks": true, "manualackstest": true]).withCloseable { ctx ->
            def client = ctx.getBean(getClient())
            def acknowledgements = ctx.getBean(ManualAckSubscriber).acknowledgements

            (WINDOW + 1).times { client.manual("message $it") }

            // the stage of each message is already complete
            await().atMost(ofSeconds(10)).until { acknowledgements.size() == WINDOW }
            await().during(ofSeconds(1)).atMost(ofSeconds(2)).until { acknowledgements.size() == WINDOW }

            acknowledgements[0].ack()
            await().atMost(ofSeconds(10)).until { acknowledgements.size() == WINDOW + 1 }
            acknowledgements.tail()*.ack()
        }
    }

    @Test
    void testMessageWithQosZero() {
        startAsyncContext([:]).withCloseable { ctx ->
            def client = ctx.getBean(getClient())
            def stages = ctx.getBean(PendingSubscriber).stages

            2.times { client.pendingAtMostOnce("message $it") }

            await().atMost(ofSeconds(10)).until { stages.size() == 2 }
            stages*.complete(null)
            client.pending("last")
            await().atMost(ofSeconds(10)).until { stages.size() == 3 }
        }
    }

    @Override
    Class<? extends AsyncSubscriberClient> getClient() {
        return V3AsyncSubscriberClient.class
    }

    @Requires(property = "spec.name", value = "V3AsyncSubscriberSpec")
    @MqttPublisher
    static interface V3AsyncSubscriberClient extends AsyncSubscriberClient {}
}
