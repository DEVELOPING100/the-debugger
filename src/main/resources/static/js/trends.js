/* Instructor topic trends (SCRUM-16): which topics students struggle with, term by term. */
(() => {
  const user = LabLine.requireLogin(["INSTRUCTOR", "ADMIN"]);
  if (!user) { return; }

  const MAX_SHADE = 60;   // % of the accent colour in the darkest cell, so text stays readable

  const el = (id) => document.getElementById(id);
  const message = el("message");
  el("user-name").textContent = user.name;
  el("logout").addEventListener("click", LabLine.logout);

  const courseId = new URLSearchParams(window.location.search).get("course");
  if (!courseId) {
    LabLine.showMessage(message, "Open this page as trends.html?course=ID.", "error");
    return;
  }

  (async () => {
    try {
      render(await LabLine.api("GET", "/api/instructor/courses/" + courseId + "/trends"));
    } catch (error) {
      LabLine.showMessage(message, error.message, "error");
    }
  })();

  function render(data) {
    el("course-title").textContent = data.courseCode + " · Topic trends";
    const empty = data.topics.length === 0;
    el("no-trends").classList.toggle("hidden", !empty);
    el("trend-table").classList.toggle("hidden", empty);
    if (empty) { return; }

    // The busiest cell anywhere gets the darkest shade; every other cell is scaled to it.
    const highest = Math.max(...data.topics.flatMap((row) => row.cells.map((cell) => cell.percent)));

    const head = el("trend-head");
    head.innerHTML = "";
    head.appendChild(headerCell("Topic"));
    data.terms.forEach((term) => head.appendChild(headerCell(term)));

    const body = el("trend-body");
    body.innerHTML = "";
    data.topics.forEach((row) => body.appendChild(topicRow(row, highest)));
  }

  function topicRow(row, highest) {
    const tr = document.createElement("tr");
    const name = document.createElement("th");
    name.scope = "row";
    name.textContent = row.topic;
    if (row.recurring) {
      const chip = document.createElement("span");
      chip.className = "chip RECURRING";
      chip.textContent = "Recurring";
      name.appendChild(chip);
    }
    tr.appendChild(name);
    row.cells.forEach((cell) => tr.appendChild(trendCell(cell, highest)));
    return tr;
  }

  function trendCell(cell, highest) {
    const td = document.createElement("td");
    td.textContent = cell.percent + "%";
    td.title = cell.count + (cell.count === 1 ? " request" : " requests");
    const shade = highest === 0 ? 0 : Math.round(cell.percent / highest * MAX_SHADE);
    td.style.background = "color-mix(in srgb, var(--brand) " + shade + "%, var(--surface))";
    return td;
  }

  function headerCell(text) {
    const th = document.createElement("th");
    th.scope = "col";
    th.textContent = text;
    return th;
  }
})();
