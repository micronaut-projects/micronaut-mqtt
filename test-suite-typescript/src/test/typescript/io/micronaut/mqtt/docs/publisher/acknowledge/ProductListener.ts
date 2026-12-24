import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { OneObject } from "java:io.micronaut.context.typescript";
import { MqttSubscriber, Topic } from "java:io.micronaut.mqtt.annotation";
import type { bytes, int } from "micronaut";
// end::imports[]

@Requires({ property: "spec.name", value: "PublisherAcknowledgeSpec" })
// tag::clazz[]
@OneObject
@MqttSubscriber // <1>
export class ProductListener {
    readonly messageLengths: int[] = [];

    @Topic("product") // <2>
    receive(data: bytes): void { // <3>
        this.messageLengths.push(data.length);
        console.log(`TypeScript received ${data.length} bytes from MQTT`);
    }
}
// end::clazz[]
