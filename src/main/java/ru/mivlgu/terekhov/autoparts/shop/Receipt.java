package ru.mivlgu.terekhov.autoparts.shop;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import static ru.mivlgu.terekhov.autoparts.shop.ShopDtos.PurchaseView;

/** Формирует учебный чек из снимка заказа. Стоимость из текущего каталога не используется. */
@Component
class Receipt {
    byte[] build(PurchaseView order) throws IOException {
        if (!order.settled() || order.operation()==null) throw ShopException.missing("Нет подтверждённой оплаты");
        try (var doc=new PDDocument(); var bytes=new ByteArrayOutputStream()) {
            var regular=font(doc,"Regular");
            var bold=font(doc,"Bold");
            int offset=0;
            do {
                var page=new PDPage(PDRectangle.A4);
                doc.addPage(page);
                try (var out=new PDPageContentStream(doc,page)) {
                    block(out,0,740,596,102,0x132937);
                    block(out,36,764,5,50,0xFF7428);
                    text(out,bold,52,790,23,"AutoParts Hub",0xffffff);
                    text(out,regular,52,768,11,"Интернет-магазин автозапчастей",0xffffff);
                    text(out,bold,385,788,16,"Чек тестовой оплаты",0xffffff);
                    text(out,regular,385,767,12,order.number(),0xffffff);
                    text(out,bold,36,710,13,"Оплачено   " + order.paid() + "  МСК",0x14624C);
                    text(out,regular,359,710,12,"Операция № " + order.operation(),0x172C39);
                    block(out,36,662,524,29,0xEEF1F4);
                    text(out,bold,45,672,11,"Товар / артикул",0x172C39);
                    text(out,bold,292,672,11,"Кол-во",0x172C39);
                    text(out,bold,371,672,11,"Цена, ₽",0x172C39);
                    text(out,bold,486,672,11,"Сумма, ₽",0x172C39);
                    int y=642;
                    while (offset<order.rows().size()) {
                        var row=order.rows().get(offset);
                        var names=wrap(bold, row.name(), 224);
                        int height=names.size()*14+29;
                        if (y-height<150) break;
                        right(out,regular,321,y,Integer.toString(row.quantity()));
                        right(out,regular,424,y,money(row.price()));
                        right(out,bold,550,y,money(row.subtotal()));
                        for (String line : names) {
                            text(out,bold,45,y,11,line,0x172C39);
                            y-=14;
                        }
                        text(out,regular,45,y,9,row.sku(),0x516575);
                        block(out,36,y-10,524,0.6f,0xCAD3D9);
                        y-=29;
                        offset++;
                    }
                    if (offset==order.rows().size()) {
                        block(out,36,y-42,524,46,0x132937);
                        text(out,bold,48,y-25,17,"Итого",0xFFFFFF);
                        text(out,bold,302,y-25,16,String.format(Locale.forLanguageTag("ru"),"%,.2f ₽",order.total()),0xffffff);
                        text(out,bold,36,y-72,12,"Оплата подтверждена   /   " +
                                ("Самовывоз".equals(order.destination()) ? "Самовывоз" : "Доставка"),0x14624C);
                    }
                    text(out,regular,36,48,11,"Учебный документ. Деньги не списывались. Не является кассовым чеком.",0x516575);
                    text(out,regular,511,48,11,"Стр. " + doc.getNumberOfPages(),0x516575);
                }
            } while (offset<order.rows().size());
            doc.save(bytes);
            return bytes.toByteArray();
        }
    }

    private String money(java.math.BigDecimal amount) {
        return String.format(Locale.forLanguageTag("ru"), "%,.2f", amount);
    }

    // Переносим по границе слова с учётом фактической ширины букв в чеке.
    private java.util.List<String> wrap(PDType0Font font, String name, int width) throws IOException {
        var lines = new java.util.ArrayList<String>();
        String remaining = printable(font, name).strip();
        while (font.getStringWidth(remaining) * 0.011f > width) {
            int end = 1;
            while (end < remaining.length() && font.getStringWidth(remaining.substring(0,end+1)) * 0.011f <= width) end++;
            int split = remaining.lastIndexOf(' ', end);
            if (split <= 0) split = end;
            lines.add(remaining.substring(0, split));
            remaining = remaining.substring(split).stripLeading();
        }
        lines.add(remaining);
        return lines;
    }

    private PDType0Font font(PDDocument doc,String name) throws IOException {
        try(var stream=new ClassPathResource("static/fonts/PTSans-"+name+".ttf").getInputStream()) {
            return PDType0Font.load(doc,stream);
        }
    }

    private void block(PDPageContentStream c,float x,float y,float w,float h,int color) throws IOException {
        c.setNonStrokingColor(new java.awt.Color(color));
        c.addRect(x,y,w,h);
        c.fill();
    }

    private void right(PDPageContentStream c,PDType0Font f,int x,int y,String value) throws IOException {
        text(c,f,x-f.getStringWidth(value)*0.011f,y,11,value,0x172C39);
    }

    private void text(PDPageContentStream c,PDType0Font f,float x,float y,int size,String value,int color) throws IOException {
        c.beginText();
        c.setFont(f,size);
        c.setNonStrokingColor(new java.awt.Color(color));
        c.newLineAtOffset(x,y);
        c.showText(printable(f,value));
        c.endText();
    }

    private String printable(PDType0Font f, String value) throws IOException {
        var printable=new StringBuilder();
        for(int ch : value.codePoints().toArray()) {
            try { f.encode(Character.toString(ch)); printable.appendCodePoint(ch); }
            catch (IllegalArgumentException ex) { printable.append('?'); }
        }
        return printable.toString();
    }
}
