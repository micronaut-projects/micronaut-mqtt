import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { OneObject } from "java:io.micronaut.context.typescript";
import { MqttSubscriber, Topic } from "java:io.micronaut.mqtt.annotation";
import type { bytes, int } from "micronaut";
// end::imports[]

@Requires({ property: "spec.name", value: "BindingSpec" })
// tag::clazz[]
@OneObject
@MqttSubscriber
export class ProductListener {
    readonly messageLengths: int[] = [];
    readonly topics: string[] = [];

    @Topic("product") // <1>
    receive(data: bytes): void {
        this.messageLengths.push(data.length);
    }

    @Topic("product/a")
    @Topic("product/b") // <2>
    receiveFromTopic(data: bytes, @Topic topic: string): void {
        this.topics.push(topic);
    }
}
// end::clazz[]
