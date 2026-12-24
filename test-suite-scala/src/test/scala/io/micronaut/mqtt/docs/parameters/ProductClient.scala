package io.micronaut.mqtt.docs.parameters

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.Topic
import io.micronaut.mqtt.annotation.v5.MqttPublisher
// end::imports[]

@Requires(property = "spec.name", value = "BindingSpec")
// tag::clazz[]
@MqttPublisher
trait ProductClient:

  @Topic("product") // <1>
  def send(data: Array[Byte]): Unit

  def send(@Topic binding: String, data: Array[Byte]): Unit // <2>
// end::clazz[]
