import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { OneObject } from "java:io.micronaut.context.typescript";
import { MqttSubscriber, Topic } from "java:io.micronaut.mqtt.annotation";
import type { bytes } from "micronaut";
import { Correlation } from "./Correlation";
// end::imports[]

@Requires({ property: "spec.name", value: "CorrelationSpec" })
// tag::clazz[]
@OneObject
@MqttSubscriber
export class ProductListener {
    readonly messages = new Set<string>();

    @Topic("product")
    receive(data: bytes, @Correlation correlation: bytes): void { // <1>
        this.messages.add(new TextDecoder().decode(new Uint8Array(correlation)));
    }
}
// end::clazz[]
