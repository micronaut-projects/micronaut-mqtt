import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { Topic } from "java:io.micronaut.mqtt.annotation";
import { MqttProperty, MqttPublisher } from "java:io.micronaut.mqtt.annotation.v5";
import { provided, type bytes } from "micronaut";
// end::imports[]

@Requires({ property: "spec.name", value: "PropertiesSpec" })
// tag::clazz[]
@MqttPublisher
@MqttProperty({ name: "appId", value: "myApp" }) // <1>
export abstract class ProductClient {

    @Topic("product")
    @MqttProperty({ name: "contentType", value: "application/json" }) // <2>
    @MqttProperty({ name: "userId", value: "guest" })
    send(data: bytes): Promise<void> { return provided(); }

    @Topic("product")
    sendAs(@MqttProperty("userId") user: string,
           @MqttProperty contentType: string | null,
           data: bytes): Promise<void> { return provided(); } // <3>
}
// end::clazz[]
