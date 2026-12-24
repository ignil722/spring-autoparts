"""Перестраивает редактируемые схемы SVG из исходных координат и подписей."""
from html import escape
from math import hypot
from pathlib import Path
import re

DIR = Path(__file__).parent
INK, MUTED, FILL = "#17242b", "#435461", "#edf3f6"


class Figure:
    def __init__(self, width, height, title):
        self.items = [
            f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}">',
            f'<rect width="100%" height="100%" fill="white"/><g font-family="Arial, sans-serif" fill="{INK}">',
        ]
        self.text(width / 2, 45, title, size=28, bold=True, align="middle")

    def text(self, x, y, label, size=18, bold=False, align="start"):
        weight = "700" if bold else "400"
        self.items.append(
            f'<text x="{x}" y="{y}" text-anchor="{align}" font-size="{size}" font-weight="{weight}">{escape(label)}</text>'
        )

    def line(self, points, *, arrow=False, dashed=False):
        coords = " ".join(f"{x},{y}" for x, y in points)
        dash = ' stroke-dasharray="7 6"' if dashed else ""
        self.items.append(f'<polyline points="{coords}" fill="none" stroke="{MUTED}" stroke-width="1.7"{dash}/>')
        if arrow:
            (px, py), (x, y) = points[-2:]
            length = hypot(x-px, y-py)
            dx, dy = (x-px)/length, (y-py)/length
            sides = [(x-11*dx-4*dy, y-11*dy+4*dx), (x-11*dx+4*dy, y-11*dy-4*dx)]
            triangle = " ".join(f"{ax:.1f},{ay:.1f}" for ax, ay in [(x, y), *sides])
            self.items.append(f'<polygon points="{triangle}" fill="{MUTED}"/>')

    def rect(self, x, y, w, h, fill="white", radius=4):
        self.items.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{radius}" fill="{fill}" stroke="{MUTED}"/>')

    def box(self, x, y, w, h, title, fill=FILL, oval=False):
        if oval:
            self.items.append(f'<ellipse cx="{x+w/2}" cy="{y+h/2}" rx="{w/2}" ry="{h/2}" fill="{fill}" stroke="{MUTED}"/>')
        else:
            self.rect(x, y, w, h, fill)
        lines = title.split("\n")
        for i, line in enumerate(lines):
            self.text(x + w / 2, y + h / 2 + 6 + (i - (len(lines) - 1) / 2) * 20,
                      line, size=17, bold=not oval, align="middle")

    def table(self, x, y, w, title, rows):
        height = 38 + 22 * len(rows) + 10
        self.rect(x, y, w, height, radius=0)
        self.rect(x, y, w, 38, fill=FILL, radius=0)
        self.text(x + w / 2, y + 25, title, size=18, bold=True, align="middle")
        for i, row in enumerate(rows):
            self.text(x + 13, y + 59 + 22 * i, row, size=15)

    def save(self, name):
        (DIR / name).write_text("\n".join(self.items + ["</g></svg>", ""]), encoding="utf-8", newline="\n")


