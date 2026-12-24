package io.micronaut.mqtt.docs.publisher.acknowledge

import io.micronaut.mqtt.docs.MqttTest
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.reactivestreams.{Publisher, Subscriber, Subscription}

import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.TimeUnit.SECONDS
import scala.jdk.CollectionConverters.*

class PublisherAcknowledgeSpec extends MqttTest:

  @Test
  def testPublisherAcknowledgement(): Unit = withApplication { context =>
    val productClient = context.getBean(classOf[ProductClient])
    complete(productClient.sendPublisher("publisher body".getBytes)).get(10, SECONDS)
    productClient.sendFuture("future body".getBytes).get(10, SECONDS)

    val productListener = context.getBean(classOf[ProductListener])
    await().atMost(20, SECONDS).until(() => productListener.messages.asScala.toSet == Set("publisher body", "future body"))
  }

  private def complete(publisher: Publisher[Void]): CompletableFuture[Void] =
    val completed = CompletableFuture[Void]()
    publisher.subscribe(new Subscriber[Void]:
      override def onSubscribe(subscription: Subscription): Unit = subscription.request(1)
      override def onNext(item: Void): Unit = ()
      override def onError(throwable: Throwable): Unit = completed.completeExceptionally(throwable)
      override def onComplete(): Unit = completed.complete(null)
    )
    completed
