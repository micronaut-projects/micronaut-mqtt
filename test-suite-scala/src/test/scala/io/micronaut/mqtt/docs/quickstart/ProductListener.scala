package io.micronaut.mqtt.docs.quickstart

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.MqttSubscriber
import io.micronaut.mqtt.annotation.Topic

import java.util.concurrent.CopyOnWriteArrayList
// end::imports[]

@Requires(property = "spec.name", value = "QuickstartSpec")
// tag::clazz[]
@MqttSubscriber // <1>
class ProductListener:

  val messages = CopyOnWriteArrayList[String]()

  @Topic("product") // <2>
  def receive(data: Array[Byte]): Unit = // <3>
    messages.add(String(data))
    println(s"Scala received ${data.length} bytes from MQTT")
// end::clazz[]
