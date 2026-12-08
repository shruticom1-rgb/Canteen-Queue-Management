const user = localStorage.getItem('canteenUsername') || 'Guest';
const ordersList = document.getElementById('orders-list');
const totalBill = document.getElementById('total-bill');
const checkoutDialog = document.getElementById('checkout-dialog');
const checkoutForm = document.getElementById('checkout-form');
const upiFields = document.getElementById('upi-fields');
const cardFields = document.getElementById('card-fields');
const cashNote = document.getElementById('cash-note');
const checkoutError = document.getElementById('checkout-error');
const checkoutSubmit = checkoutForm.querySelector('[type="submit"]');
let activeCheckout = null;

document.getElementById('user-name').textContent = 'Hi, ' + user;

function updatePayment(orderToken, method) {
  const all = JSON.parse(localStorage.getItem('canteenOrders') || '[]');
  const updated = all.map(order =>
    order.username === user && String(order.token) === String(orderToken)
      ? { ...order, payment: method }
      : order
  );
  localStorage.setItem('canteenOrders', JSON.stringify(updated));
  render();
}

function openCheckout(orderToken, method, amount) {
  activeCheckout = { orderToken, method, amount };
  checkoutForm.reset();
  checkoutError.hidden = true;
  checkoutError.textContent = '';
  document.getElementById('card-expiry').min = new Date().toISOString().slice(0, 7);
  upiFields.hidden = method !== 'UPI';
  cardFields.hidden = method !== 'Card';
  cashNote.hidden = method !== 'Cash';
  checkoutDialog.showModal();
}

async function completePayment() {
  if (!activeCheckout) return;

  checkoutSubmit.disabled = true;
  checkoutSubmit.textContent = 'Saving payment...';
  checkoutError.hidden = true;

  try {
    const response = await fetch('api/payments/confirm', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        email: localStorage.getItem('canteenUserEmail') || '',
        token: activeCheckout.orderToken,
        method: activeCheckout.method,
        amount: String(activeCheckout.amount)
      })
    });
    const result = await response.json();

    if (!response.ok || !result.success) {
      throw new Error(result.message || 'Could not save the payment record.');
    }

    const all = JSON.parse(localStorage.getItem('canteenOrders') || '[]');
    const updated = all.map(order =>
      order.username === user && String(order.token) === String(activeCheckout.orderToken)
        ? { ...order, payment: activeCheckout.method, status: 'Paid' }
        : order
    );
    localStorage.setItem('canteenOrders', JSON.stringify(updated));
    activeCheckout = null;
    checkoutDialog.close();
    window.location.href = 'queue-status.html';
  } catch (error) {
    checkoutError.textContent = error instanceof Error
      ? error.message
      : 'Could not save the payment record. Please try again.';
    checkoutError.hidden = false;
  } finally {
    checkoutSubmit.disabled = false;
    checkoutSubmit.textContent = 'Confirm demo payment';
  }
}

