package com.twiggy.agent;

import com.twiggy.guardrail.InjectionDetector;
import com.twiggy.order.OrderService;
import com.twiggy.order.OrderView;
import com.twiggy.user.User;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

// Fills genie/system-prompt.md with what Genie should know before the user says a word.
@Component
class SystemPrompt {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("EEEE, HH:mm", Locale.ENGLISH);

    private final OrderService orders;
    private final Clock clock;
    private final String template;

    SystemPrompt(OrderService orders, Clock clock) throws IOException {
        this.orders = orders;
        this.clock = clock;
        this.template = new ClassPathResource("genie/system-prompt.md").getContentAsString(StandardCharsets.UTF_8);
    }

    String render(User user) {
        ZonedDateTime now = Instant.now(clock).atZone(IST);
        String profile = """
                - Name: %s
                - Diet: %s
                - Allergens: %s
                - City: %s
                - Delivery address: %s
                - Usual budget per order: %s""".formatted(
                oneLine(user.getName()), user.getDiet().code(),
                user.getAllergens().isEmpty() ? "none" : String.join(", ", user.getAllergens()),
                user.getCity(), oneLine(user.getAddress()),
                user.getDefaultBudget() == null ? "not set" : "₹" + user.getDefaultBudget());

        // the user's own text goes in last, so it cannot contain a placeholder that gets filled
        return template
                .replace("{now}", TIME.format(now) + " IST (" + mealSlot(now.getHour()) + ")")
                .replace("{recent_orders}", recentOrders(user))
                .replace("{profile}", profile);
    }

    static String mealSlot(int hour) {
        if (hour >= 5 && hour < 11) return "breakfast time";
        if (hour >= 11 && hour < 16) return "lunch time";
        if (hour >= 16 && hour < 19) return "evening snack time";
        if (hour >= 19 && hour < 23) return "dinner time";
        return "late night";
    }

    private String recentOrders(User user) {
        List<OrderView> recent = orders.recent(user).stream().limit(3).toList();
        if (recent.isEmpty()) return "none yet";
        return recent.stream()
                .map(o -> "- " + o.orderId() + " at " + name(o.restaurantName()) + " (" + o.restaurantId() + "): "
                        + o.items().stream()
                        .map(i -> i.quantity() + " x " + name(i.name()) + " (" + i.dishId() + ")")
                        .collect(Collectors.joining(", "))
                        + ", ₹" + o.total() + ", " + o.status())
                .collect(Collectors.joining("\n"));
    }

    // restaurant and dish names are written by restaurants, and this is the system prompt
    private static String name(String text) {
        return oneLine(InjectionDetector.clean(text));
    }

    private static String oneLine(String text) {
        return text.replaceAll("\\s+", " ").trim();
    }
}
