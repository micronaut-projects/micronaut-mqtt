package io.micronaut.mqtt.docs.properties

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.MqttSubscriber
import io.micronaut.mqtt.annotation.Topic
import io.micronaut.mqtt.annotation.v5.MqttProperty
import org.jspecify.annotations.Nullable

import java.util.concurrent.CopyOnWriteArrayList
// end::imports[]

@Requires(property = "spec.name", value = "PropertiesSpec")
// tag::clazz[]
@MqttSubscriber
class ProductListener:

  val messageProperties = CopyOnWriteArrayList[String]()

  @Topic("product")
  def receive(
    data: Array[Byte],
    @MqttProperty("userId") user: String, // <1>
    @Nullable @MqttProperty contentType: String, // <2>
    @MqttProperty appId: String // <3>
  ): Unit =
    messageProperties.add(s"$user|$contentType|$appId")
// end::clazz[]
