import { Property, Requires } from "java:io.micronaut.context.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject, Singleton } from "java:jakarta.inject";
import { Throwable } from "java:java.lang";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { IMqttToken, MqttActionListener, MqttAsyncClient } from "java:org.eclipse.paho.mqttv5.client";
import { MqttSubscription } from "java:org.eclipse.paho.mqttv5.common";
import { MqttProperties } from "java:org.eclipse.paho.mqttv5.common.packet";
import { eventually } from "../../Eventually";
import { ProductClient } from "./ProductClient";

@Requires({ property: "spec.name", value: "PublisherRetainedSpec" })
@Singleton
export class SubscribeListener implements MqttActionListener {
    onSuccess(token: IMqttToken): void {}

    onFailure(token: IMqttToken, exception: Throwable): void {
        console.error("Failed to subscribe", exception);
    }
}

@MicronautTest({ environments: ["mqtt"] })
@Property({ name: "spec.name", value: "PublisherRetainedSpec" })
export class PublisherRetainedSpec {
    @Inject private readonly productClient!: ProductClient;

    @Inject private readonly mqttClient!: MqttAsyncClient;

    @Inject private readonly subscribeListener!: SubscribeListener;

    @Test
    async testRetained(): Promise<void> {
        const { productClient, mqttClient, subscribeListener } = this;
        const body = new TextEncoder();
        const received: string[] = [];
        // The client needs an identifier: https://github.com/eclipse/paho.mqtt.java/issues/826
        const properties = new MqttProperties();
        properties.setSubscriptionIdentifiers([0]);
        try {
            await productClient.send(body.encode("retained"));
            await productClient.sendRetained(body.encode("not retained"), false);

            // Only a retained message reaches a client that subscribes after it was sent
            mqttClient.subscribe(new MqttSubscription("product", 1), null, subscribeListener, (topic, message) => {
                received.push(`${new TextDecoder().decode(new Uint8Array(message.getPayload()))}|${message.isRetained()}`);
            }, properties);
            await eventually(() => received.length > 0);
            Assertions.assertEquals("retained|true", received.join());
        } finally {
            // An empty retained message removes the one that the broker keeps for the other tests
            await productClient.sendRetained(new Uint8Array(), true);
        }
    }
}
