package io.micronaut.mqtt.intercept

import io.micronaut.context.annotation.Requires
import io.micronaut.mqtt.annotation.v3.MqttPublisher
import io.micronaut.mqtt.test.MQTT3Test
import io.micronaut.mqtt.test.intercept.AsyncSubscriberClient
import io.micronaut.mqtt.test.intercept.AsyncSubscriberSpec

class V3AsyncSubscriberSpec extends AsyncSubscriberSpec implements MQTT3Test {

    @Override
    Class<? extends AsyncSubscriberClient> getClient() {
        return V3AsyncSubscriberClient.class
    }

    @Requires(property = "spec.name", value = "V3AsyncSubscriberSpec")
    @MqttPublisher
    static interface V3AsyncSubscriberClient extends AsyncSubscriberClient {}
}
