package com.twiggy.order;

import com.twiggy.user.User;
import com.twiggy.user.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;

// Live order status. The status is computed from the clock (see OrderTimeline), so there is no
// event to subscribe to: we look every two seconds and send only when it changed.
@RestController
public class OrderStreamController {

    private static final Logger log = LoggerFactory.getLogger(OrderStreamController.class);
    private static final Duration POLL = Duration.ofSeconds(2);
    private static final Duration MAX_AGE = Duration.ofHours(2);
    // a comment line now and then keeps proxies open and tells us when the browser has gone
    private static final int POLLS_PER_HEARTBEAT = 7;

    private final OrderService orders;
    private final UserService users;

    public OrderStreamController(OrderService orders, UserService users) {
        this.orders = orders;
        this.users = users;
    }

    @GetMapping("/api/orders/{id}/stream")
    public SseEmitter stream(@AuthenticationPrincipal Long userId, @PathVariable String id) {
        User user = users.get(userId);
        // before the stream starts, so someone else's order is a normal 404
        OrderView first = orders.track(user, id);
        SseEmitter emitter = new SseEmitter(MAX_AGE.toMillis());
        Thread.ofVirtual().name("order-stream").start(() -> follow(emitter, user, first));
        return emitter;
    }

    private void follow(SseEmitter emitter, User user, OrderView order) {
        long deadline = System.nanoTime() + MAX_AGE.toNanos();
        try {
            send(emitter, order);
            for (int poll = 1; !isFinished(order) && System.nanoTime() < deadline; poll++) {
                Thread.sleep(POLL);
                OrderView latest = orders.track(user, order.orderId());
                if (!latest.status().equals(order.status())) {
                    send(emitter, latest);
                } else if (poll % POLLS_PER_HEARTBEAT == 0) {
                    emitter.send(SseEmitter.event().comment("ping"));
                }
                order = latest;
            }
            emitter.complete();
        } catch (IOException | IllegalStateException e) {
            log.debug("Order stream for {} closed by the client", order.orderId());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            log.error("Order stream for {} failed", order.orderId(), e);
            emitter.complete();
        }
    }

    private static void send(SseEmitter emitter, OrderView order) throws IOException {
        emitter.send(SseEmitter.event().name("status").data(order, MediaType.APPLICATION_JSON));
    }

    private static boolean isFinished(OrderView order) {
        return order.status().equals(OrderStatus.DELIVERED.name()) || order.status().equals(OrderStatus.CANCELLED.name());
    }
}
