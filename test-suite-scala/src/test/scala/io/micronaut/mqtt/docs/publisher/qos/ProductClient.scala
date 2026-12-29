package io.micronaut.mqtt.docs.publisher.qos

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.Qos
import io.micronaut.mqtt.annotation.Topic
import io.micronaut.mqtt.annotation.v5.MqttPublisher
// end::imports[]

@Requires(property = "spec.name", value = "PublisherQosSpec")
// tag::clazz[]
@MqttPublisher
trait ProductClient:

  @Topic(value = "product", qos = 2) // <1>
  def send(data: Array[Byte]): Unit

  @Topic("product")
  def send(data: Array[Byte], @Qos qos: Int): Unit // <2>
// end::clazz[]
