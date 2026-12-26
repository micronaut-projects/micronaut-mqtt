package io.micronaut.mqtt.docs.properties

import io.micronaut.mqtt.docs.MqttTest
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test

import java.util.concurrent.TimeUnit.SECONDS
import scala.jdk.CollectionConverters.*

class PropertiesSpec extends MqttTest:

  @Test
  def testPublishingAndReceivingProperties(): Unit = withApplication { context =>
    // tag::producer[]
    val productClient = context.getBean(classOf[ProductClient])
    productClient.send("body".getBytes)
    productClient.send("guest", "text/html", "body2".getBytes)
    productClient.send("guest", null, "body3".getBytes)
    // end::producer[]

    val productListener = context.getBean(classOf[ProductListener])
    await().atMost(20, SECONDS).until(() =>
      productListener.messageProperties.asScala.toSet ==
        Set("guest|application/json|myApp", "guest|text/html|myApp", "guest|null|myApp")
    )
  }
