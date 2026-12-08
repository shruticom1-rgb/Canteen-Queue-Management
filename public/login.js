document.getElementById('login-form').addEventListener('submit', async e => {
    e.preventDefault();

    const message = document.getElementById('message');
    const formData = new FormData(e.target);
    const email = String(formData.get('email') || '').trim();

    try {
        const response = await fetch('api/auth/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
            body: new URLSearchParams(formData)
        });
        const data = await response.json();

        if (!response.ok) {
            message.textContent = data.message || 'Login failed. Please try again.';
            return;
        }

        localStorage.setItem('canteenUserEmail', email);
        localStorage.setItem('canteenUsername', data.username);
        location.href = data.redirect;
    } catch (error) {
        message.textContent = 'Unable to reach the login service. Please try again.';
        console.error('Login request failed:', error);
    }
});