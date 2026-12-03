"use strict";

// Shared controls for the casting desk and model workspace.
function sectionBox(parent, title) {
  const box = el("section");
  box.className = "work-box";
  box.append(el("h2", title));
  parent.append(box);
  return box;
}
function workAction(title, action, style = "quiet") {
  const control = button(title, async () => {
    control.disabled = true;
    try { await action(); }
    catch (err) { $("message").textContent = err.message; $("message").scrollIntoView({block:"nearest"}); }
    finally { control.disabled = false; }
  }, style);
  return control;
}
function sendWork(path, method, value) {
  return api(path, {method, headers:{"Content-Type":"application/json"}, body:JSON.stringify(value)});
}
function workForm(parent, fields, title, submit) {
  const form = el("form"), error = el("p"), save = el("button",title);
  form.className = "work-form";
  error.setAttribute("role","alert");
  for (const [caption, name, type, value] of fields) {
    const input = el("input");
    input.name = name;
    input.type = type;
    input.required = name !== "specialty";
    if(type === "number") input.min = 1;
    if(type === "file") input.accept = "image/png,image/jpeg";
    else input.value = value ?? "";
    form.append(label(caption,input));
  }
  form.append(save,error);
  form.onsubmit = async event => {
    event.preventDefault();
    save.disabled = true;
    error.textContent = "";
    try { await submit(new FormData(form)); }
    catch(err) { error.textContent = err.message; }
    finally { save.disabled = false; }
  };
  parent.append(form);
}
function workRow(parent,title,description) {
  const row = el("article"), actions = el("div");
  row.className = "work-row";
  row.append(el("strong",title),el("span",description),actions);
  parent.append(row);
  return actions;
}
function slot(date,start,end) {
  const day=String(date).slice(0,10).split("-").reverse().join(".");
  return day + (start ? " · "+start.slice(0,5)+"–"+end.slice(0,5) : " · Час не задано");
}
async function gallery(parent,path,own=false) {
  const photos=await api(path);
  parent.replaceChildren();
  if (!photos.length) parent.append(el("p","Фото ще немає."));
  for(const photo of photos) {
    const figure=el("figure"), img=el("img");
    img.src="/api/"+path+"/"+photo.id;
    img.alt=photo.category;
    img.loading="lazy";
    figure.append(img,el("figcaption",photo.category));
    if(own) figure.append(workAction("Вилучити фото",async()=>{
      if(!confirm("Вилучити це фото?")) return;
      await sendWork(path+"/"+photo.id,"DELETE");
      await gallery(parent,path,true);
    }));
    parent.append(figure);
  }
}
async function showCastingWorkflow(id,ticket) {
  const path="work/"+id;
  try {
    const {casting:c,candidates,reserve}=await api(path);
    if(ticket!==generation) return;
    const parent=$("workflow");
    const publication=sectionBox(parent,"Умови відбору");
    publication.append(el("p",(c.published?"Опубліковано":"Приватний кастинг")+" · Затверджено "+c.approved+" із "+(c.capacity??"необмеженої кількості")+" · Присутні "+c.present));
    const save=async(f,published)=>{
      await sendWork(path+"/publication","PUT",{capacity:Number(f.get("capacity")),deadline:f.get("deadline"),specialty:f.get("specialty"),published});
      await reload();
    };
    workForm(publication,[["Кількість місць","capacity","number",c.capacity],["Прийом до (включно)","deadline","date",c.deadline],
      ["Спеціалізація","specialty","text",c.specialty]],c.published?"Зберегти умови":"Опублікувати",f=>save(f,true));
    if(c.published) publication.append(workAction("Зняти з публікації",()=>save(new FormData(publication.querySelector("form")),false)));
    const queue=sectionBox(parent,"Черга резерву");
    if(!reserve.length) queue.append(el("p","Резерв порожній."));
    const next=reserve.find(r=>r.availability==="Доступна");
    for(const [i,r] of reserve.entries()) {
      const actions=workRow(queue,(i+1)+". "+r.name,r.availability);
      if(r===next && (c.capacity==null || c.approved<c.capacity) && !c.finished) actions.append(workAction("Затвердити з резерву",async()=>{
        await sendWork(path+"/reserve/"+r.id,"POST");await reload();
      }));
    }
    const pool=sectionBox(parent,"Підбір моделей");
    if(!candidates.length) pool.append(el("p","Додайте анкету в розділі «Моделі»."));
    const filter=el("input");
    filter.type="checkbox";
    const filterLabel=label("Лише доступні за спеціалізацією",filter);
    filterLabel.className="fit-filter";
    pool.append(filterLabel);
    filter.onchange=()=>{
      for(const row of pool.querySelectorAll("[data-fit]")) row.hidden=filter.checked && row.dataset.fit!=="yes";
    };
    for(const m of candidates) {
      const info=[m.specialty,m.availability];
      if(c.specialty) info.push(m.matches?"Відповідає спеціалізації":"Інша спеціалізація");
      if(m.status || m.state) info.push(m.status || m.state);
      const actions=workRow(pool,m.name,info.join(" · "));
      actions.parentElement.dataset.fit=m.matches && m.availability==="Доступна"?"yes":"no";
      if(c.accepting && !m.status && !m.state && !c.finished) actions.append(workAction("Запросити",async()=>{
        await sendWork(path+"/invite/"+m.model_id,"POST");await reload();
      }));
      if(m.photos) {
        const photos=el("div");photos.className="photos";
        actions.append(workAction("Портфоліо ("+m.photos+")",()=>gallery(photos,"models/"+m.model_id+"/photos")),photos);
      }
      if(c.finished && m.status==="Затверджено") {
        actions.append(el("span",m.attended==null?"Участь не відмічено":m.attended?"Була участь":"Неявка"));
        for(const [text,present] of [["Була участь",true],["Неявка",false]]) actions.append(workAction(text,async()=>{
          await sendWork(path+"/attendance/"+m.entry_id,"PUT",{present});await reload();
        }));
      }
    }
  } catch(err) {if(ticket===generation) $("message").textContent=err.message;}
}
async function showProjectSummary(ticket) {
  try {
    const rows=await api("work/projects");
    if(ticket!==generation || !rows.length) return;
    const box=sectionBox($("workflow"),"Підсумок за замовленнями");
    for(const project of data.projects) {
      const events=rows.filter(r=>r.project_id===project.id);
      const total=key=>events.reduce((sum,row)=>sum+Number(row[key]),0);
      const needed=events.some(row=>row.capacity==null)?"не для всіх кастингів вказано":total("capacity");
      const item=el("details"), summary=el("summary",project.title+" · Кастингів: "+events.length);
      item.append(summary,el("p","Потрібно: "+needed+" · Затверджено: "+total("approved")+" · Взяли участь: "+total("present")));
      for(const r of events) workRow(item,r.casting,"Потрібно: "+(r.capacity??"не вказано")+" · Затверджено: "+r.approved+" · Взяли участь: "+r.present);
      box.append(item);
    }
  } catch(err) {if(ticket===generation) $("message").textContent=err.message;}
}
function availabilityCalendar(box,periods,assignments) {
  const today=new Date();
  const month=el("input");
  month.type="month";
  month.value=today.getFullYear()+"-"+String(today.getMonth()+1).padStart(2,"0");
  const grid=el("div");
  grid.className="calendar-grid";
  box.append(label("Місяць календаря",month),grid);
  function paint() {
    grid.replaceChildren();
    if(!month.value) return;
    const [year,number]=month.value.split("-").map(Number);
    for(const name of ["Пн","Вт","Ср","Чт","Пт","Сб","Нд"]) grid.append(el("small",name));
    const offset=(new Date(year,number-1,1).getDay()+6)%7;
    for(let i=0;i<offset;i++) grid.append(el("span"));
    for(let day=1;day<=new Date(year,number,0).getDate();day++) {
      const date=month.value+"-"+String(day).padStart(2,"0");
      const ranges=periods.filter(item=>item.day===date).map(item=>item.begins.slice(0,5)+"–"+item.ends.slice(0,5));
      const booked=assignments.filter(item=>item.date===date && item.status==="Затверджено").map(item=>item.casting);
      const control=button(String(day),()=>{
        box.querySelector("[name=day]").value=date;
        box.querySelector("[name=begins]").focus();
      },"quiet");
      const notes=[...ranges,...booked];
      if(notes.length) {
        control.classList.add("occupied");
        control.append(el("small",notes.join(", ")));
      }
      control.setAttribute("aria-label",[date,...notes].join(" · "));
      grid.append(control);
    }
  }
  month.onchange=paint;
  paint();
}
async function modelWorkspace(page) {
  const ticket=++generation;
  const parent=$("workflow");
  parent.replaceChildren();$("grid").replaceChildren();$("message").textContent="";
  $("over").textContent="Кабінет моделі";$("title").textContent=page;$("nav").replaceChildren();
  const refresh=()=>modelWorkspace(page);
  for(const tab of ["Мої кастинги","Відкриті кастинги","Доступність","Портфоліо"]) {
    const b=workAction(tab,()=>modelWorkspace(tab),"");
    if(tab===page)b.setAttribute("aria-current","page");
    $("nav").append(b);
  }
  const box=el("section");box.className="work-box";parent.append(box);
  if(page==="Портфоліо") {
    workForm(box,[["Категорія роботи","category","text"],["Фото JPEG або PNG до 5 МБ","photo","file"]],"Додати фото",async f=>{
      await api("me/photos",{method:"POST",body:f});await refresh();
    });
    const photos=el("div");photos.className="photos";box.append(photos);await gallery(photos,"me/photos",true);return;
  }
  if(page==="Доступність") {
    workForm(box,[["Дата недоступності","day","date"],["Від","begins","time"],["До","ends","time"]],"Додати інтервал",async f=>{
      await sendWork("me/unavailable","POST",Object.fromEntries(f));await refresh();
    });
    const [rows,assignments]=await Promise.all([api("me/unavailable"),api("me/castings")]);
    availabilityCalendar(box,rows,assignments);
    if(!rows.length) box.append(el("p","Немає позначених інтервалів недоступності."));
    for(const r of rows) workRow(box,slot(r.day,r.begins,r.ends),"Недоступна").append(workAction("Зняти обмеження",async()=>{
      await sendWork("me/unavailable/"+r.id,"DELETE");await refresh();
    }));
    return;
  }
  const open=page==="Відкриті кастинги";
  const rows=await api(open?"me/open":"me/castings");
  if(ticket!==generation)return;
  if(!rows.length)box.append(el("p",open?"Прийом заявок поки не відкрито.":"У вас поки немає заявок на кастинги."));
  for(const r of rows) {
    const info=open?[slot(r.event_date,r.start_time,r.end_time),r.location,"Дедлайн "+r.deadline,
      "Затверджено "+r.approved+" із "+r.capacity,r.specialty,r.status || r.state]:
      [slot(r.date,r.startTime,r.endTime),r.location,r.project,r.status];
    const actions=workRow(box,r.casting || r.title,info.filter(Boolean).join(" · "));
    if(open && !r.status) {
      if(r.state==="Очікує") {
        for(const [title,accept] of [["Прийняти запрошення",true],["Відхилити запрошення",false]]) actions.append(workAction(title,async()=>{
          await sendWork("me/invitations/"+r.id,"PUT",{accept});await refresh();
        }));
      } else actions.append(workAction("Подати заявку",async()=>{await sendWork("me/open/"+r.id,"POST");await refresh();}));
    }
    if(!open && r.cancellable) actions.append(workAction("Відкликати заявку",async()=>{
      if(!confirm("Відкликати заявку на цей кастинг?"))return;
      await sendWork("me/entries/"+r.entryId,"DELETE");await refresh();
    }));
  }
}
