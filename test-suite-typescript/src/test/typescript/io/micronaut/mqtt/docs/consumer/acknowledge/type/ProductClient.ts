import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { Topic } from "java:io.micronaut.mqtt.annotation";
import { MqttPublisher } from "java:io.micronaut.mqtt.annotation.v5";
import { provided, type bytes } from "micronaut";
// end::imports[]

@Requires({ property: "spec.name", value: "AcknowledgeSpec" })
// tag::clazz[]
@MqttPublisher // <1>
export abstract class ProductClient {

    @Topic("product") // <2>
    send(data: bytes): Promise<void> { return provided(); } // <3>
}
// end::clazz[]
