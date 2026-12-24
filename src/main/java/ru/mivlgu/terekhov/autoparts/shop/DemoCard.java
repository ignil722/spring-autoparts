package ru.mivlgu.terekhov.autoparts.shop;

import java.time.YearMonth;
import org.springframework.http.HttpStatus;
import static ru.mivlgu.terekhov.autoparts.shop.ShopDtos.PaymentRequest;

/** Проверяет только учебные реквизиты. Сервис оплаты получает один код результата. */
record DemoCard(String number, String holder, String expiry, String cvv) {
    PaymentRequest verify() {
        String digits = number == null ? "" : number.replace(" ", "");
        if (!digits.equals("4242424242424242") && !digits.equals("4000000000000002"))
            throw invalid("Выберите одну из двух тестовых карт.");
        if (holder == null || holder.isBlank() || holder.length()>100 || cvv == null || !cvv.matches("[0-9]{3}"))
            throw invalid("Укажите имя и три цифры проверочного кода.");
        if (expiry == null || !expiry.matches("(0[1-9]|1[0-2])/[0-9]{2}") ||
                YearMonth.of(2000+Integer.parseInt(expiry.substring(3)), Integer.parseInt(expiry.substring(0,2)))
                        .isBefore(YearMonth.now(ShopConfiguration.REPORT_ZONE)))
            throw invalid("Проверьте месяц и год окончания срока действия.");
        return new PaymentRequest(digits.endsWith("4242") ? "approve" : "decline");
    }

    private static ShopException invalid(String message) { return new ShopException(HttpStatus.BAD_REQUEST, message); }

    @Override public String toString() { return "DemoCard[скрыто]"; }
}
