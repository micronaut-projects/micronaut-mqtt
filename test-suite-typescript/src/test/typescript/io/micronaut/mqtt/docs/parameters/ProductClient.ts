import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { Topic } from "java:io.micronaut.mqtt.annotation";
import { MqttPublisher } from "java:io.micronaut.mqtt.annotation.v5";
import { provided, type bytes } from "micronaut";
// end::imports[]

@Requires({ property: "spec.name", value: "BindingSpec" })
// tag::clazz[]
@MqttPublisher
export abstract class ProductClient {

    @Topic("product") // <1>
    send(data: bytes): Promise<void> { return provided(); }

    sendToTopic(@Topic binding: string, data: bytes): Promise<void> { return provided(); } // <2>
}
// end::clazz[]