def concept():
    f = Figure(1090, 870, "Концептуальная модель AutoParts Hub")
    f.box(460, 92, 175, 55, "Категория")
    f.box(460, 238, 175, 55, "Товар")
    f.box(825, 238, 210, 55, "Движение склада")
    f.box(52, 238, 180, 55, "Корзина")
    f.box(52, 440, 180, 55, "Покупатель")
    f.box(460, 440, 175, 55, "Заказ")
    f.box(825, 440, 210, 55, "Попытка оплаты")
    f.line([(547, 147), (547, 238)])
    f.text(560, 198, "объединяет", size=16)
    f.text(526, 168, "1", size=15); f.text(506, 230, "0..*", size=15)
    f.line([(635, 265), (825, 265)])
    f.text(680, 252, "имеет историю", size=16)
    f.text(643, 285, "1", size=15); f.text(790, 285, "0..*", size=15)
    f.line([(232, 265), (460, 265)])
    f.text(270, 251, "содержит позиции", size=16)
    f.text(244, 285, "0..*", size=15); f.text(420, 285, "0..*", size=15)
    f.line([(142, 293), (142, 440)])
    f.text(154, 368, "пользуется", size=16)
    f.text(123, 315, "1", size=15); f.text(123, 430, "1", size=15)
    f.line([(232, 467), (460, 467)])
    f.text(291, 454, "оформляет", size=16)
    f.text(244, 488, "1", size=15); f.text(422, 488, "0..*", size=15)
    f.line([(635, 467), (825, 467)])
    f.text(658, 454, "имеет попытки", size=16)
    f.text(643, 488, "1", size=15); f.text(786, 488, "0..*", size=15)
    f.line([(547, 293), (547, 440)])
    f.text(562, 365, "включает позиции", size=16)
    f.text(506, 317, "1..*", size=15); f.text(506, 430, "0..*", size=15)
    f.line([(610, 495), (610, 550), (1071, 550), (1071, 266), (1035, 266)])
    f.text(660, 573, "При оплате создаются движения списания", size=16)
    f.text(620, 517, "0..1", size=15); f.text(1037, 252, "0..*", size=15)
    # Вторая проекция повторяет те же сущности, не пересекая линии заказа.
    f.box(52, 670, 180, 55, "Покупатель")
    f.box(460, 604, 175, 55, "Избранное")
    f.box(460, 738, 175, 55, "Вопрос / отзыв")
    f.box(825, 670, 210, 55, "Товар")
    for y, verb, end in [(631,"сохраняет",683),(765,"публикует",711)]:
        f.line([(232,end),(290,end),(290,y),(460,y)])
        f.text(242,end-8,"1",15); f.text(314,y-10,verb,16); f.text(423,y+19,"0..*",15)
        f.line([(635,y),(760,y),(760,end),(825,end)])
        f.text(645,y+19,"0..*",15); f.text(808,end-8,"1",15)
        f.text(646,y-10,"относится к",16)
    f.text(545, 837, "Кратность указана у конца связи. Ассортимент корзины и заказа уточняется через позиции.", size=15, align="middle")
    f.save("01-concept.svg")


def physical():
    f = Figure(1330, 1548, "Физическая модель H2")
    schema = (DIR.parents[1] / "src/main/resources/schema.sql").read_text(encoding="utf-8")
    fields = {}
    for table, body in re.findall(r"create table if not exists (\w+) \(\n(.*?)\n\);", schema, flags=re.S):
        lines = [line.strip().rstrip(",") for line in body.splitlines() if line.strip()]
        fields[table] = [re.sub(r"(?<=bigint) generated by default as identity primary key", " [PK, IDENTITY]", line)
                         .replace("timestamp(6) with time zone", "timestamptz(6)").replace("not null", "NN")
                         .replace("references ", "→ ").replace(" unique", " UQ") for line in lines]
    # Ограничения CHECK вынесены в легенду, чтобы имена и типы помещались в таблицах.
    for table in fields:
        fields[table] = [line.split(" check (")[0] for line in fields[table] if not line.startswith("check (")]
    for table, field in re.findall(r"alter table (\w+) add column if not exists (.+?)(?:\n|;)", schema):
        fields[table].append(field.replace("not null", "NN").replace("default 'Самовывоз'", "").replace("default 'NEW'", ""))
    fields['feedback'][3] = 'rating integer CHECK 1–5'
    fields['demo_version'] = ['code varchar(40) [PK]']
    boxes = {
        "favorite": (32, 1080), "feedback": (471, 1080), "demo_version": (941, 1080),
        "category": (32, 115), "product": (471, 95), "stock_movement": (941, 115),
        "cart": (32, 460), "cart_line": (471, 460), "order_line": (941, 460),
        "shop_user": (32, 760), "shop_order": (471, 760), "payment_attempt": (941, 760),
    }
    w = 352
    routes = [
        [(132,918), (132,1080)],
        [(299,918), (299,1036), (513,1036), (513,1080)],
        [(471,260), (420,260), (420,399), (15,399), (15,1150), (32,1150)],
        [(471,310), (433,310), (433,418), (6,418), (6,1343), (634,1343), (634,1304)],
        [(384, 150), (471, 150)], [(823, 152), (941, 152)],
        [(384, 500), (471, 500)], [(622, 385), (622, 460)],
        [(795, 385), (795, 396), (1099, 396), (1099, 460)],
        [(210, 760), (210, 552)], [(384, 802), (471, 802)], [(823, 802), (941, 802)],
        [(780, 760), (780, 713), (1080, 713), (1080, 684)],
        [(810, 760), (810, 724), (1314, 724), (1314, 245), (1293, 245)],
    ]
    for route in routes:
        f.line(route, arrow=True)
    for name, (x, y) in boxes.items():
        f.table(x, y, w, name, fields[name])
    f.text(32, 1374, "NN — NOT NULL. UQ — UNIQUE. Стрелка направлена от родительской таблицы к зависимой.", size=16)
    f.text(32, 1400, "Индексы — shop_order(user_id, created_at), shop_order(paid_at), stock_movement(product_id, occurred_at).", size=16)
    f.text(32, 1426, "CHECK — цена и сумма заказа > 0, остаток ≥ 0, количество позиции 1–99, изменение остатка ≠ 0.", size=16)
    f.text(32, 1452, "Допустимые роли — CUSTOMER, ADMIN. Статусы заказа — PENDING, PAID. Дата оплаты обязательна для PAID.", size=16)
    f.text(32, 1478, "Причины движения — INITIAL, CORRECTION, SALE. Только SALE ссылается на заказ и уменьшает остаток.", size=16)
    f.text(32, 1504, "Результаты оплаты — APPROVED, DECLINED, UNAVAILABLE. Тип timestamptz(6) — TIMESTAMP(6) WITH TIME ZONE.", size=16)
    f.text(32, 1530, "Этапы выдачи — NEW, READY, COMPLETED, CANCELLED. Индекс feedback(product_id, published, posted_at).", size=16)
    f.save("02-physical.svg")


