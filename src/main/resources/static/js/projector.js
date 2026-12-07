/* Projector mode (SCRUM-13): live queue in big text, no student names. */
(() => {
  const REFRESH_MS = 2000;
  const user = LabLine.requireLogin(["TA", "INSTRUCTOR"]);
  if (!user) { return; }

  const el = (id) => document.getElementById(id);
  const message = el("message");
  const sessionId = new URLSearchParams(window.location.search).get("session");

  if (!sessionId) {
    LabLine.showMessage(message, "Open this page as projector.html?session=ID.", "error");
    return;
  }

  async function refresh() {
    try {
      const data = await LabLine.api("GET", "/api/ta/sessions/" + sessionId + "/projector");
      render(data);
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  }

  function render(data) {
    el("proj-counts").textContent =
        data.waitingCount + " waiting · " + data.beingHelpedCount + " being helped";
    const list = el("proj-list");
    list.innerHTML = "";
    el("proj-empty").classList.toggle("hidden", data.waitingCount > 0);
    data.waiting.forEach((entry) => {
      const item = document.createElement("li");
      const pos = document.createElement("span");
      pos.className = "pos";
      pos.textContent = "#" + entry.position;
      item.appendChild(pos);
      item.appendChild(document.createTextNode(entry.category));
      list.appendChild(item);
    });
  }

  refresh();
  setInterval(refresh, REFRESH_MS);
})();