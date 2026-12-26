package io.micronaut.mqtt.docs.custom.`type`

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.Topic
import io.micronaut.mqtt.annotation.v5.MqttPublisher
// end::imports[]

@Requires(property = "spec.name", value = "ProductInfoSpec")
// tag::clazz[]
@MqttPublisher
trait ProductClient:

  @Topic("product")
  def send(data: Array[Byte], productInfo: ProductInfo): Unit
// end::clazz[]
