package io.micronaut.mqtt.docs.publisher.acknowledge

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.MqttSubscriber
import io.micronaut.mqtt.annotation.Topic

import java.util.concurrent.CopyOnWriteArrayList
// end::imports[]

@Requires(property = "spec.name", value = "PublisherAcknowledgeSpec")
// tag::clazz[]
@MqttSubscriber
class ProductListener:

  val messages = CopyOnWriteArrayList[String]()

  @Topic("product")
  def receive(data: Array[Byte]): Unit =
    messages.add(String(data))
// end::clazz[]
