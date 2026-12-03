"use strict";
const defs = {
  castings: [
    "Кастинги",
    {
      title: "Назва",
      project_id: "Замовлення",
      event_date: "Дата",
      start_time: "Початок",
      end_time: "Завершення",
      location: "Місце",
    },
  ],
  entries: [
    "Заявки",
    { model_id: "Модель", casting_id: "Кастинг", status: "Статус" },
  ],
  models: [
    "Моделі",
    {
      name: "Ім’я та прізвище",
      specialty: "Спеціалізація",
      contact: "Контакт",
    },
  ],
  projects: [
    "Замовлення",
    { title: "Назва", client_id: "Клієнт", brief: "Завдання" },
  ],
  clients: ["Клієнти", { name: "Назва", contact: "Контакт" }],
};
const links = {
  client_id: "clients",
  project_id: "projects",
  casting_id: "castings",
  model_id: "models",
};
const reports = {
  candidates: "Кандидати кастингу",
  calendar: "Кастинги за період",
  approved: "Затверджені за замовленням",
};
const headers = {
  model: "Модель",
  specialty: "Спеціалізація",
  status: "Статус",
  event_date: "Дата",
  casting: "Кастинг",
  location: "Місце",
  project: "Замовлення",
  contact: "Контакт",
};
const lengths = {
  name: 100,
  title: 120,
  location: 160,
  specialty: 100,
  brief: 500,
  contact: 160,
};
let session, selectedCasting = null, formEntity;
let data = {},
  tab = "castings",
  mode = "candidates",
  edited = null,
  generation = 0;
