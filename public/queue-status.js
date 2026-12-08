const userName = localStorage.getItem('canteenUsername') || 'Guest';
const current = document.getElementById('current');
const waiting = document.getElementById('waiting');
const next = document.getElementById('next');
const estimate = document.getElementById('estimate');
const queue = document.getElementById('queue');

document.getElementById('user-name').textContent = `Hi, ${userName}`;

async function load() {
  try {
    const response = await fetch('api/queue/status');
    const data = await response.json();
    if (!response.ok) {
      throw new Error(data.message || 'Queue status is unavailable.');
    }

    current.textContent = data.currentServing ? `#${data.currentServing}` : 'Waiting';
    waiting.textContent = data.waitingQueue.length;
    next.textContent = `#${data.nextTicket}`;
    estimate.textContent = `${data.waitingQueue.length * 3} min`;
    queue.textContent = '';
    queue.innerHTML = data.waitingQueue
      .map((ticket) => `<span class="queue-item">#${ticket}</span>`)
      .join('') || 'Queue is clear';
  } catch (error) {
    current.textContent = 'Unavailable';
    waiting.textContent = '-';
    next.textContent = '-';
    estimate.textContent = '-';
    queue.textContent = error instanceof Error
      ? error.message
      : 'Queue status is unavailable.';
  }
}

document.getElementById('refresh').addEventListener('click', load);
document.getElementById('call-next').addEventListener('click', async () => {
  try {
    const response = await fetch('api/queue/next', { method: 'POST' });
    const result = await response.json();
    if (!response.ok) {
      throw new Error(result.message || 'Could not call the next ticket.');
    }
    await load();
  } catch (error) {
    queue.textContent = error instanceof Error
      ? error.message
      : 'Could not call the next ticket.';
  }
});

load();
setInterval(load, 10000);
