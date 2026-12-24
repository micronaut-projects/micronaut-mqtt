import { Property } from "java:io.micronaut.context.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { MqttAsyncClient } from "java:org.eclipse.paho.mqttv5.client";
import { eventually } from "../../../Eventually";
import { ProductClient } from "./ProductClient";
import { ProductListener } from "./ProductListener";

@MicronautTest({ environments: ["mqtt"] })
@Property({ name: "spec.name", value: "AcknowledgeSpec" })
@Property({ name: "mqtt.client.receive-maximum", value: "1" })
export class AcknowledgeSpec {
    @Inject private readonly productClient!: ProductClient;

    @Inject private readonly productListener!: ProductListener;

    @Inject private readonly mqttClient!: MqttAsyncClient;

    @Test
    async testAckingWithAcknowledgement(): Promise<void> {
        const { productClient, productListener, mqttClient } = this;
        // The configuration of the MQTT v5 client has no property for this
        mqttClient.setManualAcks(true);
        const body = new TextEncoder().encode("message body");
        // tag::producer[]
        await productClient.send(body);
        await productClient.send(body);
        await productClient.send(body);
        await productClient.send(body);
        // end::producer[]

        // The broker sends the next message only after the previous one is acknowledged
        await eventually(() => productListener.messageCount === 4);
        Assertions.assertEquals(4, productListener.messageCount);
    }
}
