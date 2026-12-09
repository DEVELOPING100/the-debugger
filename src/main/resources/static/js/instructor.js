/* Instructor page (SCRUM-9): pick a course, create its labs and add TAs to them.
   Also links each course to its topic trends (SCRUM-16). */
(() => {
  const LAB_HOURS = 3;   // a new lab's default length
  const user = LabLine.requireLogin(["INSTRUCTOR", "ADMIN"]);
  if (!user) { return; }

  const el = (id) => document.getElementById(id);
  const message = el("message");
  let courses = [];   // CourseSummary list from the server

  el("user-name").textContent = user.name;
  el("logout").addEventListener("click", LabLine.logout);

  // ---------- courses ----------

  async function loadCourses() {
    try {
      courses = (await LabLine.api("GET", "/api/instructor/courses")) || [];
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
      return;
    }
    const select = el("course");
    select.innerHTML = "";
    courses.forEach((course) => {
      const option = document.createElement("option");
      option.value = course.id;
      option.textContent = course.code + " · " + course.name;
      select.appendChild(option);
    });
    const none = courses.length === 0;
    ["course", "trends-link", "create-card", "labs-card"]
        .forEach((id) => el(id).classList.toggle("hidden", none));
    el("no-courses").classList.toggle("hidden", !none);
    if (!none) { await courseChanged(); }
  }

  el("course").addEventListener("change", courseChanged);

  async function courseChanged() {
    el("trends-link").href = "trends.html?course=" + courseId();
    await loadLabs();
  }

  function courseId() {
    return el("course").value;
  }

  // ---------- creating a lab ----------

  /** Starts on the next full hour and lasts LAB_HOURS, so most labs need no typing. */
  function fillDefaultTimes() {
    const start = new Date();
    start.setMinutes(0, 0, 0);
    start.setHours(start.getHours() + 1);
    const end = new Date(start.getTime() + LAB_HOURS * 60 * 60 * 1000);
    el("lab-start").value = forInput(start);
    el("lab-end").value = forInput(end);
  }

  /** A Date as the local "YYYY-MM-DDTHH:MM" a datetime-local input (and the server) expects. */
  function forInput(date) {
    const pad = (n) => String(n).padStart(2, "0");
    return date.getFullYear() + "-" + pad(date.getMonth() + 1) + "-" + pad(date.getDate())
        + "T" + pad(date.getHours()) + ":" + pad(date.getMinutes());
  }

  el("create-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    try {
      const lab = await LabLine.api("POST", "/api/instructor/courses/" + courseId() + "/sessions", {
        name: el("lab-name").value.trim(),
        room: el("lab-room").value.trim() || null,
        startTime: el("lab-start").value,
        endTime: el("lab-end").value,
      });
      LabLine.showMessage(message,
          "Created " + lab.name + ". Its join code is " + lab.joinCode + ".", "success");
      el("lab-name").value = "";
      el("lab-room").value = "";
      await loadLabs();
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  });

  // ---------- the course's labs ----------

  async function loadLabs() {
    try {
      renderLabs((await LabLine.api("GET", "/api/instructor/courses/" + courseId() + "/sessions")) || []);
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  }

  function renderLabs(labs) {
    const list = el("lab-list");
    list.innerHTML = "";
    el("no-labs").classList.toggle("hidden", labs.length > 0);
    labs.forEach((lab) => list.appendChild(labItem(lab)));
  }

  function labItem(lab) {
    const item = document.createElement("li");
    item.className = "lab-item";

    const head = document.createElement("div");
    head.className = "row";
    head.style.justifyContent = "space-between";
    const name = document.createElement("strong");
    name.textContent = lab.name;
    const code = document.createElement("span");
    code.className = "chip OPEN";
    code.textContent = lab.joinCode;
    code.title = "Join code";
    head.append(name, code);

    const details = document.createElement("div");
    details.className = "muted";
    details.textContent = [when(lab.startTime, lab.endTime), lab.room, tas(lab.taCount)]
        .filter(Boolean).join(" · ");

    item.append(head, details, taForm(lab), labLinks(lab));
    return item;
  }

  /** "Wed Dec 9, 2:00 PM – 5:00 PM" */
  function when(start, end) {
    const day = { weekday: "short", month: "short", day: "numeric" };
    const time = { hour: "numeric", minute: "2-digit" };
    const from = new Date(start);
    return from.toLocaleDateString(undefined, day) + ", " + from.toLocaleTimeString(undefined, time)
        + " – " + new Date(end).toLocaleTimeString(undefined, time);
  }

  function tas(count) {
    return count === 1 ? "1 TA" : count + " TAs";
  }

  function taForm(lab) {
    const form = document.createElement("form");
    form.className = "row";
    form.noValidate = true;
    const email = document.createElement("input");
    email.type = "email";
    email.placeholder = "TA's email, e.g. ta.demo@unb.ca";
    email.setAttribute("aria-label", "TA email for " + lab.name);
    email.style.flex = "1";
    email.style.minWidth = "0";
    const add = document.createElement("button");
    add.type = "submit";
    add.className = "btn-secondary";
    add.textContent = "Add TA";
    add.style.width = "auto";
    form.append(email, add);
    form.addEventListener("submit", async (event) => {
      event.preventDefault();
      try {
        await LabLine.api("POST", "/api/instructor/sessions/" + lab.id + "/tas",
            { taEmail: email.value.trim() });
        LabLine.showMessage(message, email.value.trim() + " is now a TA for " + lab.name + ".", "success");
        await loadLabs();
      } catch (error) {
        LabLine.showMessage(message, error.message, "error");
      }
    });
    return form;
  }

  function labLinks(lab) {
    const row = document.createElement("div");
    row.className = "row";
    [["Projector mode", "projector.html?session="], ["Dashboard", "dashboard.html?session="]]
        .forEach(([label, page]) => {
          const link = document.createElement("a");
          link.className = "btn-secondary";
          link.href = page + lab.id;
          link.target = "_blank";
          link.rel = "opener";   // the new tab copies this tab's login (noopener opens it logged out)
          link.textContent = label;
          row.appendChild(link);
        });
    return row;
  }

  fillDefaultTimes();
  loadCourses();
})();