const $ = (id) => document.getElementById(id);
const el = (tag, text) => {
  const n = document.createElement(tag);
  if (text != null) n.textContent = text;
  return n;
};
function button(text, fn, style) {
  const b = el("button", text);
  b.type = "button";
  b.onclick = fn;
  if (style) b.className = style;
  return b;
}
async function api(path, options) {
  if (options && options.method !== "GET") {
    options.headers = {...options.headers, [session.header]: session.token};
  }
  const r = await fetch("/api/" + path, options);
  if (r.status === 401 || (r.status === 403 && options)) {
    location.assign("/login.html");
    throw Error("Увійдіть повторно.");
  }
  if (!r.ok) {
    const b = await r.json().catch(() => ({}));
    throw Error(b.message || "Помилка запиту (" + r.status + ")");
  }
  return r.status === 204 ? null : r.json();
}
async function reload() {
  const pairs = await Promise.all(
    Object.keys(defs).map(async (t) => [t, await api("records/" + t)]),
  );
  data = Object.fromEntries(pairs);
  draw();
}
function nameOf(row) {
  return row?.title || row?.name || "—";
}
function field(key) {
  let n;
  if (links[key] || key === "status") {
    n = el("select");
    const options = links[key]
      ? data[links[key]].map((r) => [r.id, nameOf(r)])
      : ["Подано", "Затверджено", "Резерв", "Відхилено"].map((v) => [v, v]);
    for (const [v, t] of options) n.add(new Option(t, v));
  } else {
    n = el("input");
    n.type = key === "event_date" ? "date" : key.endsWith("_time") ? "time" : "text";
    if (lengths[key]) n.maxLength = lengths[key];
  }
  n.required = true;
  n.name = key;
  return n;
}
function label(text, node) {
  const l = el("label", text);
  node.setAttribute("aria-label", text);
  l.append(node);
  return l;
}
function display(key, value) {
  if (key.endsWith("_time")) return value ? value.slice(0,5) : "Не задано";
  if (links[key]) return nameOf(data[links[key]].find((r) => r.id === value));
  return value;
}
function table(cols, rows, actions = false, entity = tab) {
  const t = el("table"),
    tr = el("tr");
  for (const v of Object.values(cols)) tr.append(el("th", v));
  if (actions) tr.append(el("th", "Дії"));
  t.createTHead().append(tr);
  const body = t.createTBody();
  for (const row of rows) {
    const r = body.insertRow();
    for (const k of Object.keys(cols)) {
      const c = r.insertCell(),
        v = display(k, row[k]);
      c.dataset.label = cols[k];
      if (k === "status") {
        const tag = el("span", v);
        tag.className = "badge";
        tag.dataset.status = v;
        c.append(tag);
      } else c.textContent = v;
    }
    if (actions) {
      const c = r.insertCell();
      c.className = "actions";
      if (entity === "models") c.append(button("Доступ до кабінету", () => openAccess(row), "open-card"));
      if (entity === "castings") c.append(button("Відкрити", () => {selectedCasting = row.id; draw();}, "open-card"));
      c.append(
        button(entity === "entries" ? "Змінити рішення" : "Змінити", () => openForm(row, entity), "rowbtn"),
        button("Видалити", () => remove(row, entity), "rowbtn"),
      );
    }
  }
  $("grid").replaceChildren(t);
  $("message").textContent = rows.length
    ? "Записів: " + rows.length
    : "За цими умовами записів немає.";
}
function draw() {
  generation++;
  $("workflow").replaceChildren();
  $("nav").replaceChildren();
  for (const [k, v] of [...Object.entries(defs), ["reports", ["Пошук"]]]) {
    const b = button(v[0], () => {
      tab = k;
      selectedCasting = null;
      reload().catch(err => { $("message").textContent = err.message; });
    });
    if (tab === k) b.setAttribute("aria-current", "page");
    $("nav").append(b);
  }
  $("title").textContent = defs[tab]?.[0] || "Пошук";
  $("over").textContent = tab === "reports" ? "Вибірки з бази даних" : "Робочий реєстр";
  $("add").hidden = tab === "reports";
  $("back").replaceChildren();
  $("history").replaceChildren();
  $("detail").replaceChildren();
  $("add").textContent = "Додати запис";
  $("add").onclick = () => openForm();
  $("filters").replaceChildren();
  $("grid").replaceChildren();
  const casting = tab === "castings" && data.castings.find(c => c.id === selectedCasting);
  $("overview").replaceChildren();
  if (casting) { drawCasting(casting); return; }
  if (tab === "castings") {
    $("over").textContent = "Розклад і відбір моделей";
    const metrics = [
      ["Кастинги", data.castings.length],
      ["Заявки моделей", data.entries.length],
      ["Затверджені заявки", data.entries.filter(entry => entry.status === "Затверджено").length],
    ];
    for (const [label, value] of metrics) {
      const item = el("div");
      item.append(el("span", label), el("strong", value));
      $("overview").append(item);
    }
  }
  if (tab === "projects") showProjectSummary(generation);
  if (tab === "reports") reportForm();
  else table(defs[tab][1], data[tab], true);
}
function drawCasting(casting) {
  const ticket = generation;
  const project = data.projects.find(p => p.id === casting.project_id);
  $("title").textContent = casting.title;
  $("back").append(button("← Усі кастинги", () => {selectedCasting = null;draw();}, "quiet"));
  $("over").textContent = [nameOf(project), display("client_id", project?.client_id)].join(" · ");
  const period = casting.start_time ? casting.start_time.slice(0,5) + "–" + casting.end_time.slice(0,5) : "Час не задано";
  const when = el("p", casting.event_date.split("-").reverse().join(".") + " · " + period + " · " + casting.location);
  const edit = button("Змінити розклад", () => openForm(casting, "castings"), "quiet");
  $("detail").append(when, edit, workAction("Оновити кандидатів", reload), el("h2","Кандидати"));
  $("add").textContent = "Додати кандидата";
  $("add").onclick = () => openForm(null,"entries");
  table({model_id:"Модель",status:"Рішення"},data.entries.filter(e => e.casting_id === casting.id),true,"entries");
  showCastingWorkflow(casting.id, ticket);
  const history = $("history");
  history.append(el("h2","Історія рішень"));
  api("castings/" + casting.id + "/history").then(rows => {
    if (generation !== ticket) return;
    if (!rows.length) { history.append(el("p","У журналі ще немає змін."));return; }
    const list = el("ol");
    for (const event of rows) {
      const item = el("li");
      const action = (event.previousStatus || "Нова заявка") + " → " + (event.newStatus || "Заявку вилучено");
      item.append(el("strong", event.modelName + " · " + action),
        el("small", new Date(event.changedAt).toLocaleString("uk-UA") + " · " + event.manager));
      list.append(item);
    }
    history.append(list);
  }).catch(err => { if (generation === ticket) history.append(el("p",err.message)); });
}
function openAccess(model) {
  formEntity = "access";
  edited = model.id;
  document.querySelector("dialog h2").textContent = "Доступ до кабінету";
  $("error").textContent = "";
  const password = el("input");
  password.type = "password";
  password.name = "password";
  password.autocomplete = "new-password";
  password.required = true;
  password.minLength = 10;
  $("fields").replaceChildren(
    el("p", model.name + " · Логін для входу: model-" + model.id),
    label("Новий пароль (від 10 символів)", password),
  );
  document.querySelector("dialog").showModal();
}

