package io.micronaut.mqtt.docs.custom.annotation

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.Topic
import io.micronaut.mqtt.annotation.v5.MqttPublisher
// end::imports[]

@Requires(property = "spec.name", value = "CorrelationSpec")
// tag::clazz[]
@MqttPublisher
trait ProductClient:

  @Topic("product")
  def send(@Correlation correlation: Array[Byte]): Unit
// end::clazz[]
