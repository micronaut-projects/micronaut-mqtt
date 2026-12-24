package io.micronaut.mqtt.docs.parameters

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.MqttSubscriber
import io.micronaut.mqtt.annotation.Topic

import java.util.concurrent.CopyOnWriteArrayList
// end::imports[]

@Requires(property = "spec.name", value = "BindingSpec")
// tag::clazz[]
@MqttSubscriber
class ProductListener:

  val messageLengths = CopyOnWriteArrayList[Int]()
  val topics = CopyOnWriteArrayList[String]()

  @Topic("product") // <1>
  def receive(data: Array[Byte]): Unit =
    messageLengths.add(data.length)

  @Topic("product/a")
  @Topic("product/b") // <2>
  def receive(data: Array[Byte], @Topic topic: String): Unit =
    topics.add(topic)
// end::clazz[]
