import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { MessageBody } from "java:io.micronaut.messaging.annotation";
import { Topic } from "java:io.micronaut.mqtt.annotation";
import { MqttPublisher } from "java:io.micronaut.mqtt.annotation.v5";
import { provided } from "micronaut";
import { ProductInfo } from "./ProductInfo";
// end::imports[]

@Requires({ property: "spec.name", value: "ProductInfoSerDesSpec" })
// tag::clazz[]
@MqttPublisher
export abstract class ProductClient {

    @Topic("product")
    send(@MessageBody data: ProductInfo): Promise<void> { return provided(); }
}
// end::clazz[]
