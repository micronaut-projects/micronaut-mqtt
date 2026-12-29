import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { Qos, Topic } from "java:io.micronaut.mqtt.annotation";
import { MqttPublisher } from "java:io.micronaut.mqtt.annotation.v5";
import { provided, type bytes, type int } from "micronaut";
// end::imports[]

@Requires({ property: "spec.name", value: "PublisherQosSpec" })
// tag::clazz[]
@MqttPublisher
export abstract class ProductClient {

    @Topic({ value: "product", qos: 2 }) // <1>
    send(data: bytes): Promise<void> { return provided(); }

    @Topic("product")
    sendWithQos(data: bytes, @Qos qos: int): Promise<void> { return provided(); } // <2>
}
// end::clazz[]
