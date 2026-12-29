import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { OneObject } from "java:io.micronaut.context.typescript";
import { MqttSubscriber, Topic } from "java:io.micronaut.mqtt.annotation";
import { MqttProperty } from "java:io.micronaut.mqtt.annotation.v5";
import type { bytes } from "micronaut";
// end::imports[]

@Requires({ property: "spec.name", value: "PropertiesSpec" })
// tag::clazz[]
@OneObject
@MqttSubscriber
export class ProductListener {
    readonly messageProperties: string[] = [];

    @Topic("product")
    receive(data: bytes,
            @MqttProperty("userId") user: string, // <1>
            @MqttProperty contentType: string | null, // <2>
            @MqttProperty appId: string): void { // <3>
        this.messageProperties.push(`${user}|${contentType}|${appId}`);
    }
}
// end::clazz[]
