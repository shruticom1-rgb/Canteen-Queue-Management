const foods = [
  { id: 1, name: 'Veg Burger', category: 'meals', price: 80, icon: '🍔', image: 'https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=900&q=90', description: 'Crispy patty and fresh lettuce' },
  { id: 2, name: 'Cheese Pizza', category: 'meals', price: 120, icon: '🍕', image: 'https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=900&q=90', description: 'Golden crust and melted cheese' },
  { id: 3, name: 'Veg Sandwich', category: 'snacks', price: 60, icon: '🥪', image: 'https://images.unsplash.com/photo-1528735602780-2552fd46c7af?auto=format&fit=crop&w=900&q=90', description: 'Toasted bread and vegetables' },
  { id: 4, name: 'Pasta Arrabbiata', category: 'meals', price: 100, icon: '🍝', image: 'https://tastesbetterfromscratch.com/wp-content/uploads/2020/03/Penne-Arrabbiata-1-2-500x500.jpg', description: 'Penne in spicy tomato sauce' },
  { id: 5, name: 'French Fries', category: 'snacks', price: 50, icon: '🍟', image: 'https://images.unsplash.com/photo-1573080496219-bb080dd4f877?auto=format&fit=crop&w=900&q=90', description: 'Hot crispy fries' },
  { id: 6, name: 'Cold Coffee', category: 'drinks', price: 50, icon: '☕', image: 'https://jalojog.com/wp-content/uploads/2024/04/Cold_Coffee.jpg', description: 'Chilled creamy coffee' },
  { id: 7, name: 'Paneer Rice Bowl', category: 'meals', price: 110, icon: '🍚', image: 'https://images.unsplash.com/photo-1512058564366-18510be2db19?auto=format&fit=crop&w=900&q=90', description: 'Rice, paneer and vegetables' },
  { id: 8, name: 'Masala Dosa', category: 'meals', price: 90, icon: '🥞', image: 'https://static.vecteezy.com/system/resources/thumbnails/059/003/524/small/a-large-dosa-on-a-white-plate-photo.jpg', description: 'Crisp dosa with potato masala' },
  { id: 9, name: 'Samosa Plate', category: 'snacks', price: 45, icon: '🥟', image: 'https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=900&q=90', description: 'Golden samosas with chutney' },
  { id: 10, name: 'Chocolate Brownie', category: 'snacks', price: 70, icon: '🍰', image: 'https://www.oetker.in/assets/recipes/assets/9a89b75f976642dcab8ae407e2f4344e/1272x764/chocolate-brownie.webp', description: 'Rich chocolate brownie' },
  { id: 11, name: 'Mango Shake', category: 'drinks', price: 65, icon: '🥭', image: 'https://www.sharmispassions.com/wp-content/uploads/2022/05/mango-milkshake2.jpg', description: 'Creamy mango shake' },
  { id: 12, name: 'Fresh Lime Soda', category: 'drinks', price: 40, icon: '🍋', image: 'https://araizrasoi.com/wp-content/uploads/2024/06/118.webp', description: 'Refreshing lime soda' }
];

const foodGrid = document.getElementById('food-grid');
const orderTray = document.getElementById('order-tray');
const orderItems = document.getElementById('order-items');
const cartCount = document.getElementById('cart-count');
const orderTotal = document.getElementById('order-total');
const placeOrderButton = document.getElementById('place-order');
const orderMessage = document.getElementById('order-message');
const cart = new Map(JSON.parse(localStorage.getItem('canteenCart') || '[]'));
let activeCategory = 'all';
let bookingInProgress = false;

function saveCart() {
  localStorage.setItem('canteenCart', JSON.stringify([...cart.entries()]));
}

function renderFoods() {
  const searchTerm = document.getElementById('search-input').value.toLowerCase();
  const visibleFoods = foods.filter((food) => {
    const categoryMatches = activeCategory === 'all' || food.category === activeCategory;
    const searchMatches = `${food.name} ${food.description}`.toLowerCase().includes(searchTerm);
    return categoryMatches && searchMatches;
  });

  foodGrid.innerHTML = visibleFoods.map((food) => `
    <article class="food-card">
      <div class="food-image"><img src="${food.image}" alt="${food.name}" onerror="this.style.display='none';this.parentElement.textContent='${food.icon}'"></div>
      <div class="food-content"><div class="food-top"><h3 class="food-name">${food.name}</h3><b class="food-price">₹${food.price}</b></div><p class="food-description">${food.description}</p><button class="add-button" data-food-id="${food.id}">+ Add</button></div>
    </article>`).join('') || '<p>No matching food items.</p>';

  foodGrid.querySelectorAll('.add-button').forEach((button) => {
    button.addEventListener('click', () => addToCart(Number(button.dataset.foodId)));
  });
}

function addToCart(foodId) {
  cart.set(foodId, (cart.get(foodId) || 0) + 1);
  saveCart();
  renderCart();
  orderTray.classList.add('open', 'has-items');
}

