import { Property } from "java:io.micronaut.context.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { eventually } from "../../Eventually";
import { ProductClient } from "./ProductClient";
import { ProductInfo } from "./ProductInfo";
import { ProductListener } from "./ProductListener";

@MicronautTest({ environments: ["mqtt"] })
@Property({ name: "spec.name", value: "ProductInfoSpec" })
export class ProductInfoSpec {
    @Inject private readonly productClient!: ProductClient;

    @Inject private readonly productListener!: ProductListener;

    @Test
    async testUsingACustomTypeBinder(): Promise<void> {
        const { productClient, productListener } = this;
        const body = new TextEncoder();
        // tag::producer[]
        await productClient.send(body.encode("body"), new ProductInfo("small", 10, true));
        await productClient.send(body.encode("body2"), new ProductInfo("medium", 20, true));
        await productClient.send(body.encode("body3"), new ProductInfo(null, 30, true));
        // end::producer[]

        await eventually(() => productListener.messages.length === 3);
        Assertions.assertEquals(
            "medium|20|true,null|30|true,small|10|true",
            productListener.messages.map(info => `${info.size}|${info.count}|${info.sealed}`).sort().join()
        );
        Assertions.assertNull(productListener.messages.find(info => info.count === 30)?.size);
    }
}
