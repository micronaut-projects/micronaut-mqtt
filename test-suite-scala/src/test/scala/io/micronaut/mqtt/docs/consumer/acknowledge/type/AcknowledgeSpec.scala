package io.micronaut.mqtt.docs.consumer.acknowledge.`type`

import io.micronaut.mqtt.docs.MqttTest
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test

import java.util.concurrent.TimeUnit.SECONDS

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
