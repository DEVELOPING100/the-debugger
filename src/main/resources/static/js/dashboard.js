/* Instructor dashboard (SCRUM-12): average wait and top categories for one session. */
(() => {
  const user = LabLine.requireLogin(["INSTRUCTOR", "ADMIN"]);
  if (!user) { return; }

  const el = (id) => document.getElementById(id);
  const message = el("message");
  el("user-name").textContent = user.name;
  el("logout").addEventListener("click", LabLine.logout);

  const sessionId = new URLSearchParams(window.location.search).get("session");
  if (!sessionId) {
    LabLine.showMessage(message, "Open this page as dashboard.html?session=ID.", "error");
    return;
  }

  (async () => {
    try {
      const data = await LabLine.api("GET", "/api/instructor/sessions/" + sessionId + "/dashboard");
      el("session-name").textContent = data.sessionName;
      el("stat-wait").textContent =
          data.averageWaitMinutes === null ? "–" : data.averageWaitMinutes;
      el("stat-total").textContent = data.totalRequests;
      el("stat-resolved").textContent = data.resolvedCount;

      const list = el("top-categories");
      list.innerHTML = "";
      el("no-categories").classList.toggle("hidden", data.topCategories.length > 0);
      data.topCategories.forEach((entry) => {
        const item = document.createElement("li");
        item.textContent = entry.category + " (" + entry.count + ")";
        list.appendChild(item);
      });
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  })();
})();