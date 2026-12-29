import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { OneObject } from "java:io.micronaut.context.typescript";
import { MqttSubscriber, Topic } from "java:io.micronaut.mqtt.annotation";
import type { bytes } from "micronaut";
// end::imports[]

@Requires({ property: "spec.name", value: "QuickstartSpec" })
// tag::clazz[]
@OneObject
@MqttSubscriber // <1>
export class ProductListener {
    readonly messageLengths: string[] = [];

    @Topic("product") // <2>
    receive(data: bytes): void { // <3>
        this.messageLengths.push(new TextDecoder().decode(new Uint8Array(data)));
        console.log(`TypeScript received ${data.length} bytes from MQTT`);
    }
}
// end::clazz[]
