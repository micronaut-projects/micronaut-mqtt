package io.micronaut.mqtt.docs

import io.micronaut.context.ApplicationContext
import io.micronaut.mqtt.test.AbstractMQTTTest
import org.eclipse.paho.mqttv5.client.persist.MemoryPersistence
import org.eclipse.paho.mqttv5.client.{IMqttToken, MqttCallback, MqttClient, MqttDisconnectResponse}
import org.eclipse.paho.mqttv5.common.packet.MqttProperties
import org.eclipse.paho.mqttv5.common.{MqttException, MqttMessage}
import org.junit.jupiter.api.Assertions.fail

import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit.SECONDS
import scala.util.Using

/** Runs the application of a test against a broker in a container, and reads the messages it sent. */
trait MqttTest extends AbstractMQTTTest:

  /** Runs the application of a test and closes it afterwards. */
  protected def withApplication(test: ApplicationContext => Unit): Unit =
    Using.resource(startContext())(test)

  /** Subscribes to the product topics and applies the function to a method which takes the next message. */
  protected def withSubscription(context: ApplicationContext)(test: (() => Received) => Unit): Unit =
    val messages = LinkedBlockingQueue[Received]()
    val client = MqttClient(
      context.getRequiredProperty("mqtt.client.server-uri", classOf[String]),
      UUID.randomUUID().toString,
      MemoryPersistence()
    )
    client.setCallback(new MqttCallback:
      override def messageArrived(topic: String, message: MqttMessage): Unit = messages.add(Received(topic, message))
      override def disconnected(response: MqttDisconnectResponse): Unit = ()
      override def mqttErrorOccurred(exception: MqttException): Unit = ()
      override def deliveryComplete(token: IMqttToken): Unit = ()
      override def connectComplete(reconnect: Boolean, serverURI: String): Unit = ()
      override def authPacketArrived(reasonCode: Int, properties: MqttProperties): Unit = ()
    )
    client.connect()
    try
      client.subscribe("product/#", 2) // also matches "product"
      test(() => Option(messages.poll(10, SECONDS)).getOrElse(fail("No message")))
    finally
      client.disconnect()
      client.close()

/** A message together with its topic. */
case class Received(topic: String, message: MqttMessage):

  def body: String = String(message.getPayload)
