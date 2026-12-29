package io.micronaut.mqtt.docs.custom.`type`

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.MqttSubscriber
import io.micronaut.mqtt.annotation.Topic

import java.util.concurrent.CopyOnWriteArrayList
// end::imports[]

@Requires(property = "spec.name", value = "ProductInfoSpec")
// tag::clazz[]
@MqttSubscriber
class ProductListener:

  val messages = CopyOnWriteArrayList[ProductInfo]()

  @Topic("product")
  def receive(data: Array[Byte], productInfo: ProductInfo): Unit = // <1>
    messages.add(productInfo)
// end::clazz[]
