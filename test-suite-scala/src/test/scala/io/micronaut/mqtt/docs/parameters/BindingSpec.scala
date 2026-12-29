package io.micronaut.mqtt.docs.parameters

import io.micronaut.mqtt.docs.MqttTest
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test

import java.util.concurrent.TimeUnit.SECONDS
import scala.jdk.CollectionConverters.*

class BindingSpec extends MqttTest:

  @Test
  def testDynamicBinding(): Unit = withApplication { context =>
    // tag::producer[]
    val productClient = context.getBean(classOf[ProductClient])
    productClient.send("message body".getBytes)
    productClient.send("product/a", "message body2".getBytes)
    productClient.send("product/b", "message body2".getBytes)
    // end::producer[]

    val productListener = context.getBean(classOf[ProductListener])
    await().atMost(20, SECONDS).until(() =>
      productListener.messageLengths.asScala == Seq(12) && productListener.topics.asScala == Seq("product/a", "product/b")
    )
  }
