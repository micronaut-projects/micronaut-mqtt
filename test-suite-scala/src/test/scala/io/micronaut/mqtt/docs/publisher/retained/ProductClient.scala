package io.micronaut.mqtt.docs.publisher.retained

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.Retained
import io.micronaut.mqtt.annotation.Topic
import io.micronaut.mqtt.annotation.v5.MqttPublisher
// end::imports[]

@Requires(property = "spec.name", value = "PublisherRetainedSpec")
// tag::clazz[]
@MqttPublisher
trait ProductClient:

  @Topic("product")
  @Retained(true) // <1>
  def send(data: Array[Byte]): Unit

  @Topic("product")
  def send(data: Array[Byte], @Retained retained: Boolean): Unit // <2>
// end::clazz[]
