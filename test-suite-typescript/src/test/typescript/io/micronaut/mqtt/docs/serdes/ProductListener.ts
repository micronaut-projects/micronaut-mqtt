import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { OneObject } from "java:io.micronaut.context.typescript";
import { MqttSubscriber, Topic } from "java:io.micronaut.mqtt.annotation";
import { ProductInfo } from "./ProductInfo";
// end::imports[]

@Requires({ property: "spec.name", value: "ProductInfoSerDesSpec" })
// tag::clazz[]
@OneObject
@MqttSubscriber
export class ProductListener {
    readonly messages: ProductInfo[] = [];

    @Topic("product")
    receive(productInfo: ProductInfo): void { // <1>
        this.messages.push(productInfo);
    }
}
// end::clazz[]
