const foods = [
  { id: 1, name: 'Veg Burger', price: 80, icon: '🍔', image: 'https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=400&q=85', description: 'Crispy patty and fresh lettuce' },
  { id: 2, name: 'Cheese Pizza', price: 120, icon: '🍕', image: 'https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=400&q=85', description: 'Golden crust and melted cheese' },
  { id: 4, name: 'Pasta Arrabbiata', price: 100, icon: '🍝', image: 'https://tastesbetterfromscratch.com/wp-content/uploads/2020/03/Penne-Arrabbiata-1-2-500x500.jpg', description: 'Penne in spicy tomato sauce' },
  { id: 8, name: 'Masala Dosa', price: 90, icon: '🥞', image: 'https://static.vecteezy.com/system/resources/thumbnails/059/003/524/small/a-large-dosa-on-a-white-plate-photo.jpg', description: 'Crisp dosa with potato masala' },
  { id: 9, name: 'Samosa Plate', price: 45, icon: '🥟', image: 'https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=400&q=85', description: 'Golden samosas with chutney' },
  { id: 6, name: 'Cold Coffee', price: 50, icon: '☕', image: 'https://jalojog.com/wp-content/uploads/2024/04/Cold_Coffee.jpg', description: 'Chilled creamy coffee' }
];
const cart = new Map();
const orderItems = document.getElementById('order-items');
const summaryItems = document.getElementById('summary-items');
const itemCount = document.getElementById('item-count');
const subtotal = document.getElementById('subtotal');
const total = document.getElementById('total');
const placeOrderButton = document.getElementById('place-order-button');
const orderMessage = document.getElementById('order-message');

document.getElementById('user-name').textContent = `Hi, ${localStorage.getItem('canteenUsername') || 'Guest'}`;

function render() {
  let count = 0;
  let amount = 0;
  orderItems.innerHTML = foods.map((food) => {
    const quantity = cart.get(food.id) || 0;
    count += quantity;
    amount += quantity * food.price;
    return `<article class="order-item"><div class="item-image"><img src="${food.image}" alt="${food.name}" onerror="this.style.display='none'; this.parentElement.textContent='${food.icon}';"></div><div class="item-info"><h3>${food.name}</h3><p>${food.description}</p></div><div><div class="item-price">₹${food.price}</div><div class="quantity-controls"><button data-id="${food.id}" data-change="-1">−</button><span class="quantity">${quantity}</span><button data-id="${food.id}" data-change="1">+</button></div></div></article>`;
  }).join('');

  const selected = [...cart.entries()].filter(([, quantity]) => quantity > 0);
  summaryItems.innerHTML = selected.length ? selected.map(([id, quantity]) => {
    const food = foods.find((item) => item.id === id);
    return `<div class="summary-line"><span>${food.name} × ${quantity}</span><strong>₹${food.price * quantity}</strong></div>`;
  }).join('') : '<p class="empty-summary">Your order is empty.</p>';
  itemCount.textContent = `${count} item${count === 1 ? '' : 's'}`;
  subtotal.textContent = `₹${amount}`;
  total.textContent = `₹${amount}`;
  placeOrderButton.disabled = count === 0;

  orderItems.querySelectorAll('[data-change]').forEach((button) => button.addEventListener('click', () => {
    const id = Number(button.dataset.id);
    const next = (cart.get(id) || 0) + Number(button.dataset.change);
    if (next > 0) cart.set(id, next); else cart.delete(id);
    render();
  }));
}

placeOrderButton.addEventListener('click', async () => {
  placeOrderButton.disabled = true;
  orderMessage.textContent = 'Placing your order...';
  try {
    const email = localStorage.getItem('canteenUserEmail') || '';
    const response = await fetch('api/queue/ticket', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({ email })
    });
    const result = await response.json();
    if (!response.ok || result.persisted !== true || !Number.isInteger(Number(result.ticketNumber))) {
      throw new Error(
        result.message || 'The queue could not save this booking. Your order was not placed; please retry.'
      );
    }

    orderMessage.textContent = `Order placed successfully! Your queue token is #${result.ticketNumber}.`;
    cart.clear();
    render();
  } catch (error) {
    orderMessage.textContent = error instanceof Error
      ? error.message
      : 'Unable to save the booking. Please try again.';
    placeOrderButton.disabled = false;
  }
});

render();
