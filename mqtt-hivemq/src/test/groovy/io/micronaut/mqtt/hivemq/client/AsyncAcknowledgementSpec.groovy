package io.micronaut.mqtt.hivemq.client

import com.hivemq.client.mqtt.datatypes.MqttQos
import spock.lang.Specification

import java.util.concurrent.CompletableFuture
import java.util.concurrent.atomic.AtomicInteger

class AsyncAcknowledgementSpec extends Specification {

    void "a #qos message is acknowledged #before time(s) before the stage is done"() {
        given:
        CompletableFuture<Void> stage = new CompletableFuture<>()
        AtomicInteger acknowledged = new AtomicInteger()

        when:
        AsyncAcknowledgement.acknowledge(qos, stage, acknowledged::incrementAndGet)

        then:
        acknowledged.get() == before

        when:
        if (failed) {
            stage.completeExceptionally(new IllegalStateException("failed"))
        } else {
            stage.complete(null)
        }

        then:
        acknowledged.get() == 1

        where:
        qos                   | failed || before
        MqttQos.AT_MOST_ONCE  | false  || 1
        MqttQos.AT_MOST_ONCE  | true   || 1
        MqttQos.AT_LEAST_ONCE | false  || 0
        MqttQos.AT_LEAST_ONCE | true   || 0
        MqttQos.EXACTLY_ONCE  | false  || 0
        MqttQos.EXACTLY_ONCE  | true   || 0
    }
}
