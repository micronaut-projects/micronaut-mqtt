package io.micronaut.mqtt.docs.custom.annotation

import io.micronaut.mqtt.docs.MqttTest
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test

import java.util.concurrent.TimeUnit.SECONDS
import scala.jdk.CollectionConverters.*

class CorrelationSpec extends MqttTest:

  @Test
  def testUsingACustomAnnotationBinder(): Unit = withApplication { context =>
    // tag::producer[]
    val productClient = context.getBean(classOf[ProductClient])
    productClient.send("a".getBytes)
    productClient.send("b".getBytes)
    productClient.send("c".getBytes)
    // end::producer[]

    val productListener = context.getBean(classOf[ProductListener])
    await().atMost(20, SECONDS).until(() => productListener.messages.asScala.toSet == Set("a", "b", "c"))
  }
