package io.micronaut.mqtt.docs.custom.`type`

import io.micronaut.mqtt.docs.MqttTest
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test

import java.util.concurrent.TimeUnit.SECONDS
import scala.jdk.CollectionConverters.*

class ProductInfoSpec extends MqttTest:

  @Test
  def testUsingACustomTypeBinder(): Unit = withApplication { context =>
    // tag::producer[]
    val productClient = context.getBean(classOf[ProductClient])
    productClient.send("body".getBytes, ProductInfo(Some("small"), 10L, true))
    productClient.send("body2".getBytes, ProductInfo(Some("medium"), 20L, true))
    productClient.send("body3".getBytes, ProductInfo(None, 30L, true))
    // end::producer[]

    val productListener = context.getBean(classOf[ProductListener])
    await().atMost(20, SECONDS).until(() =>
      productListener.messages.asScala.toSet == Set(
        ProductInfo(Some("small"), 10L, true), ProductInfo(Some("medium"), 20L, true), ProductInfo(None, 30L, true))
    )
  }