function renderCart() {
  let itemCount = 0;
  let total = 0;
  const lines = [...cart.entries()].map(([foodId, quantity]) => {
    const food = foods.find((item) => item.id === foodId);
    itemCount += quantity;
    total += food.price * quantity;
    return `<div class="order-line"><b>${food.name}</b><span class="quantity-controls"><button data-food-id="${food.id}" data-change="-1">−</button>${quantity}<button data-food-id="${food.id}" data-change="1">+</button></span><strong>₹${food.price * quantity}</strong></div>`;
  });

  orderItems.innerHTML = lines.join('') || '<p>Your cart is empty.</p>';
  cartCount.textContent = itemCount;
  orderTotal.textContent = `₹${total}`;
  placeOrderButton.disabled = itemCount === 0;

  orderItems.querySelectorAll('[data-change]').forEach((button) => {
    button.addEventListener('click', () => {
      const foodId = Number(button.dataset.foodId);
      const nextQuantity = (cart.get(foodId) || 0) + Number(button.dataset.change);
      if (nextQuantity > 0) cart.set(foodId, nextQuantity); else cart.delete(foodId);
      saveCart();
      renderCart();
    });
  });
}

async function placeCartOrder() {
  if (bookingInProgress || cart.size === 0) return;
  bookingInProgress = true;
  placeOrderButton.disabled = true;
  orderMessage.textContent = 'Placing one order for all selected items...';

  const orderedItems = [...cart.entries()].map(([foodId, quantity]) => {
    const food = foods.find((item) => item.id === foodId);
    return { name: food.name, quantity, price: food.price };
  });
  const total = orderedItems.reduce((sum, item) => sum + item.price * item.quantity, 0);
  const username = localStorage.getItem('canteenUsername') || 'Guest';

  try {
    const email = localStorage.getItem('canteenUserEmail') || '';
    const response = await fetch('api/queue/ticket', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({ email })
    });

    let result = {};
    try {
      result = await response.json();
    } catch (error) {
      throw new Error('The server returned an invalid booking response. Your order was not saved.');
    }

    if (!response.ok) {
      throw new Error(result.message || 'The server could not save your booking.');
    }
    if (result.persisted !== true || !Number.isInteger(Number(result.ticketNumber))) {
      throw new Error(
        result.message || 'The queue could not save this booking. Your order was not placed; please retry.'
      );
    }

    const savedOrders = JSON.parse(localStorage.getItem('canteenOrders') || '[]');
    const ticketNumber = Number(result.ticketNumber);
    const existingOrder = savedOrders.find((order) => order.username === username && (order.status || 'Pending') === 'Pending');
    const orders = savedOrders;

    if (existingOrder) {
      const mergedItems = [...(existingOrder.items || []), ...orderedItems];
      const mergedMap = new Map();
      mergedItems.forEach((item) => {
        const key = `${item.name}|${item.price}`;
        const existingItem = mergedMap.get(key) || { ...item, quantity: 0 };
        existingItem.quantity += Number(item.quantity || 0);
        mergedMap.set(key, existingItem);
      });
      const combinedItems = [...mergedMap.values()].map((item) => ({
        name: item.name,
        quantity: item.quantity,
        price: item.price
      }));
      const updatedTotal = combinedItems.reduce((sum, item) => sum + item.price * item.quantity, 0);

      const updatedOrders = orders.map((order) => order.username === username && (order.status || 'Pending') === 'Pending'
        ? { ...order, token: Number(existingOrder.token || ticketNumber), items: combinedItems, total: updatedTotal, status: 'Pending', createdAt: order.createdAt || new Date().toISOString() }
        : order
      );
      localStorage.setItem('canteenOrders', JSON.stringify(updatedOrders));
      cart.clear();
      saveCart();
      renderCart();
      orderMessage.textContent = `All selected items booked with one token: #${Number(existingOrder.token || ticketNumber)}`;
    } else {
      orders.unshift({
        token: ticketNumber,
        username,
        items: orderedItems,
        total,
        status: 'Pending',
        createdAt: new Date().toISOString(),
        payment: 'Cash'
      });
      localStorage.setItem('canteenOrders', JSON.stringify(orders));
      cart.clear();
      saveCart();
      renderCart();
      orderMessage.textContent = `All selected items booked with one token: #${ticketNumber}`;
    }

    setTimeout(() => {
      window.location.href = 'my-orders.html';
    }, 500);
  } catch (error) {
    orderMessage.textContent = error instanceof Error
      ? error.message
      : 'Unable to save the booking. Your cart is unchanged; please retry.';
  } finally {
    bookingInProgress = false;
    placeOrderButton.disabled = false;
  }
}

document.getElementById('user-name').textContent = `Hi, ${localStorage.getItem('canteenUsername') || 'Guest'}`;
document.getElementById('search-input').addEventListener('input', renderFoods);
document.querySelectorAll('.category').forEach((button) => button.addEventListener('click', () => {
  document.querySelector('.category.active').classList.remove('active');
  button.classList.add('active');
  activeCategory = button.dataset.category;
  renderFoods();
}));
document.getElementById('cart-toggle').addEventListener('click', () => orderTray.classList.toggle('open'));
document.getElementById('close-tray').addEventListener('click', () => orderTray.classList.remove('open'));
placeOrderButton.addEventListener('click', placeCartOrder);

renderFoods();
renderCart();
