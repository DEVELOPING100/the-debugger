/* Student page: join a lab (FR4), submit (SCRUM-2), see my place (FR6), edit/cancel (SCRUM-24),
   rate the help afterwards (SCRUM-14). */
(() => {
  const REFRESH_MS = 2000;               // NFR2: refresh every 2 seconds
  const SESSION_KEY = "labline.joinCode";
  const SKIPPED_KEY = "labline.skippedRatings";   // requests the student chose "Not now" for
  const STARS = 5;
  const user = LabLine.requireLogin(["STUDENT", "ADMIN"]);
  if (!user) { return; }

  const el = (id) => document.getElementById(id);
  const message = el("message");
  let session = null;        // SessionInfo from the server
  let myRequest = null;      // MyRequestStatus, or null if none
  let editing = false;
  let cancelArmed = false;
  let timer = null;
  let rateable = null;       // RateableRequest I can still rate, or null (SCRUM-14)
  let shownRatingId = null;  // which request the rating card is drawn for
  let stars = 0;             // the rating picked so far; 0 = none yet

  el("user-name").textContent = user.name;
  el("logout").addEventListener("click", LabLine.logout);

  // ---------- joining ----------

  el("join-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    await joinSession(el("join-code").value);
  });

  el("leave-session").addEventListener("click", () => {
    LabLine.write(SESSION_KEY, null);
    session = null;
    stopRefresh();
    render();
  });

  async function joinSession(code) {
    try {
      session = await LabLine.api("GET", "/api/sessions/join/" + encodeURIComponent(code.trim()));
      LabLine.write(SESSION_KEY, code.trim());
      LabLine.showMessage(message, "", "error");
      fillCategories();
      await refresh();
      startRefresh();
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  }

  function fillCategories() {
    const select = el("category");
    select.innerHTML = "";
    session.categories.forEach((category) => {
      const option = document.createElement("option");
      option.value = category.id;
      option.textContent = category.name;
      select.appendChild(option);
    });
  }

  // ---------- my request, refreshed every 2 s ----------

  async function refresh() {
    if (!session) { return; }
    try {
      session = await LabLine.api("GET", "/api/sessions/join/" + encodeURIComponent(LabLine.read(SESSION_KEY)));
      myRequest = await LabLine.api("GET", "/api/requests/mine?sessionId=" + session.id);
      rateable = await loadRateable();
      render();
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  }

  /** Only asked when I have no open request: a resolved one is the one to rate. */
  async function loadRateable() {
    if (myRequest !== null) { return null; }
    const found = await LabLine.api("GET", "/api/requests/mine/rateable?sessionId=" + session.id);
    return found && !skippedRatings().includes(found.requestId) ? found : null;
  }

  function startRefresh() {
    stopRefresh();
    timer = setInterval(() => { if (!editing) { refresh(); } }, REFRESH_MS);
  }

  function stopRefresh() {
    if (timer) { clearInterval(timer); timer = null; }
  }

  // ---------- submit and edit ----------

  el("description").addEventListener("input", updateCounter);

  function updateCounter() {
    el("description-counter").textContent = el("description").value.length + " / 300";
  }

  el("request-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const body = {
      categoryId: Number(el("category").value),
      description: el("description").value,
      seat: el("seat").value,
    };
    try {
      if (editing) {
        await LabLine.api("PUT", "/api/requests/" + myRequest.requestId, body);
        editing = false;
        LabLine.showMessage(message, "Your request was updated.", "success");
      } else {
        body.sessionId = session.id;
        await LabLine.api("POST", "/api/requests", body);
        LabLine.showMessage(message, "You're in line.", "success");
      }
      await refresh();
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  });

  el("edit-request").addEventListener("click", () => {
    editing = true;
    el("category").value = myRequest.categoryId;
    el("description").value = myRequest.description;
    el("seat").value = myRequest.seat;
    updateCounter();
    render();
  });

  el("edit-cancel").addEventListener("click", () => {
    editing = false;
    render();
  });

  // Cancel needs a second click, so it is never done by accident.
  el("cancel-request").addEventListener("click", async () => {
    if (!cancelArmed) {
      cancelArmed = true;
      el("cancel-request").textContent = "Tap again to confirm";
      setTimeout(() => { cancelArmed = false; el("cancel-request").textContent = "Cancel request"; }, 4000);
      return;
    }
    cancelArmed = false;
    try {
      await LabLine.api("POST", "/api/requests/" + myRequest.requestId + "/cancel");
      LabLine.showMessage(message, "Your request was cancelled.", "success");
      clearForm();
      await refresh();
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  });

  function clearForm() {
    el("description").value = "";
    el("seat").value = "";
    updateCounter();
  }

  // ---------- rating the help (SCRUM-14) ----------

  el("rating-comment").addEventListener("input", () => {
    el("rating-counter").textContent = el("rating-comment").value.length + " / 300";
  });

  el("rating-submit").addEventListener("click", async () => {
    try {
      await LabLine.api("POST", "/api/requests/" + rateable.requestId + "/rating", {
        rating: stars,
        comment: el("rating-comment").value.trim() || null,
      });
      LabLine.showMessage(message, "Thanks for rating the help!", "success");
      rateable = null;
      render();
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  });

  // "Not now" only hides the card in this tab; the request can still be rated later.
  el("rating-skip").addEventListener("click", () => {
    LabLine.write(SKIPPED_KEY, JSON.stringify(skippedRatings().concat(rateable.requestId)));
    rateable = null;
    render();
  });

  function skippedRatings() {
    try { return JSON.parse(LabLine.read(SKIPPED_KEY)) || []; } catch (e) { return []; }
  }

  /** Redrawn only for a new request, so the 2 s refresh doesn't wipe a half-done rating. */
  function renderRating() {
    if (shownRatingId === rateable.requestId) { return; }
    shownRatingId = rateable.requestId;
    stars = 0;
    el("rating-question").textContent = rateable.categoryName + ": " + rateable.description;
    el("rating-comment").value = "";
    el("rating-counter").textContent = "0 / 300";
    const row = el("rating-stars");
    row.innerHTML = "";
    for (let value = 1; value <= STARS; value++) {
      const star = document.createElement("button");
      star.type = "button";
      star.className = "star";
      star.textContent = "\u2605";
      star.setAttribute("role", "radio");
      star.setAttribute("aria-label", value + (value === 1 ? " star" : " stars"));
      star.addEventListener("click", () => pickStars(value));
      row.appendChild(star);
    }
    pickStars(0);
  }

  function pickStars(value) {
    stars = value;
    Array.from(el("rating-stars").children).forEach((star, index) => {
      star.classList.toggle("on", index < value);
      star.setAttribute("aria-checked", String(index + 1 === value));
    });
    el("rating-submit").disabled = value === 0;
  }

  // ---------- drawing the page ----------

  function render() {
    const joined = session !== null;
    el("join-card").classList.toggle("hidden", joined);
    el("session-card").classList.toggle("hidden", !joined);
    if (!joined) {
      el("request-form-card").classList.add("hidden");
      el("status-card").classList.add("hidden");
      el("rating-card").classList.add("hidden");
      return;
    }

    el("rating-card").classList.toggle("hidden", rateable === null);
    if (rateable !== null) { renderRating(); } else { shownRatingId = null; }

    el("session-title").textContent = session.courseCode + " · " + session.name;
    el("session-room").textContent = session.room ? "Room " + session.room : "";
    el("queue-chip").textContent = session.queueOpen ? "QUEUE OPEN" : "QUEUE CLOSED";
    el("queue-chip").className = "chip " + (session.queueOpen ? "OPEN" : "CLOSED");

    const hasRequest = myRequest !== null;
    const showForm = !hasRequest || editing;
    el("request-form-card").classList.toggle("hidden", !showForm);
    el("status-card").classList.toggle("hidden", !hasRequest || editing);
    el("request-form-title").textContent = editing ? "Edit my request" : "Ask for help";
    el("request-submit").textContent = editing ? "Save changes" : "Get in line";
    el("edit-cancel").classList.toggle("hidden", !editing);
    el("request-submit").disabled = !editing && !session.queueOpen;
    if (!editing && !session.queueOpen && !hasRequest) {
      LabLine.showMessage(message, "The queue is closed right now. You can join when a TA opens it.", "error");
    }

    if (hasRequest && !editing) { renderStatus(); }
  }

  function renderStatus() {
    el("status-chip").textContent = myRequest.status;
    el("status-chip").className = "chip " + myRequest.status;
    el("my-category").textContent = myRequest.categoryName;
    el("my-description").textContent = myRequest.description;
    el("my-seat").textContent = myRequest.seat;
    el("waiting-actions").classList.toggle("hidden", myRequest.status !== "WAITING");

    if (myRequest.status === "CLAIMED") {
      el("position").textContent = "Now";
      el("position-label").textContent = "A TA is on the way to your seat.";
      el("estimated-wait").textContent = "";
    } else if (myRequest.status === "DEFERRED") {
      el("position").textContent = "–";
      el("position-label").textContent = "A TA put your request on hold. They'll return it to the queue.";
      el("estimated-wait").textContent = "";
    } else {
      el("position").textContent = "#" + myRequest.position;
      el("position-label").textContent = myRequest.position === 1
          ? "You're next."
          : "in line · " + myRequest.waitingCount + " waiting";
      el("estimated-wait").textContent = myRequest.estimatedWaitMinutes != null
          ? "About " + myRequest.estimatedWaitMinutes + " min"
          : "";
    }
  }

  // Rejoin the last lab automatically after a page reload.
  const savedCode = LabLine.read(SESSION_KEY);
  if (savedCode) { joinSession(savedCode); } else { render(); }
})();
