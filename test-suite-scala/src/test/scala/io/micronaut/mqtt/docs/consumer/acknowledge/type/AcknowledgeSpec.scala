package io.micronaut.mqtt.docs.consumer.acknowledge.`type`

import io.micronaut.messaging.Acknowledgement
import io.micronaut.mqtt.docs.MqttTest
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicInteger

class AcknowledgeSpec extends MqttTest:

  @Test
  def testAckingWithAcknowledgement(): Unit = withApplication { context =>
    // tag::producer[]
    val productClient = context.getBean(classOf[ProductClient])
    for _ <- 1 to 4 do productClient.send("message body".getBytes)
    // end::producer[]

    val productListener = context.getBean(classOf[ProductListener])
    await().atMost(20, SECONDS).until(() => productListener.messageCount.get == 4)
  }

  @Test
  def theListenerAcknowledgesEachMessageOnce(): Unit =
    val acks = AtomicInteger()
    val nacks = AtomicInteger()
    val acknowledgement = new Acknowledgement:
      override def ack(): Unit = acks.incrementAndGet()
      override def nack(): Unit = nacks.incrementAndGet()

    ProductListener().receive("message body".getBytes, acknowledgement)

    assertEquals(1, acks.get)
    assertEquals(0, nacks.get)
