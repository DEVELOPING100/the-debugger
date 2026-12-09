/* TA page: open a lab by its join code, work the queue (SCRUM-7),
   open and close the queue (SCRUM-8), move students up or down in line (SCRUM-47),
   and answer similar questions all at once (SCRUM-10, SCRUM-11). */
(() => {
  const REFRESH_MS = 2000;               // NFR2: refresh every 2 seconds
  const SESSION_KEY = "labline.ta.joinCode";
  const MAX_ANSWER = 230;                // same limit as TaQueueService.MAX_ANSWER_LENGTH
  const user = LabLine.requireLogin(["TA", "INSTRUCTOR"]);
  if (!user) { return; }

  const el = (id) => document.getElementById(id);
  const message = el("message");
  let session = null;   // SessionInfo from the server
  let joinCode = null;  // the code this lab was opened with, to re-read the session
  let queue = [];       // open requests (HelpRequestResponse), in line order
  let busy = false;     // true while an action runs, so a button can't send it twice
  let timer = null;

  el("user-name").textContent = user.name;
  el("logout").addEventListener("click", LabLine.logout);
  // SCRUM-9: instructors land here after login, so they reach their own page from here.
  el("manage-labs-link").classList.toggle("hidden", user.role !== "INSTRUCTOR" && user.role !== "ADMIN");

  // ---------- opening a lab ----------

  el("join-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    await openSession(el("join-code").value);
  });

  el("leave-session").addEventListener("click", () => {
    LabLine.write(SESSION_KEY, null);
    session = null;
    joinCode = null;
    queue = [];
    stopRefresh();
    clearGroups();
    render();
  });

  async function openSession(code) {
    try {
      session = await LabLine.api("GET", "/api/sessions/join/" + encodeURIComponent(code.trim()));
      joinCode = code.trim();
      LabLine.write(SESSION_KEY, joinCode);
      LabLine.showMessage(message, "", "error");
      await refreshQueue();
      startRefresh();
    } catch (error) {
      session = null;
      joinCode = null;
      LabLine.showMessage(message, error.message, "error");
      render();
    }
  }

  // ---------- the queue, refreshed every 2 s ----------

  /** Re-reads the session too, so every TA of the lab sees when the queue opens or closes. */
  async function refreshQueue() {
    if (!session) { return; }
    try {
      const [info, open] = await Promise.all([
        LabLine.api("GET", "/api/sessions/join/" + encodeURIComponent(joinCode)),
        LabLine.api("GET", "/api/ta/sessions/" + session.id + "/queue"),
      ]);
      session = info;
      queue = open || [];
      render();
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  }

  function startRefresh() {
    stopRefresh();
    timer = setInterval(refreshQueue, REFRESH_MS);
  }

  function stopRefresh() {
    if (timer) { clearInterval(timer); timer = null; }
  }

  // ---------- TA actions (SCRUM-7) ----------

  el("claim-next").addEventListener("click", () =>
      act("/api/ta/sessions/" + session.id + "/claim-next",
          (claimed) => "You're helping the student at " + claimed.seat + "."));

  // Closing only stops new students joining; the ones already waiting stay in line.
  el("toggle-queue").addEventListener("click", () => {
    const closing = session.queueOpen;
    act("/api/ta/sessions/" + session.id + (closing ? "/close" : "/open"),
        () => closing
            ? "Queue closed. Nobody new can join; students already waiting stay in line."
            : "Queue open. Students can join now.");
  });

  /** A button handler that sends one action (resolve, defer or return) for one request. */
  function requestAction(request, action, doneText) {
    return () => act("/api/ta/requests/" + request.id + "/" + action, () => doneText);
  }

  /** Sends one action, shows the result, then redraws the queue. Returns true if it worked. */
  async function act(path, successText, body) {
    if (busy) { return false; }
    busy = true;
    render();
    try {
      const result = await LabLine.api("POST", path, body);
      LabLine.showMessage(message, successText(result), "success");
      return true;
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
      return false;
    } finally {
      busy = false;
      await refreshQueue();
    }
  }

  // ---------- similar questions and one answer for all (SCRUM-10, SCRUM-11) ----------

  el("find-groups").addEventListener("click", findGroups);

  async function findGroups() {
    try {
      const clusters = (await LabLine.api("GET", "/api/ta/sessions/" + session.id + "/clusters")) || [];
      const groups = clusters.filter((cluster) => cluster.requests.length > 1);
      el("groups-list").replaceChildren(...groups.map(groupBox));
      el("groups-empty").classList.toggle("hidden", groups.length > 0);
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  }

  function clearGroups() {
    el("groups-list").replaceChildren();
    el("groups-empty").classList.add("hidden");
  }

  async function broadcast(cluster, answer) {
    if (!answer.trim()) {
      LabLine.showMessage(message, "Write the answer first.", "error");
      return;
    }
    const sent = await act("/api/ta/sessions/" + session.id + "/broadcast",
        (resolved) => "Answered " + resolved.length + " students at once.",
        { requestIds: cluster.requests.map((request) => request.id), answer });
    if (sent) { clearGroups(); }
  }

  // ---------- drawing the page ----------

  function render() {
    const open = session !== null;
    el("join-card").classList.toggle("hidden", open);
    ["session-card", "queue-card", "groups-card"].forEach((id) =>
        el(id).classList.toggle("hidden", !open));
    if (!open) { return; }

    el("session-title").textContent = session.courseCode + " · " + session.name;
    el("session-room").textContent = session.room ? "Room " + session.room : "";
    el("queue-chip").textContent = session.queueOpen ? "QUEUE OPEN" : "QUEUE CLOSED";
    el("queue-chip").className = "chip " + (session.queueOpen ? "OPEN" : "CLOSED");
    el("toggle-queue").textContent = session.queueOpen ? "Close queue" : "Open queue";
    el("toggle-queue").className = session.queueOpen ? "btn-secondary" : "btn-primary";
    el("toggle-queue").disabled = busy;

    el("projector-link").href = "projector.html?session=" + session.id;
    el("projector-link").classList.remove("hidden");
    const canSeeDashboard = user.role === "INSTRUCTOR" || user.role === "ADMIN";
    el("dashboard-link").href = "dashboard.html?session=" + session.id;
    el("dashboard-link").classList.toggle("hidden", !canSeeDashboard);

    const waiting = queue.filter((request) => request.status === "WAITING").length;
    el("waiting-count").textContent = waiting;
    el("claim-next").disabled = busy || waiting === 0;
    el("queue-empty").classList.toggle("hidden", queue.length > 0);
    el("queue-list").replaceChildren(...queue.map(queueItem));
  }

  /** One card in the queue: seat, question, status, and the buttons this TA may use. */
  function queueItem(request) {
    const mine = request.claimedById === user.id;
    const item = document.createElement("li");
    item.className = "queue-item" + (mine ? " mine" : "");

    const head = document.createElement("div");
    head.className = "queue-item-head";
    head.append(text("strong", request.seat), statusChip(request.status, mine));
    item.append(head,
        text("p", request.description),
        text("p", categoryName(request.categoryId) + " · joined " + timeAgo(request.timeJoined), "muted"));

    const buttons = buttonsFor(request, mine);
    if (buttons.length > 0) {
      const row = document.createElement("div");
      row.className = "row queue-actions";
      row.append(...buttons);
      item.append(row);
    }
    return item;
  }

  /** SCRUM-7 rules: resolve and defer only your own claim; any TA may return a request. */
  function buttonsFor(request, mine) {
    const returnButton = button("Return to queue", "btn-secondary",
        requestAction(request, "return", "Returned to the queue in its original place."));
    if (request.status === "CLAIMED" && mine) {
      return [
        button("Resolved", "btn-primary", requestAction(request, "resolve", "Marked as resolved.")),
        button("Defer", "btn-secondary",
            requestAction(request, "defer", "Deferred. Return it to the queue when the student is ready.")),
        returnButton,
      ];
    }
    if (request.status === "CLAIMED" || request.status === "DEFERRED") {
      return [returnButton];
    }
    return moveButtons(request);
  }

  /** SCRUM-47: any TA may move a waiting student one place up or down in line. */
  function moveButtons(request) {
    const line = queue.filter((each) => each.status === "WAITING");
    if (line.length < 2) { return []; }
    const place = line.findIndex((each) => each.id === request.id);
    const up = button("Move up", "btn-secondary",
        requestAction(request, "move-up", "Moved " + request.seat + " up one place."));
    const down = button("Move down", "btn-secondary",
        requestAction(request, "move-down", "Moved " + request.seat + " down one place."));
    up.disabled = busy || place === 0;
    down.disabled = busy || place === line.length - 1;
    return [up, down];
  }

  /** One group of similar questions with an "Answer all" box. */
  function groupBox(cluster) {
    const box = document.createElement("div");
    box.className = "cluster";

    const list = document.createElement("ul");
    list.className = "details";
    cluster.requests.forEach((request) =>
        list.append(text("li", request.seat + " – " + request.description)));

    const answer = document.createElement("textarea");
    answer.maxLength = MAX_ANSWER;
    answer.placeholder = "One answer for all " + cluster.requests.length + " students";
    const counter = text("div", "0 / " + MAX_ANSWER, "counter");
    answer.addEventListener("input", () => {
      counter.textContent = answer.value.length + " / " + MAX_ANSWER;
    });

    const send = button("Answer all " + cluster.requests.length, "btn-primary",
        () => broadcast(cluster, answer.value));
    box.append(text("h3", cluster.label ? "About: " + cluster.label : "Similar questions"),
        list, answer, counter, send);
    return box;
  }

  // ---------- small helpers (textContent only, so student text can never become HTML) ----------

  function text(tag, content, className) {
    const node = document.createElement(tag);
    node.textContent = content;
    if (className) { node.className = className; }
    return node;
  }

  function button(label, className, onClick) {
    const node = text("button", label, className);
    node.type = "button";
    node.disabled = busy;
    node.addEventListener("click", onClick);
    return node;
  }

  function statusChip(status, mine) {
    const label = status === "CLAIMED" ? (mine ? "HELPING" : "OTHER TA") : status;
    return text("span", label, "chip " + status);
  }

  function categoryName(categoryId) {
    const category = session.categories.find((each) => each.id === categoryId);
    return category ? category.name : "Other";
  }

  function timeAgo(isoTime) {
    const minutes = Math.floor((Date.now() - new Date(isoTime).getTime()) / 60000);
    return minutes < 1 ? "just now" : minutes + " min ago";
  }

  // Reopen the last lab automatically after a page reload.
  const savedCode = LabLine.read(SESSION_KEY);
  if (savedCode) { openSession(savedCode); } else { render(); }
})();
