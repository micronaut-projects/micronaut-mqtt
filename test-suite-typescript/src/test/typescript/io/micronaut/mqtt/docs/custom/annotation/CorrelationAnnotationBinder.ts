import { Requires } from "java:io.micronaut.context.annotation";
// tag::imports[]
import { ArgumentConversionContext, ConversionService } from "java:io.micronaut.core.convert";
import { Argument } from "java:io.micronaut.core.type";
import { AnnotatedMqttBinder, MqttBindingContext } from "java:io.micronaut.mqtt.bind";
import { Singleton } from "java:jakarta.inject";
import { MqttMessage } from "java:org.eclipse.paho.mqttv5.common";
import type { JavaClass } from "micronaut";
import { Correlation } from "./Correlation";
// end::imports[]

@Requires({ property: "spec.name", value: "CorrelationSpec" })
// tag::clazz[]
@Singleton // <1>
export class CorrelationAnnotationBinder implements AnnotatedMqttBinder<MqttBindingContext<MqttMessage>, typeof Correlation> { // <2>

    constructor(private readonly conversionService: ConversionService) { // <3>
    }

    getAnnotationType(): JavaClass<typeof Correlation> {
        return Correlation;
    }

    bindTo(context: MqttBindingContext<MqttMessage>, value: any, argument: Argument<any>): void {
        context.getNativeMessage().getProperties().setCorrelationData(value); // <4>
    }

    bindFrom(context: MqttBindingContext<MqttMessage>, conversionContext: ArgumentConversionContext<any>) {
        const correlation = context.getNativeMessage().getProperties().getCorrelationData();
        return this.conversionService.convert(correlation, conversionContext); // <5>
    }
}
// end::clazz[]
