package io.micronaut.mqtt.docs.custom.annotation

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.MqttSubscriber
import io.micronaut.mqtt.annotation.Topic

import java.util.concurrent.CopyOnWriteArrayList
// end::imports[]

@Requires(property = "spec.name", value = "CorrelationSpec")
// tag::clazz[]
@MqttSubscriber
class ProductListener:

  val messages = CopyOnWriteArrayList[String]()

  @Topic("product")
  def receive(data: Array[Byte], @Correlation correlation: Array[Byte]): Unit = // <1>
    messages.add(String(correlation))
// end::clazz[]
