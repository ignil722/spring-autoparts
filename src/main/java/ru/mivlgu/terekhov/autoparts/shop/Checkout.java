package ru.mivlgu.terekhov.autoparts.shop;

import java.util.Arrays;
import org.springframework.http.HttpStatus;

/** Входные данные для выбора самовывоза или доставки. */
public record Checkout(String method, String address, String house, String apartment, boolean privateHouse) {
    private static final String NUMBER = "[1-9][0-9]*[\\p{L}]?(?:[/-][1-9][0-9]*[\\p{L}]?)?";
    private static final String HOUSE = NUMBER + "(?:\\s*(?:к(?:орпус)?|стр(?:оение)?)\\.?\\s*" + NUMBER + ")?";
    private static final String REGION = "(?iu)^(республика|респ\\.?|ао)\\s.*|.*\\s(область|обл\\.?|край|округ|ао|республика)$";

    static Checkout pickup() { return new Checkout("pickup", "", "", "", false); }

    String destination() {
        if ("pickup".equals(method)) return "Самовывоз";
        if (!"delivery".equals(method)) throw invalid("Выберите способ получения.");
        String place = address == null ? "" : address.strip().replaceFirst("[, ]+$", "");
        String[] parts = place.split("\\s*,\\s*", -1);
        if (place.length()>240 || parts.length < 2 || parts.length > 3
                || parts[parts.length-2].matches(REGION)
                || Arrays.stream(parts).anyMatch(s -> s.codePoints().filter(Character::isLetter).count()<2)
                || parts[parts.length-1].matches("(?iu)ул\\.?|улица|переулок|проспект")) {
            throw invalid("Укажите населённый пункт и улицу через запятую.");
        }
        if (house == null || house.length()>24 || !house.strip().matches("(?iu)" + HOUSE))
            throw invalid("Проверьте номер дома.");
        if (!privateHouse && (apartment == null || apartment.length()>16 || !apartment.strip().matches(NUMBER)))
            throw invalid("Введите номер квартиры или отметьте «Частный дом».");
        return String.join(", ", parts) + ", д. " + house.strip() + (privateHouse ? "" : ", кв. " + apartment.strip());
    }

    private static ShopException invalid(String reason) {
        return new ShopException(HttpStatus.BAD_REQUEST, "Адрес доставки заполнен не полностью. " + reason);
    }
}
