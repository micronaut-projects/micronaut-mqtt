package io.micronaut.mqtt.docs.custom.`type`

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.core.`type`.Argument
import io.micronaut.core.convert.{ArgumentConversionContext, ConversionService}
import io.micronaut.mqtt.bind.TypedMqttBinder
import io.micronaut.mqtt.v5.bind.MqttV5BindingContext
import jakarta.inject.Singleton
import org.eclipse.paho.mqttv5.common.packet.UserProperty

import java.util.Optional
import scala.jdk.CollectionConverters.*
import scala.jdk.OptionConverters.*
// end::imports[]

@Requires(property = "spec.name", value = "ProductInfoSpec")
// tag::clazz[]
@Singleton // <1>
class ProductInfoTypeBinder(conversionService: ConversionService) // <3>
  extends TypedMqttBinder[MqttV5BindingContext, ProductInfo]: // <2>

  override def getArgumentType: Argument[ProductInfo] = Argument.of(classOf[ProductInfo])

  override def bindTo(context: MqttV5BindingContext, value: ProductInfo, argument: Argument[ProductInfo]): Unit =
    val userProperties = context.getProperties.getUserProperties
    value.size.foreach(size => userProperties.add(UserProperty("productSize", size)))
    userProperties.add(UserProperty("productCount", value.count.toString)) // <4>
    userProperties.add(UserProperty("productSealed", value.isSealed.toString))

  override def bindFrom(
    context: MqttV5BindingContext, conversionContext: ArgumentConversionContext[ProductInfo]
  ): Optional[ProductInfo] =
    val userProperties = context.getProperties.getUserProperties.asScala
      .map(property => property.getKey -> property.getValue).toMap
    val productInfo =
      for
        rawCount <- userProperties.get("productCount")
        rawSealed <- userProperties.get("productSealed")
        count <- conversionService.convert(rawCount, classOf[Long]).toScala
        isSealed <- conversionService.convert(rawSealed, classOf[Boolean]).toScala
      yield ProductInfo(userProperties.get("productSize"), count, isSealed) // <5>
    productInfo.toJava
// end::clazz[]
