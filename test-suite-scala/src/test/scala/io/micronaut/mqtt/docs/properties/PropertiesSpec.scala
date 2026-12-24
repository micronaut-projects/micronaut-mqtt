package io.micronaut.mqtt.docs.properties

import io.micronaut.mqtt.docs.MqttTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

import scala.jdk.CollectionConverters.*

class PropertiesSpec extends MqttTest:

  @Test
  def testPublishingProperties(): Unit = withApplication { context =>
    withSubscription(context) { receive =>
      // tag::producer[]
      val productClient = context.getBean(classOf[ProductClient])
      productClient.send("body".getBytes)
      productClient.send("guest", "text/html", "body2".getBytes)
      productClient.send("guest", null, "body3".getBytes)
      // end::producer[]

      val received = Seq.fill(3)(receive().message.getProperties)
      assertEquals(Seq("application/json", "text/html", null), received.map(_.getContentType))
      received.foreach { properties =>
        val userProperties = properties.getUserProperties.asScala.map(property => property.getKey -> property.getValue)
        assertEquals(Map("userId" -> "guest", "appId" -> "myApp"), userProperties.toMap)
      }
    }
  }
