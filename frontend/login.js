const notice = document.getElementById("notice");
const params = new URLSearchParams(location.search);
if (params.has("error")) notice.textContent = "Перевірте логін і пароль.";
if (params.has("logout")) notice.textContent = "Ви вийшли з CastList.";
async function prepareLogin() {
  const response = await fetch("/session/csrf");
  if (!response.ok) throw new Error();
  const {token} = await response.json();
  document.querySelector("[name=_csrf]").value = token;
  document.querySelector("button").disabled = false;
}
prepareLogin().catch(() => { notice.textContent = "Не вдалося відкрити сесію. Оновіть сторінку."; });
