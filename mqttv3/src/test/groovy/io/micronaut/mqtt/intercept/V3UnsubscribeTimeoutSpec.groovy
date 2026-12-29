package io.micronaut.mqtt.intercept

import io.micronaut.mqtt.v3.intercept.MqttSubscriberAdvice
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttException
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import spock.lang.Specification

class V3UnsubscribeTimeoutSpec extends Specification {

    void "unsubscribing gives up on a broker that never acknowledges it"() {
        given:
        IMqttToken token = Mock()
        UnsubscribingClient client = new UnsubscribingClient(token)
        MqttSubscriberAdvice advice = new MqttSubscriberAdvice(null, null, null, client)

        when:
        advice.unsubscribe(['one', 'two'] as Set)

        then: 'the wait is bounded, as Paho takes a timeout of zero or less for no timeout, and its expiry is not an error'
        1 * token.waitForCompletion({ it > 0 && it <= 10_000 }) >> { throw new MqttException(MqttException.REASON_CODE_CLIENT_TIMEOUT) }
        0 * token._
        client.unsubscribed == ['one', 'two'] as Set
        noExceptionThrown()
    }

    /**
     * A client, never connected, whose unsubscriptions are the given token.
     */
    private static class UnsubscribingClient extends MqttAsyncClient {

        final Set<String> unsubscribed = []
        private final IMqttToken token

        UnsubscribingClient(IMqttToken token) {
            super('tcp://localhost:1883', 'unsubscribe-timeout', new MemoryPersistence())
            this.token = token
        }

        @Override
        IMqttToken unsubscribe(String[] topics) {
            unsubscribed.addAll(topics)
            return token
        }
    }
}