function openForm(row, entity = tab) {
  formEntity = entity;
  edited = row?.id ?? null;
  $("error").textContent = "";
  document.querySelector("dialog h2").textContent = edited
    ? (entity === "entries" ? "Рішення щодо заявки" : "Редагувати запис") : (entity === "entries" ? "Додати кандидата" : "Новий запис");
  $("fields").replaceChildren();
  for (const [k, t] of Object.entries(defs[entity][1])) {
    const n = field(k);
    if (row) n.value = row[k] ?? "";
    if (selectedCasting && entity === "entries") {
      if (k === "casting_id") { n.value = selectedCasting; n.disabled = true; }
      if (k === "model_id" && row) n.disabled = true;
      if (k === "model_id" && !row) {
        const used = new Set(data.entries.filter(e => e.casting_id === selectedCasting).map(e => String(e.model_id)));
        for (const opt of [...n.options]) if (used.has(opt.value)) opt.remove();
        if (!n.options.length) $("error").textContent = "Усі наявні моделі вже мають заявки. Додайте анкету в розділі «Моделі».";
      }
    }
    $("fields").append(label(t, n));
  }
  document.querySelector("dialog").showModal();
}
async function remove(row, entity = tab) {
  if (!confirm("Видалити вибраний запис?")) return;
  try {
    await api("records/" + entity + "/" + row.id, { method: "DELETE" });
    await reload();
  } catch (e) {
    $("message").textContent = e.message;
  }
}
$("editor").onsubmit = async (e) => {
  e.preventDefault();
  const values = Object.fromEntries([...$("fields").querySelectorAll("[name]")].map(n => [n.name,n.value]));
  try {
    if (formEntity === "access") {
      await api("models/" + edited + "/access", {
        method: "PUT", headers: {"Content-Type": "application/json"}, body: JSON.stringify(values),
      });
      $("fields").replaceChildren();
      document.querySelector("dialog").close();
      $("message").textContent = "Доступ збережено. Логін моделі: model-" + edited;
      return;
    }
    await api("records/" + formEntity + (edited ? "/" + edited : ""), {
      method: edited ? "PUT" : "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(values),
    });
    document.querySelector("dialog").close();
    await reload();
  } catch (err) {
    $("error").textContent = err.message;
  }
};
$("add").onclick = () => openForm();
$("cancel").onclick = () => document.querySelector("dialog").close();
function reportForm() {
  const f = $("filters");
  f.replaceChildren();
  const select = el("select");
  for (const [k, v] of Object.entries(reports)) select.add(new Option(v, k));
  select.value = mode;
  select.onchange = () => {
    mode = select.value;
    reportForm();
  };
  f.append(label("Тип запиту", select));
  const params = {};
  if (mode === "calendar") {
    const dates = data.castings.map((r) => r.event_date).sort();
    for (const [k, t, v] of [
      ["start", "Від", dates[0]],
      ["finish", "До", dates.at(-1)],
    ]) {
      const n = field("event_date");
      n.value = v || new Date().toISOString().slice(0, 10);
      params[k] = n;
      f.append(label(t, n));
    }
  } else {
    const key = mode === "approved" ? "project" : "casting",
      n = field(key + "_id");
    params[key] = n;
    f.append(label(key === "project" ? "Замовлення" : "Кастинг", n));
  }
  async function run() {
    const token = ++generation;
    try {
      const q = new URLSearchParams(
        Object.entries(params).map(([k, n]) => [k, n.value]),
      );
      const rows = await api("reports/" + mode + "?" + q);
      if (token !== generation) return;
      const keys = {
        candidates: ["model", "specialty", "status"],
        calendar: ["event_date", "casting", "location", "project"],
        approved: ["model", "casting", "event_date", "contact"],
      }[mode];
      table(Object.fromEntries(keys.map((k) => [k, headers[k]])), rows);
    } catch (e) {
      if (token === generation) {
        $("grid").replaceChildren();
        $("message").textContent = e.message;
      }
    }
  }
  f.append(button("Знайти", run));
  run();
}
async function start() {
  session = await api("session");
  $("manager").textContent = session.manager;
  document.querySelector("[name=_csrf]").value = session.token;
  if (session.role === "MODEL") {
    await modelWorkspace("Мої кастинги");
    return;
  }
  await reload();
}
start().catch((e) => {
  $("message").textContent = e.message;
});
