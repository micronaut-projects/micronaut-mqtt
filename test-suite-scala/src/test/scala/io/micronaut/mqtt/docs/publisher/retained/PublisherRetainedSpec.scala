package io.micronaut.mqtt.docs.publisher.retained

import io.micronaut.context.ApplicationContext
import io.micronaut.mqtt.docs.MqttTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PublisherRetainedSpec extends MqttTest:

  @Test
  def testRetained(): Unit = withApplication { context =>
    val productClient = context.getBean(classOf[ProductClient])
    try
      productClient.send("static".getBytes)
      productClient.send("not retained".getBytes, false)
      assertRetained(context, "static")

      productClient.send("per execution".getBytes, true)
      assertRetained(context, "per execution")
    finally
      productClient.send(Array.empty[Byte], true) // an empty message removes the retained one
  }

  /** The broker keeps only the last retained message for a new subscriber. */
  private def assertRetained(context: ApplicationContext, body: String): Unit =
    withSubscription(context) { receive =>
      val received = receive()
      assertEquals(body, received.body)
      assertEquals(true, received.message.isRetained)
    }
