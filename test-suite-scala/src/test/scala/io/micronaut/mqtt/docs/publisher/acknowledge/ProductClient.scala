package io.micronaut.mqtt.docs.publisher.acknowledge

import io.micronaut.context.annotation.Requires
// tag::imports[]
import io.micronaut.mqtt.annotation.Topic
import io.micronaut.mqtt.annotation.v5.MqttPublisher
import org.reactivestreams.Publisher

import java.util.concurrent.CompletableFuture
// end::imports[]

@Requires(property = "spec.name", value = "PublisherAcknowledgeSpec")
// tag::clazz[]
@MqttPublisher
trait ProductClient:

  @Topic("product")
  def sendPublisher(data: Array[Byte]): Publisher[Void] // <1>

  @Topic("product")
  def sendFuture(data: Array[Byte]): CompletableFuture[Void] // <2>
// end::clazz[]