function render() {
  const all = JSON.parse(localStorage.getItem('canteenOrders') || '[]');
  const grouped = new Map();

  all.forEach(order => {
    if (order.username !== user) return;

    const key = String(order.token);
    if (!grouped.has(key)) {
      grouped.set(key, {
        ...order,
        items: [...(order.items || [])],
        total: Number(order.total || 0)
      });
    } else {
      const existing = grouped.get(key);
      existing.items = [...(existing.items || []), ...(order.items || [])];
      existing.total = Number(existing.total || 0) + Number(order.total || 0);
      existing.createdAt = existing.createdAt || order.createdAt;
      existing.status = existing.status || order.status || 'Pending';
    }
  });

  const orders = [...grouped.values()];
  const bill = orders.reduce((sum, order) => sum + Number(order.total || 0), 0);
  totalBill.textContent = '₹' + bill;

  ordersList.innerHTML = orders.length
    ? orders.map(order => {
        const status = order.status || 'Pending';
        const normalizedStatus = status.toLowerCase();
        const statusClass = status === 'Pending'
          ? 'status--pending'
          : ['paid', 'completed', 'complete', 'confirmed'].includes(normalizedStatus)
            ? 'status--complete'
            : 'status--other';
        const token = order.token != null && String(order.token) !== 'undefined'
          ? '#' + order.token
          : '';
        const payment = order.payment || 'Cash';

        return `<article class="order-card">
          <div class="order-top">
            <span class="section-label">Booking summary</span>
          </div>
          <div class="order-body">
            <section class="order-section">
              <span class="section-label">Booking details</span>
              <p class="token">Queue Token ${token}</p>
              <time class="booking-date">${new Date(order.createdAt).toLocaleString()}</time>
              ${status === 'Pending'
                ? `<button class="cancel-order" type="button" data-token="${order.token}">Cancel Order</button>`
                : ''}
            </section>
            <section class="order-section">
              <span class="section-label">Ordered items</span>
              <ul class="items-list">
                ${(order.items || []).map(item => `<li>
                  <span>${item.name}</span>
                  <span class="item-quantity">× ${item.quantity}</span>
                </li>`).join('')}
              </ul>
            </section>
            <section class="order-section payment-section">
              <div class="payment-status">
                <span class="section-label">Payment</span>
                <span class="status ${statusClass}">${status}</span>
              </div>
              <div class="payment-box">
                <label class="section-label" for="payment-${order.token}">Payment Option</label>
                <select id="payment-${order.token}" data-payment-token="${order.token}">
                  <option value="Cash" ${payment === 'Cash' ? 'selected' : ''}>Cash</option>
                  <option value="UPI" ${payment === 'UPI' ? 'selected' : ''}>UPI</option>
                  <option value="Card" ${payment === 'Card' ? 'selected' : ''}>Card</option>
                </select>
              </div>
              <div class="price-row">
                <span class="total-label">Total</span>
                <strong class="order-total">₹${order.total}</strong>
              </div>
              ${status === 'Pending'
                ? `<button class="pay-order" type="button" data-token="${order.token}" data-amount="${order.total}" data-payment-method="${payment}">Pay</button>`
                : ''}
            </section>
          </div>
        </article>`;
      }).join('')
    : '<div class="empty-orders">No orders yet. <a href="menu.html">Browse menu</a></div>';
}

ordersList.addEventListener('change', event => {
  const select = event.target.closest('[data-payment-token]');
  if (select) updatePayment(select.dataset.paymentToken, select.value);
});

ordersList.addEventListener('click', event => {
  const button = event.target.closest('.cancel-order');
  if (button) {
    if (confirm('Cancel this order?')) {
      const all = JSON.parse(localStorage.getItem('canteenOrders') || '[]');
      const remaining = all.filter(order =>
        !(order.username === user && String(order.token) === button.dataset.token)
      );
      localStorage.setItem('canteenOrders', JSON.stringify(remaining));
      render();
    }
    return;
  }

  const payButton = event.target.closest('.pay-order');
  if (!payButton) return;

  openCheckout(
    payButton.dataset.token,
    payButton.dataset.paymentMethod,
    Number(payButton.dataset.amount)
  );
});

checkoutForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (!activeCheckout) return;

  if (activeCheckout.method === 'UPI' && !document.getElementById('upi-id').reportValidity()) return;
  if (activeCheckout.method === 'Card') {
    const cardInputs = [
      document.getElementById('card-number'),
      document.getElementById('card-expiry'),
      document.getElementById('card-cvv')
    ];
    if (!cardInputs.every(input => input.reportValidity())) return;
  }

  await completePayment();
});

checkoutDialog.addEventListener('click', event => {
  if (event.target.closest('[data-close-checkout]')) checkoutDialog.close();
});

checkoutDialog.addEventListener('close', () => {
  activeCheckout = null;
  checkoutForm.reset();
  checkoutError.hidden = true;
  checkoutError.textContent = '';
});

render();
