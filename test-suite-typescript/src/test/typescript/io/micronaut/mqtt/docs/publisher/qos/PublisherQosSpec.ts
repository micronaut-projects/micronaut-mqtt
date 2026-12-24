import { Property, Requires } from "java:io.micronaut.context.annotation";
import { OneObject } from "java:io.micronaut.context.typescript";
import { MqttSubscriber, Qos, Topic } from "java:io.micronaut.mqtt.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import type { bytes, int } from "micronaut";
import { eventually } from "../../Eventually";
import { ProductClient } from "./ProductClient";

@Requires({ property: "spec.name", value: "PublisherQosSpec" })
@OneObject
@MqttSubscriber
export class QosListener {
    readonly qos: int[] = [];

    @Topic({ value: "product", qos: 2 })
    receive(data: bytes, @Qos qos: int): void {
        this.qos.push(qos);
    }
}

@MicronautTest({ environments: ["mqtt"] })
@Property({ name: "spec.name", value: "PublisherQosSpec" })
export class PublisherQosSpec {
    @Inject private readonly productClient!: ProductClient;

    @Inject private readonly listener!: QosListener;

    @Test
    async testQos(): Promise<void> {
        const { productClient, listener } = this;
        const body = new TextEncoder().encode("message body");

        await productClient.send(body);
        await productClient.sendWithQos(body, 0);
        await productClient.sendWithQos(body, 1);

        await eventually(() => listener.qos.length === 3);
        Assertions.assertEquals("0,1,2", [...listener.qos].sort().join());
    }
}
