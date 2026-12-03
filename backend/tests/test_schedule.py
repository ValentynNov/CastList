"""HTTP integration tests for the isolated Docker Compose PostgreSQL database."""
import concurrent.futures
import http.cookiejar
import json
import os
import time
import unittest
import urllib.error
import urllib.parse
import urllib.request

BASE = os.environ["CASTLIST_TEST_URL"]


class Manager:
    def __init__(self):
        self.http = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
        self.headers = {}

    def request(self, path, method="GET", data=None, headers=None):
        body = json.dumps(data).encode() if data is not None else None
        request = urllib.request.Request(BASE + path, body, method=method, headers={
            "Content-Type": "application/json", **(self.headers if headers is None else headers)})
        try:
            response = self.http.open(request, timeout=10)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            body = response.read()
            return response.status, json.loads(body) if body and "json" in response.headers.get("Content-Type", "") else None

    def login(self, username=None, password=None):
        _, token = self.request("/session/csrf")
        form = urllib.parse.urlencode({"username": username or os.environ["CASTLIST_MANAGER"],
                                       "password": password or os.environ["CASTLIST_PASSWORD"],
                                       "_csrf": token["token"]}).encode()
        with self.http.open(BASE + "/login", form, timeout=10):
            pass
        status, session = self.request("/api/session")
        if status != 200:
            raise RuntimeError("Test login failed")
        self.headers = {session["header"]: session["token"]}


class ScheduleTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.manager = Manager()
        for _ in range(90):
            try:
                if cls.manager.request("/session/csrf")[0] == 200:
                    break
            except (urllib.error.URLError, ConnectionError):
                pass
            time.sleep(1)
        cls.manager.login()

    def create(self, table, payload):
        code, body = self.manager.request("/api/records/" + table, "POST", payload)
        self.assertEqual(code, 201, body)
        return body["id"]

    def setUp(self):
        self.model = self.create("models", {"name": self._testMethodName, "contact": "demo@example.org", "specialty": "Каталог"})

    def casting(self, start, end):
        data = {"project_id": 1, "title": "Тестовий кастинг", "location": "Студія", "event_date": "2030-01-02",
                "start_time": start, "end_time": end}
        return self.create("castings", data), data

    def entry(self, casting, status):
        return {"model_id": self.model, "casting_id": casting, "status": status}

    def history(self, casting):
        code, rows = self.manager.request(f"/api/castings/{casting}/history")
        self.assertEqual(code, 200)
        return rows

    def test_model_portal_is_scoped_to_signed_in_model(self):
        path = f"/api/models/{self.model}/access"
        password = "model-test-password"
        self.assertEqual(self.manager.request(path, "PUT", {"password": password})[0], 204)
        model = Manager()
        model.login(f"model-{self.model}", password)
        self.assertEqual(model.request("/api/session")[1]["role"], "MODEL")
        self.assertEqual(model.request("/api/me/castings"), (200, []))
        casting, _ = self.casting("10:00", "11:00")
        entry = self.create("entries", self.entry(casting, "Подано"))
        self.assertEqual(model.request("/api/me/castings?model_id=1")[1][0]["status"], "Подано")
        update = self.entry(casting, "Затверджено")
        self.assertEqual(self.manager.request(f"/api/records/entries/{entry}", "PUT", update)[0], 204)
        code, rows = model.request("/api/me/castings")
        self.assertEqual((code, len(rows), rows[0]["status"]), (200, 1, "Затверджено"))
        self.assertEqual(model.request("/api/records/entries")[0], 403)
        self.assertEqual(model.request(f"/api/records/entries/{entry}", "PUT", update)[0], 403)
        self.assertEqual(model.request(path, "PUT", {"password": password})[0], 403)

    def test_overlap_rolls_back_status_and_audit_then_adjacent_slot_works(self):
        first, _ = self.casting("10:00", "12:00")
        second, details = self.casting("11:00", "13:00")
        self.create("entries", self.entry(first, "Затверджено"))
        candidate = self.create("entries", self.entry(second, "Подано"))
        path = f"/api/records/entries/{candidate}"
        approved = self.entry(second, "Затверджено")
        code, body = self.manager.request(path, "PUT", approved)
        self.assertEqual(code, 409)
        self.assertIn("10:00", body["message"])
        self.assertEqual([h["newStatus"] for h in self.history(second)], ["Подано"])
        _, entries = self.manager.request("/api/records/entries")
        self.assertEqual(next(e["status"] for e in entries if e["id"] == candidate), "Подано")
        self.assertEqual(self.manager.request(f"/api/records/castings/{second}", "PUT",
                                              {**details, "start_time": "12:00"})[0], 204)
        self.assertEqual(self.manager.request(path, "PUT", approved)[0], 204)
        event = self.history(second)[0]
        self.assertEqual((event["previousStatus"], event["newStatus"], event["manager"]),
                         ("Подано", "Затверджено", os.environ["CASTLIST_MANAGER"]))
        self.assertTrue(event["changedAt"])
        self.assertEqual(self.manager.request(f"/api/records/castings/{second}", "PUT", details)[0], 409)
        _, castings = self.manager.request("/api/records/castings")
        self.assertTrue(next(c["start_time"] for c in castings if c["id"] == second).startswith("12:00"))
        self.assertEqual(self.manager.request(path, "DELETE")[0], 204)
        self.assertIsNone(self.history(second)[0]["newStatus"])

    def test_duplicate_application_leaves_one_decision(self):
        casting, _ = self.casting("09:00", "10:00")
        payload = self.entry(casting, "Подано")
        self.create("entries", payload)
        self.assertEqual(self.manager.request("/api/records/entries", "POST", payload)[0], 409)
        self.assertEqual(len(self.history(casting)), 1)

    def test_simultaneous_approvals(self):
        slots = [self.casting("10:00", "12:00")[0] for _ in range(2)]
        managers = [Manager(), Manager()]
        for manager in managers:
            manager.login()
        def approve(pair):
            manager, slot = pair
            return manager.request("/api/records/entries", "POST", self.entry(slot, "Затверджено"))[0]
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            self.assertEqual(sorted(pool.map(approve, zip(managers, slots))), [201, 409])
        self.assertEqual(sum(len(self.history(c)) for c in slots), 1)

    def test_session_and_csrf(self):
        guest = Manager()
        self.assertEqual(guest.request("/api/records/models")[0], 401)
        guest.login()
        self.assertEqual(guest.request("/api/records/models", "POST", {}, headers={})[0], 403)
        guest.request("/logout", "POST")
        self.assertEqual(guest.request("/api/records/models")[0], 401)

    def test_public_casting_lifecycle(self):
        from datetime import date, timedelta
        future = (date.today() + timedelta(days=40)).isoformat()
        event = self.create("castings", {"project_id":1, "title":"Відбір", "event_date":future,
            "start_time":"10:00", "end_time":"12:00", "location":"Київ"})
        self.manager.request(f"/api/models/{self.model}/access","PUT",{"password":"portfolio-model-test"})
        model = Manager()
        model.login(f"model-{self.model}","portfolio-model-test")
        path = f"/api/work/{event}"
        def call(client, url, method, data=None):
            code, body = client.request(url, method, data)
            self.assertEqual(code, 204, (url, body))
        publication = {"capacity":1,"deadline":future,"specialty":"Каталог","published":True}
        call(self.manager,path+"/publication","PUT",publication)
        call(model,"/api/me/unavailable","POST",{"day":future,"begins":"11:00","ends":"13:00"})
        info = self.manager.request(path)[1]
        fit = next(m for m in info["candidates"] if m["model_id"] == self.model)
        self.assertEqual(fit["availability"], "Модель недоступна")
        call(self.manager,path+f"/invite/{self.model}","POST")
        call(model,f"/api/me/invitations/{event}","PUT",{"accept":True})
        entry = model.request("/api/me/castings")[1][0]["entryId"]
        self.assertEqual(model.request(f"/api/me/open/{event}","POST")[0],409)
        def decide(status):
            return self.manager.request(f"/api/records/entries/{entry}", "PUT", self.entry(event,status))[0]
        self.assertEqual(decide("Затверджено"),409)
        period=model.request("/api/me/unavailable")[1][0]["id"]
        call(model,f"/api/me/unavailable/{period}","DELETE")
        self.assertEqual(decide("Резерв"),204)
        call(self.manager,path+f"/reserve/{entry}","POST")
        self.assertEqual(self.manager.request(path)[1]["casting"]["approved"],1)
        self.assertEqual(self.manager.request(path+f"/attendance/{entry}","PUT",{"present":True})[0],409)
        call(model,f"/api/me/entries/{entry}","DELETE")
        call(model,f"/api/me/open/{event}","POST")
        closed = {**publication, "deadline":(date.today()-timedelta(days=1)).isoformat()}
        call(self.manager,path+"/publication","PUT",closed)
        self.assertFalse(any(r["id"]==event for r in model.request("/api/me/open")[1]))
        self.assertEqual(model.request(f"/api/me/open/{event}","POST")[0],409)
        self.assertEqual(model.request(path)[0],403)

    def test_last_place_and_attendance(self):
        event, data = self.casting("14:00","15:00")
        path=f"/api/work/{event}"
        publication={"capacity":1,"deadline":data["event_date"],"specialty":"","published":True}
        self.assertEqual(self.manager.request(path+"/publication","PUT",publication)[0],204)
        other=self.create("models",{"name":"Інша модель","specialty":"Каталог","contact":"other@example.org"})
        def book(model):
            client=Manager()
            client.login()
            return client.request("/api/records/entries","POST",{**self.entry(event,"Затверджено"),"model_id":model})
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            results=list(pool.map(book,[self.model,other]))
        self.assertEqual(sorted(code for code,_ in results),[201,409])
        from datetime import date,timedelta
        past=(date.today()-timedelta(days=2)).isoformat()
        self.assertEqual(self.manager.request(path+"/publication","PUT",{**publication,"deadline":past,"published":False})[0],204)
        self.assertEqual(self.manager.request(f"/api/records/castings/{event}","PUT",{**data,"event_date":past})[0],204)
        entry=next(body["id"] for code,body in results if code==201)
        self.assertEqual(self.manager.request(path+f"/attendance/{entry}","PUT",{"present":True})[0],204)
        self.assertEqual(self.manager.request(path)[1]["casting"]["present"],1)

    def test_reverse_time_range_and_missing_time(self):
        _, data = self.casting("09:00", "11:00")
        self.assertEqual(self.manager.request("/api/records/castings","POST",{**data, "end_time":"08:00"})[0], 400)
        unscheduled = self.create("castings",{**data,"start_time":None,"end_time":None})
        self.assertEqual(self.manager.request("/api/records/entries","POST",self.entry(unscheduled,"Затверджено"))[0],409)


if __name__ == "__main__":
    unittest.main(verbosity=2)
