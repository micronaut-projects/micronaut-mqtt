package io.micronaut.mqtt.intercept

import io.micronaut.context.annotation.Requires
import io.micronaut.mqtt.annotation.v5.MqttPublisher
import io.micronaut.mqtt.test.MQTT5Test
import io.micronaut.mqtt.test.intercept.AsyncSubscriberClient
import io.micronaut.mqtt.test.intercept.AsyncSubscriberSpec

class V5AsyncSubscriberSpec extends AsyncSubscriberSpec implements MQTT5Test {

    @Override
    Class<? extends AsyncSubscriberClient> getClient() {
        return V5AsyncSubscriberClient.class
    }

    @Requires(property = "spec.name", value = "V5AsyncSubscriberSpec")
    @MqttPublisher
    static interface V5AsyncSubscriberClient extends AsyncSubscriberClient {}
}
