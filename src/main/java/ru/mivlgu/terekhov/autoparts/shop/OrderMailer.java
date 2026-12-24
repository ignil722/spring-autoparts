package ru.mivlgu.terekhov.autoparts.shop;

import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Получает событие после фиксации платежа и прикладывает к письму чек из сохранённых строк заказа. */
@Component
class OrderMailer {
    private static final Logger LOG = LoggerFactory.getLogger(OrderMailer.class);
    private final JavaMailSender mail;
    private final String sender;
    private final boolean enabled;

    private final Receipt receipt;

    OrderMailer(Receipt receipt, JavaMailSender mail, @Value("${shop.mail-from}") String sender,
                @Value("${shop.mail-enabled}") boolean enabled) {
        this.mail = mail;
        this.receipt = receipt;
        this.sender = sender;
        this.enabled = enabled;
    }

    @org.springframework.scheduling.annotation.Async
    @TransactionalEventListener
    void orderPaid(OrderService.OrderPaid event) {
        if (!enabled) {
            return;
        }
        var order = event.order();

        String rows = order.rows().stream()
                .map(row -> "%s (%s) × %d — %s ₽".formatted(row.name(), row.sku(), row.quantity(), row.subtotal()))
                .collect(Collectors.joining("\n"));
        try {
            var message = mail.createMimeMessage();
            var helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(sender);
            helper.setTo(event.recipient());
            helper.setSubject("AutoParts Hub — заказ " + order.number() + " оплачен");
            helper.setText("Демонстрационная оплата заказа " + order.number() + " подтверждена.\n\n"
                    + rows + "\n\nИтого: " + order.total() + " ₽\nПолучение: " + order.destination());
            helper.addAttachment("receipt-" + order.number() + ".pdf", new ByteArrayResource(receipt.build(order)), "application/pdf");
            mail.send(message);
            LOG.info("Подтверждение оплаты заказа №{} принято SMTP-сервером", order.id());
        } catch (MailException | java.io.IOException | jakarta.mail.MessagingException failure) {
            LOG.warn("Не удалось отправить подтверждение оплаты заказа №{}", order.id(), failure);
        }
    }
}

