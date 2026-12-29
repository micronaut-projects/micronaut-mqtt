import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { Retained, Topic } from "java:io.micronaut.mqtt.annotation";
import { MqttPublisher } from "java:io.micronaut.mqtt.annotation.v5";
import { provided, type bytes } from "micronaut";
// end::imports[]

@Requires({ property: "spec.name", value: "PublisherRetainedSpec" })
// tag::clazz[]
@MqttPublisher
export abstract class ProductClient {

    @Topic("product")
    @Retained(true) // <1>
    send(data: bytes): Promise<void> { return provided(); }

    @Topic("product")
    sendRetained(data: bytes, @Retained retained: boolean): Promise<void> { return provided(); } // <2>
}
// end::clazz[]
