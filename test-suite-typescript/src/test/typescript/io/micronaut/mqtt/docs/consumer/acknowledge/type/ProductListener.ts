import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { OneObject } from "java:io.micronaut.context.typescript";
import { Acknowledgement } from "java:io.micronaut.messaging";
import { MqttSubscriber, Topic } from "java:io.micronaut.mqtt.annotation";
import type { bytes, int } from "micronaut";
// end::imports[]

@Requires({ property: "spec.name", value: "AcknowledgeSpec" })
// tag::clazz[]
@OneObject
@MqttSubscriber
export class ProductListener {
    messageCount: int = 0;

    @Topic("product")
    receive(data: bytes, acknowledgement: Acknowledgement): void { // <1>
        this.messageCount++;
        acknowledgement.ack(); // <2>
    }
}
// end::clazz[]
