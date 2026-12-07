// Shared nav behaviour for signed-in pages. Include after api.js.
// Shows the nav links for the signed-in user and wires up sign out.
// Returns the user (or null if not signed in, after redirecting to login).
async function setupNav() {
  const user = await requireUser();
  if (!user) return null;

  document.querySelector("#navLinks").hidden = false;
  document.querySelector("#who").textContent = user.name;
  if (user.role === "ADMIN") {
    const adminLink = document.querySelector("#adminLink");
    adminLink.hidden = false;
    adminLink.textContent = "Admin";
    adminLink.href = "/admin-machines.html";
    adminLink.title = "Machines · Simulation · Analytics · Payments";
  }

  document.querySelector("#logout").addEventListener("click", async () => {
    try { await api("/api/auth/logout", { method: "POST" }); }
    finally { location.href = "/login.html"; }
  });
  return user;
}

// "2026-12-02T14:30:00" -> local readable date/time
function formatDateTime(value) {
  return value ? new Date(value).toLocaleString([], {
    weekday: "short", month: "short", day: "numeric", hour: "numeric", minute: "2-digit"
  }) : "";
}

function formatMoney(amount, currency) {
  return "$" + Number(amount).toFixed(2) + (currency ? " " + currency : "");
}

// Badge element for a status like PENDING_PAYMENT (text set safely via textContent)
function statusBadge(status) {
  const badge = document.createElement("span");
  badge.className = "badge " + status.toLowerCase();
  badge.textContent = status.replace(/_/g, " ");
  return badge;
}