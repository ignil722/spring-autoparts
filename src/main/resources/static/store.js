// Список товаров и корзина работают и без JavaScript через обычные формы.
(() => {
    const filters = document.querySelector('#filters');
    if (filters) {
        const panel = document.querySelector('#moreFilters');
        const toggle = document.querySelector('[data-filters]');
        toggle.setAttribute('aria-expanded', String(!panel.hidden));
        toggle.onclick = () => {
            panel.hidden = !panel.hidden;
            toggle.setAttribute('aria-expanded', String(!panel.hidden));
        };
        document.querySelectorAll('.chips input,[data-sort]').forEach(el => {
            el.onchange = () => filters.requestSubmit();
        });
        const min = filters.elements.min, max = filters.elements.max;
        min.oninput = max.oninput = () => max.setCustomValidity(
            max.value && min.value && max.valueAsNumber < min.valueAsNumber ? 'Верхняя граница меньше нижней.' : '');
    }

    let timer;
    function notify(text) {
        const box = document.querySelector('#notice');
        box.textContent = text;
        box.hidden = false;
        clearTimeout(timer);
        timer = setTimeout(() => box.hidden = true, 2500);
    }
    document.querySelectorAll('form[data-action]').forEach(form => form.onsubmit = async event => {
        event.preventDefault();
        const kind = form.dataset.action;
        const btn = form.querySelector('button');
        const endpoint = kind==='cart' ? form.action.replace('/cart/add/', '/cart/quick/') : form.action;
        btn.disabled = true;
        try {
            const response = await fetch(endpoint, {method:'POST', body:new FormData(form), headers:{'X-Shop':'inline'}});
            if(response.redirected) { location.assign(response.url); return; }
            if (!response.headers.get('Content-Type')?.includes('application/json')) {
                notify('Обновите страницу и повторите действие.');
                return;
            }
            const result = await response.json();
            if (!response.ok) { notify(result.message || 'Не удалось сохранить изменение'); return; }
            document.querySelector('[data-count="'+kind+'"]').textContent = result.count;
            if (kind==='heart') {
                btn.setAttribute('aria-pressed',String(result.saved));
                if (!result.saved && location.pathname==='/wishlist') {
                    const position = scrollY;
                    form.closest('article').remove();
                    const n = document.querySelector('.tally');
                    n.textContent = Number(n.textContent)-1;
                    if(!document.querySelector('.catalog-card')) location.replace('/wishlist');
                    else window.scrollTo(0,position);
                }
                notify(result.saved?'Товар в избранном':'Товар удалён из избранного');
            } else notify('Товар добавлен в корзину');
        } catch { notify('Нет связи с магазином. Обновите страницу.'); }
        finally { btn.disabled = false; }
    });

    document.querySelectorAll('[data-confirm]').forEach(b=>b.onclick=()=>window.confirm(b.dataset.confirm));
    const checkout = document.querySelector('#checkout');
    if (checkout) {
        const fields=checkout.elements, area=document.querySelector('#delivery-fields');
        function update() {
            const delivery = fields.method.value==='delivery';
            area.hidden = area.disabled = !delivery;
            document.querySelector('#pickup').hidden = delivery;
            fields.address.required = fields.house.required = delivery;
            fields.apartment.disabled = fields.privateHouse.checked;
            fields.apartment.required = delivery && !fields.privateHouse.checked;
        }
        fields.method.onchange = fields.privateHouse.onchange = update;
        fields.house.pattern = '[1-9].*';
        fields.apartment.pattern = '[1-9].*';
        update();
    }
    const card = document.querySelector('#payment');
    if (card) {
        card.querySelectorAll('[data-card]').forEach(button => button.onclick = () => {
            card.elements.number.value = button.dataset.card==='4242' ? '4242 4242 4242 4242':'4000 0000 0000 0002';
            card.elements.holder.value = 'TEST CUSTOMER';
            card.elements.expiry.value = '12/' + String(new Date().getFullYear()+4).slice(-2);
            card.elements.cvv.value = '123';
        });
    }
    const receipt = document.querySelector('#receipt[data-download="true"]');
    if (receipt) window.addEventListener('load', () => {
        // Отдельная загрузка не прерывает открытие страницы оплаченного заказа.
        const frame = document.createElement('iframe');
        frame.hidden = true;
        frame.src = receipt.href;
        document.body.append(frame);
    }, {once:true});
})();
