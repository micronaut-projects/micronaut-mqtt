import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { Topic } from "java:io.micronaut.mqtt.annotation";
import { MqttPublisher } from "java:io.micronaut.mqtt.annotation.v5";
import { provided, type bytes } from "micronaut";
import { Correlation } from "./Correlation";
// end::imports[]

@Requires({ property: "spec.name", value: "CorrelationSpec" })
// tag::clazz[]
@MqttPublisher
export abstract class ProductClient {

    @Topic("product")
    send(@Correlation correlation: bytes): Promise<void> { return provided(); }
}
// end::clazz[]
