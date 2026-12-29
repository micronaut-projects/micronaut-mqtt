import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { Topic } from "java:io.micronaut.mqtt.annotation";
import { MqttPublisher } from "java:io.micronaut.mqtt.annotation.v5";
import { provided, type bytes } from "micronaut";
import { ProductInfo } from "./ProductInfo";
// end::imports[]

@Requires({ property: "spec.name", value: "ProductInfoSpec" })
// tag::clazz[]
@MqttPublisher
export abstract class ProductClient {

    @Topic("product")
    send(data: bytes, productInfo: ProductInfo): Promise<void> { return provided(); }
}
// end::clazz[]