def classes():
    f = Figure(1540, 720, "UML. Классы и зависимости")
    cols = [37, 339, 641, 943, 1245]
    for x in cols:
        f.line([(x + 130, 216), (x + 130, 312)], arrow=True, dashed=True)
        f.line([(x + 130, 398), (x + 130, 555)], arrow=True, dashed=True)
    f.line([(855, 216), (855, 258), (976, 258), (976, 312)], arrow=True, dashed=True)
    boxes = [
        ("StorefrontController", ["catalog(), product(), register()", "Spring MVC / Thymeleaf"]),
        ("AdminController", ["save(), archive(), export()", "Каталог, склад и отчёты"]),
        ("OrderController", ["add(), checkout(), payment()", "Корзина и заказы"]),
        ("ShopApi", ["catalog(), create(), pay()", "DTO и ответы HTTP"]),
        ("CommunityController", ["post(), inbox(), reply()", "Избранное и обращения"]),
        ("AccountService", ["register(), byEmail()", "Проверка и создание аккаунта"]),
        ("CatalogService", ["create(), edit(), adjust()", "ReportService / ReportExporter"]),
        ("CartService", ["view(), change(), lock()", "Spring Data JPA"]),
        ("OrderService", ["checkout(), pay(), detail()", "Событие OrderPaid → OrderMailer"]),
        ("CommunityService", ["toggle(), write(), answer()", "Оценки, вопросы, ответы"]),
        ("AccountRepository", ["Account / CartRepository", "BCrypt, роли CUSTOMER и ADMIN"]),
        ("ProductRepository", ["CategoryRepository", "StockMovementRepository"]),
        ("CartLineRepository", ["CartRepository", "Cart и CartLine"]),
        ("PurchaseRepository", ["OrderLineRepository", "PaymentAttemptRepository"]),
        ("FeedbackRepository", ["FavoriteRepository", "Feedback и Favorite"]),
    ]
    # Контроллеры имеют несколько зависимостей. Здесь выделены главные пути исполнения.
    for i, (name, rows) in enumerate(boxes):
        f.table(cols[i % 5], [130, 312, 555][i // 5], 260, name, rows)
    f.text(770, 687, "Стрелка — зависимость. Внутри блока приведены основные операции и связанные типы.", size=16, align="middle")
    f.save("03-classes.svg")


def use_cases():
    f = Figure(1170, 735, "UML. Варианты использования")
    f.rect(241, 85, 687, 604, radius=8)
    f.text(584, 116, "AutoParts Hub", size=20, bold=True, align="middle")
    guest = (155, 175); buyer = (155, 409); admin = (1006, 252); smtp = (1006, 638)
    left = [(295, y) for y in (144, 233, 322, 411, 500)]
    right = [(634, y) for y in (144, 233, 322, 411, 500, 594)]
    for p in left[:2]:
        f.line([guest, (p[0], p[1]+28)])
    for p in left:
        f.line([buyer, (p[0], p[1]+28)])
    for p in right[:5]:
        f.line([admin, (p[0]+242, p[1]+28)])
    f.line([(634, 623), (416, 623), (416, 556)], arrow=True, dashed=True)
    f.text(440, 611, "«extend» при успехе", size=16)
    f.line([(876, 622), smtp])
    for (x, y), label in zip(left, ["Просмотреть каталог\nи карточку", "Зарегистрироваться\nи войти", "Избранное, корзина\nи отзывы",
                                   "Оформить заказ\nи открыть историю", "Выполнить тестовую\nоплату"]):
        f.box(x, y, 242, 56, label, fill="white", oval=True)
    for (x, y), label in zip(right, ["Вести каталог", "Вести журнал склада", "Сформировать отчёты\nи экспортировать", "Обработать заказ", "Ответить на вопрос\nили отзыв", "Отправить письмо\nс PDF-чеком"]):
        f.box(x, y, 242, 56, label, fill="white", oval=True)
    f.box(30, 147, 125, 53, "Гость")
    f.box(20, 383, 135, 53, "Покупатель")
    f.box(1006, 220, 151, 64, "Администратор")
    f.box(1006, 611, 151, 54, "SMTP")
    f.save("04-use-cases.svg")


def sequence():
    f = Figure(1160, 905, "UML. Оформление заказа и демонстрационная оплата")
    nodes = [(132, "Покупатель"), (385, "Веб / REST"), (636, "OrderService"), (900, "H2"), (1074, "SMTP")]
    for x, name in nodes:
        f.box(x - 70, 77, 140, 42, name)
        f.line([(x, 119), (x, 864)], dashed=True)

    def step(source, target, y, label, reply=False):
        a, b = nodes[source][0], nodes[target][0]
        f.text((a+b)/2, y-8, label, size=15, align="middle")
        f.line([(a, y), (b, y)], arrow=True, dashed=reply)

    step(0, 1, 164, "Оформить корзину")
    step(1, 2, 208, "checkout(userId, form)")
    step(2, 3, 252, "Блокировки, проверка остатка")
    step(2, 3, 296, "Снимки цен, очистка корзины")
    step(1, 0, 341, "Ожидает оплаты", True)
    step(0, 1, 385, "Подтвердить / проверить отказ")
    step(1, 2, 429, "pay(userId, orderId, result)")
    step(2, 3, 473, "Блокировка заказа владельца")
    f.rect(38, 496, 1097, 334, fill="none", radius=0)
    f.box(38, 496, 60, 30, "alt")
    f.text(146, 518, "Успех при достаточном остатке", size=16)
    step(2, 3, 563, "Списание, попытка и PAID")
    step(3, 2, 609, "Транзакция зафиксирована", True)
    step(2, 4, 654, "После COMMIT — письмо с чеком в фоне")
    step(1, 0, 697, "Оплачен. Скачать PDF", True)
    f.line([(38, 718), (1135, 718)], dashed=True)
    f.text(146, 743, "Отказ или недостаточный остаток", size=16)
    step(2, 3, 777, "Сохранить результат попытки")
    step(1, 0, 818, "Можно повторить оплату", True)
    f.text(580, 883, "Повтор запроса для PAID возвращает сохранённый результат без нового складского движения.", size=16, align="middle")
    f.save("05-sequence.svg")


if __name__ == "__main__":
    concept()
    physical()
    classes()
    use_cases()
    sequence()
