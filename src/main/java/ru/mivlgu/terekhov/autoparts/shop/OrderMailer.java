package ru.mivlgu.terekhov.autoparts.shop;

import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class OrderMailer {
    private static final Logger LOG = LoggerFactory.getLogger(OrderMailer.class);
    private final JavaMailSender mail;
    private final String sender;
    private final boolean enabled;

    OrderMailer(JavaMailSender mail, @Value("${shop.mail-from}") String sender,
                @Value("${shop.mail-enabled}") boolean enabled) {
        this.mail = mail;
        this.sender = sender;
        this.enabled = enabled;
    }

    @TransactionalEventListener
    void orderPaid(OrderService.OrderPaid event) {
        if (!enabled) {
            return;
        }
        var order = event.order();
        var message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(event.recipient());
        message.setSubject("AutoParts Hub — заказ №" + order.id() + " оплачен");
        String rows = order.rows().stream()
                .map(row -> "%s (%s) × %d — %s ₽".formatted(row.name(), row.sku(), row.quantity(), row.subtotal()))
                .collect(Collectors.joining("\n"));
        message.setText("Демонстрационная оплата заказа №" + order.id() + " подтверждена.\n\n"
                + rows + "\n\nИтого: " + order.total() + " ₽");
        try {
            mail.send(message);
            LOG.info("Подтверждение оплаты заказа №{} принято SMTP-сервером", order.id());
        } catch (MailException failure) {
            LOG.warn("Не удалось отправить подтверждение оплаты заказа №{}", order.id(), failure);
        }
    }
}

