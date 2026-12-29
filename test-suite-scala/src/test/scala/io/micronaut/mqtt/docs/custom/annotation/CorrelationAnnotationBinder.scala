package io.micronaut.mqtt.docs.custom.annotation

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.core.`type`.Argument
import io.micronaut.core.convert.{ArgumentConversionContext, ConversionService}
import io.micronaut.mqtt.bind.AnnotatedMqttBinder
import io.micronaut.mqtt.v5.bind.MqttV5BindingContext
import jakarta.inject.Singleton

import java.util.Optional
// end::imports[]

@Requires(property = "spec.name", value = "CorrelationSpec")
// tag::clazz[]
@Singleton // <1>
class CorrelationAnnotationBinder(conversionService: ConversionService) // <3>
  extends AnnotatedMqttBinder[MqttV5BindingContext, Correlation]: // <2>

  override def getAnnotationType: Class[Correlation] = classOf[Correlation]

  override def bindTo(context: MqttV5BindingContext, value: Object, argument: Argument[Object]): Unit =
    context.getProperties.setCorrelationData(value.asInstanceOf[Array[Byte]]) // <4>

  override def bindFrom(
    context: MqttV5BindingContext, conversionContext: ArgumentConversionContext[Object]
  ): Optional[Object] =
    conversionService.convert(context.getProperties.getCorrelationData, conversionContext) // <5>
// end::clazz[]
