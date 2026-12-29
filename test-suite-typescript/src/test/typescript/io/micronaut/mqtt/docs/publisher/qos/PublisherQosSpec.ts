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
    readonly received: string[] = [];

    @Topic({ value: "product", qos: 2 })
    receive(data: bytes, @Qos qos: int): void {
        this.received.push(`${new TextDecoder().decode(new Uint8Array(data))}: ${qos}`);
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
        const body = new TextEncoder();

        await productClient.send(body.encode("default"));
        await productClient.sendWithQos(body.encode("zero"), 0);
        await productClient.sendWithQos(body.encode("one"), 1);

        await eventually(() => listener.received.length === 3);
        Assertions.assertEquals("default: 2,one: 1,zero: 0", [...listener.received].sort().join());
    }
}
