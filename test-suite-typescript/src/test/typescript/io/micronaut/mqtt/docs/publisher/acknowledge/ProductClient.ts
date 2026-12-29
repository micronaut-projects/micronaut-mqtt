import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { Topic } from "java:io.micronaut.mqtt.annotation";
import { MqttPublisher } from "java:io.micronaut.mqtt.annotation.v5";
import { provided, type bytes } from "micronaut";
// end::imports[]

@Requires({ property: "spec.name", value: "PublisherAcknowledgeSpec" })
// tag::clazz[]
@MqttPublisher
export abstract class ProductClient {

    @Topic("product")
    sendPublisher(data: bytes): AsyncIterable<void> { return provided(); } // <1>

    @Topic("product")
    sendFuture(data: bytes): Promise<void> { return provided(); } // <2>
}
// end::clazz[]
