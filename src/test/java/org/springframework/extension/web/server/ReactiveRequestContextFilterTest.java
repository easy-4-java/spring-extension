package org.springframework.extension.web.server;

import org.junit.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.NoSuchElementException;

import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

public class ReactiveRequestContextFilterTest {

    @Test
    public void exposesCurrentExchangeRequestAndResponseToReactiveChain() {
        ServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/context").build());
        WebFilterChain chain = current -> Mono.zip(
                        ReactiveRequestContextHolder.getExchange(),
                        ReactiveRequestContextHolder.getRequest(),
                        ReactiveRequestContextHolder.getResponse())
                .doOnNext(values -> {
                    assertSame(exchange, values.getT1());
                    assertSame(exchange.getRequest(), values.getT2());
                    assertSame(exchange.getResponse(), values.getT3());
                }).then();

        new ReactiveRequestContextFilter().filter(exchange, chain).block(Duration.ofSeconds(5));
    }

    @Test
    public void reusesOneReaderWithoutSharingRequestsAcrossSubscriptions() {
        ServerWebExchange first = MockServerWebExchange.from(MockServerHttpRequest.get("/first").build());
        ServerWebExchange next = MockServerWebExchange.from(MockServerHttpRequest.get("/next").build());
        ReactiveRequestContextFilter filter = new ReactiveRequestContextFilter();
        Mono<ServerWebExchange> reader = ReactiveRequestContextHolder.getExchange();
        WebFilterChain chain = current -> reader.doOnNext(value -> assertSame(current, value)).then();
        Mono<Void> original = filter.filter(first, chain);
        original.then(filter.filter(next, chain)).then(original).block(Duration.ofSeconds(5));
        assertThrows(NoSuchElementException.class, () -> reader.block(Duration.ofSeconds(5)));
    }
}
