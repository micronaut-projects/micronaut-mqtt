import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { ArgumentConversionContext, ConversionService } from "java:io.micronaut.core.convert";
import { Argument } from "java:io.micronaut.core.type";
import { MqttBindingContext, TypedMqttBinder } from "java:io.micronaut.mqtt.bind";
import { Singleton } from "java:jakarta.inject";
import { Boolean, Long } from "java:java.lang";
import { Optional } from "java:java.util";
import { MqttMessage } from "java:org.eclipse.paho.mqttv5.common";
import { UserProperty } from "java:org.eclipse.paho.mqttv5.common.packet";
import { ProductInfo } from "./ProductInfo";
// end::imports[]

@Requires({ property: "spec.name", value: "ProductInfoSpec" })
// tag::clazz[]
@Singleton // <1>
export class ProductInfoTypeBinder implements TypedMqttBinder<MqttBindingContext<MqttMessage>, ProductInfo> { // <2>

    constructor(private readonly conversionService: ConversionService) { // <3>
    }

    getArgumentType(): Argument<ProductInfo> {
        return Argument.of(ProductInfo);
    }

    bindTo(context: MqttBindingContext<MqttMessage>, value: ProductInfo, argument: Argument<ProductInfo>): void {
        const userProperties = context.getNativeMessage().getProperties().getUserProperties();
        if (value.size !== null) {
            userProperties.add(new UserProperty("productSize", value.size));
        }
        userProperties.add(new UserProperty("productCount", `${value.count}`)); // <4>
        userProperties.add(new UserProperty("productSealed", `${value.sealed}`));
    }

    bindFrom(context: MqttBindingContext<MqttMessage>,
             conversionContext: ArgumentConversionContext<ProductInfo>): Optional<ProductInfo> {
        const userProperties = new Map<string, string>();
        for (const property of context.getNativeMessage().getProperties().getUserProperties()) {
            userProperties.set(property.getKey(), property.getValue());
        }

        const size = userProperties.get("productSize") ?? null;
        const count = this.conversionService.convert(userProperties.get("productCount") ?? null, Long);
        const sealed = this.conversionService.convert(userProperties.get("productSealed") ?? null, Boolean);

        if (count.isPresent() && sealed.isPresent()) {
            return Optional.of(new ProductInfo(size, count.get(), sealed.get())); // <5>
        }
        return Optional.empty();
    }
}
// end::clazz[]
