package io.micronaut.mqtt.docs.properties

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.Topic
import io.micronaut.mqtt.annotation.v5.MqttProperty
import io.micronaut.mqtt.annotation.v5.MqttPublisher
import org.jspecify.annotations.Nullable
// end::imports[]

@Requires(property = "spec.name", value = "PropertiesSpec")
// tag::clazz[]
@MqttPublisher
@MqttProperty(name = "appId", value = "myApp") // <1>
trait ProductClient:

  @Topic("product")
  @MqttProperty(name = "contentType", value = "application/json") // <2>
  @MqttProperty(name = "userId", value = "guest")
  def send(data: Array[Byte]): Unit

  @Topic("product")
  def send(@MqttProperty("userId") user: String, @MqttProperty @Nullable contentType: String, data: Array[Byte]): Unit // <3>
// end::clazz[]
