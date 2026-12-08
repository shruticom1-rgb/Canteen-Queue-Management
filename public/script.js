document.addEventListener("DOMContentLoaded", () => {

    const menuToggle = document.getElementById("menuToggle");
    const sidebar = document.getElementById("sidebar");

    // Hamburger menu
    if (menuToggle && sidebar) {
        menuToggle.addEventListener("click", () => {
            sidebar.classList.toggle("open");
        });
    }

    // Get saved username
    const helloUser = document.getElementById("helloUser");

    const savedName =
        localStorage.getItem("userName") ||
        localStorage.getItem("name") ||
        localStorage.getItem("username");

    if (helloUser && savedName) {
        helloUser.textContent = `Hi, ${savedName}`;
    }

    // Close sidebar after clicking a menu item
    document.querySelectorAll(".side-nav a").forEach(link => {
        link.addEventListener("click", () => {
            if (window.innerWidth <= 1100) {
                sidebar.classList.remove("open");
            }
        });
    });

    // Load queue data
    loadQueueData();
});


// ================= QUEUE DATA =================

async function loadQueueData() {

    try {

        const response = await fetch("api/queue");

        if (!response.ok) {
            return;
        }

        const data = await response.json();

        updateDashboardFromQueue(data);

    } catch (error) {

        console.error("Unable to load queue data:", error);
        updateDashboardFromQueue(null);

    }
}


// ================= UPDATE DASHBOARD =================

function updateDashboardFromQueue(data) {

    const queue = Array.isArray(data)
        ? data
        : data && (data.queue || data.items || data.customers);

    const queueRows = document.getElementById("queue-list");

    if (!queueRows) {
        return;
    }

    queueRows.replaceChildren();

    if (!Array.isArray(queue) || queue.length === 0) {
        const row = document.createElement("tr");
        const cell = document.createElement("td");
        cell.colSpan = 5;
        cell.textContent = data === null
            ? "Queue data unavailable. Please refresh."
            : "No customers are waiting.";
        row.appendChild(cell);
        queueRows.appendChild(row);

        const pendingOrders = document.getElementById("pending-orders");
        if (pendingOrders) {
            pendingOrders.textContent = "0";
        }

        return;
    }

    queue.forEach((item, index) => {
        const queueItem = item !== null && typeof item === "object" ? item : {};

        const token = typeof item === "number" || typeof item === "string"
            ? item
            : queueItem.token || queueItem.tokenNo || queueItem.id || index + 1;

        const customer =
            queueItem.customer ||
            queueItem.name ||
            queueItem.email ||
            "—";

        const items =
            queueItem.items ||
            queueItem.food ||
            "—";

        const status =
            queueItem.status ||
            "Waiting";

        const time =
            queueItem.time ||
            (queueItem.createdAt ? new Date(queueItem.createdAt).toLocaleTimeString() : "—");

        const row = document.createElement("tr");
        const values = [`#${token}`, customer, items, status, time];

        values.forEach((value, cellIndex) => {
            const cell = document.createElement("td");
            cell.textContent = String(value);

            if (cellIndex === 3) {
                const badge = document.createElement("b");
                badge.textContent = String(value);
                badge.style.cssText = "background:#fff2d9;color:#b77a13;padding:7px 10px;border-radius:8px;font-size:12px";
                cell.replaceChildren(badge);
            }

            row.appendChild(cell);
        });
        queueRows.appendChild(row);

    });

    const pendingOrders = document.getElementById("pending-orders");

    if (pendingOrders) {
        pendingOrders.textContent = queue.length;
    }
}


// ================= SECURITY =================

function escapeHTML(value) {

    return String(value)
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}


// ================= CONTACT POPUP =================

function showContact(event) {

    if (event) {
        event.preventDefault();
    }

    const modal =
        document.getElementById("contactModal");

    if (modal) {
        modal.classList.add("show");
    }
}


function closeContact() {

    const modal =
        document.getElementById("contactModal");

    if (modal) {
        modal.classList.remove("show");
    }
}


// Close popup when clicking outside it

document.addEventListener("click", event => {

    const modal =
        document.getElementById("contactModal");

    if (modal && event.target === modal) {
        closeContact();
    }

});
// ================= SIDEBAR TOGGLE =================

const menuToggle = document.getElementById("menu-toggle");
const dashboardShell = document.querySelector(".dashboard-shell");

if (menuToggle && dashboardShell) {
    menuToggle.addEventListener("click", function () {
        dashboardShell.classList.toggle("sidebar-hidden");
    });
}