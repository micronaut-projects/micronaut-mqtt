package io.micronaut.mqtt.docs.quickstart

import io.micronaut.mqtt.docs.MqttTest
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test

import java.util.concurrent.TimeUnit.SECONDS
import scala.jdk.CollectionConverters.*

class QuickstartSpec extends MqttTest:

  @Test
  def testProductClientAndListener(): Unit = withApplication { context =>
    // tag::producer[]
    val productClient = context.getBean(classOf[ProductClient])
    productClient.send("quickstart".getBytes)
    // end::producer[]

    val productListener = context.getBean(classOf[ProductListener])
    await().atMost(20, SECONDS).until(() => productListener.messages.asScala == Seq("quickstart"))
  }
