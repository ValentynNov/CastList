package ua.agency.auth;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import ua.agency.castings.CastingScheduleService;
import ua.agency.castings.CastingScheduleService.ScheduleConflict;
import ua.agency.entries.*;

@RestController
@Transactional
public class CastingWorkflow {
    private final JdbcClient db;
    private final CastingScheduleService schedule;
    public CastingWorkflow(JdbcClient db, CastingScheduleService schedule) {
        this.db = db;
        this.schedule = schedule;
    }
    public record Publication(int capacity, LocalDate deadline, String specialty, boolean published) {}
    public record Period(LocalDate day, LocalTime begins, LocalTime ends) {}
    public record Attendance(boolean present) {}
    public record Reply(boolean accept) {}

    @GetMapping("/api/work/{id}")
    public Map<String,Object> details(@PathVariable long id) {
        return Map.of("casting",db.sql("SELECT capacity,deadline,specialty,published,approved,present,finished,accepting FROM casting_slots WHERE id=?").param(id).query().singleRow(),
            "candidates",db.sql("""
                SELECT f.*, e.id AS entry_id,e.status,e.attended,i.state,
                    (SELECT count(*) FROM portfolio p WHERE p.model_id=f.model_id) AS photos
                FROM casting_fit f LEFT JOIN entries e USING(casting_id,model_id)
                LEFT JOIN invitations i USING(casting_id,model_id)
                WHERE casting_id=? ORDER BY matches DESC, availability='Доступна' DESC,name,model_id
                """).param(id).query().listOfRows(),
            "reserve",db.sql("""
                SELECT e.id,f.name,f.availability FROM entries e JOIN casting_fit f USING(casting_id,model_id)
                WHERE casting_id=? AND status='Резерв' ORDER BY queue_position
                """).param(id).query().listOfRows());
    }
    @PutMapping("/api/work/{id}/publication")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void publish(@PathVariable long id,@RequestBody Publication p) {
        schedule.lockSchedule();
        if (p.capacity()<1 || p.deadline()==null || p.specialty()==null || p.specialty().length()>100)
            throw new IllegalArgumentException("Перевірте кількість місць, спеціалізацію та дату завершення прийому.");
        int changed=db.sql("""
            UPDATE castings SET capacity=?,deadline=?,specialty=?,published=?
            WHERE id=? AND event_date>=? AND (NOT ? OR start_time IS NOT NULL)
            AND (SELECT approved FROM casting_slots WHERE id=?)<=?
            """).params(p.capacity(),p.deadline(),p.specialty().trim(),p.published(),id,p.deadline(),p.published(),id,p.capacity()).update();
        if(changed==0) throw new ScheduleConflict("Перевірте розклад, дедлайн і кількість затверджених моделей.");
    }
    @GetMapping("/api/me/open")
    public List<Map<String,Object>> open(Principal user) {
        return db.sql("""
            SELECT c.id,c.title,c.event_date,c.start_time,c.end_time,c.location,c.deadline,c.specialty,c.capacity,c.approved,e.status,i.state
            FROM casting_slots c LEFT JOIN entries e ON e.casting_id=c.id AND e.model_id=?
            LEFT JOIN invitations i ON i.casting_id=c.id AND i.model_id=?
            WHERE c.accepting ORDER BY c.event_date,c.start_time,c.id
            """).params(id(user),id(user)).query().listOfRows();
    }
    private long id(Principal user) { return ModelPortal.modelId(user.getName()); }
    private void requireOpen(long casting) {
        schedule.lockSchedule();
        if(!db.sql("SELECT EXISTS(SELECT 1 FROM casting_slots WHERE id=? AND accepting)").param(casting).query(Boolean.class).single())
            throw new ScheduleConflict("Прийом заявок закрито.");
    }
    @PostMapping("/api/me/open/{casting}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void apply(@PathVariable long casting,Principal user) {
        requireOpen(casting);
        schedule.register(new CastingEntry(null,casting,id(user),EntryStatus.SUBMITTED),user.getName());
        db.sql("UPDATE invitations SET state='Прийнято' WHERE casting_id=? AND model_id=? AND state='Очікує'").params(casting,id(user)).update();
    }
    @DeleteMapping("/api/me/entries/{entry}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable long entry,Principal user) {
        schedule.lockSchedule();
        boolean allowed=db.sql("""
            SELECT EXISTS(SELECT 1 FROM entries e JOIN castings c ON c.id=e.casting_id
            WHERE e.id=? AND model_id=? AND status IN ('Подано','Резерв','Затверджено')
            AND (c.event_date+coalesce(c.start_time,time '00:00'))>now() AT TIME ZONE 'Europe/Kyiv')
            """).params(entry,id(user)).query(Boolean.class).single();
        if(!allowed) throw new ScheduleConflict("Цю заявку неможливо відкликати.");
        schedule.withdraw(entry,user.getName());
    }
    @PostMapping("/api/work/{casting}/invite/{model}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void invite(@PathVariable long casting,@PathVariable long model) {
        requireOpen(casting);
        int n=db.sql("""
            INSERT INTO invitations(casting_id,model_id) SELECT ?,? WHERE NOT EXISTS
            (SELECT 1 FROM entries WHERE casting_id=? AND model_id=?) ON CONFLICT DO NOTHING
            """).params(casting,model,casting,model).update();
        if(n==0) throw new ScheduleConflict("Для цієї моделі вже існує заявка або запрошення.");
    }
    @PutMapping("/api/me/invitations/{casting}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void reply(@PathVariable long casting,@RequestBody Reply reply,Principal user) {
        requireOpen(casting);
        int n=db.sql("UPDATE invitations SET state=? WHERE casting_id=? AND model_id=? AND state='Очікує'")
            .params(reply.accept()?"Прийнято":"Відмовлено",casting,id(user)).update();
        if(n==0) throw new ScheduleConflict("Запрошення вже опрацьовано або відсутнє.");
        if(reply.accept()) apply(casting,user);
    }
    @GetMapping("/api/me/unavailable")
    public List<Map<String,Object>> periods(Principal user) {
        return db.sql("SELECT id,day,begins,ends FROM unavailable WHERE model_id=? ORDER BY day,begins").param(id(user)).query().listOfRows();
    }
    @PostMapping("/api/me/unavailable")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void block(@RequestBody Period p,Principal user) {
        if(p.day()==null || p.begins()==null || p.ends()==null || !p.begins().isBefore(p.ends()))
            throw new IllegalArgumentException("Вкажіть дату й коректний інтервал.");
        schedule.lockSchedule();
        boolean busy=db.sql("""
            SELECT EXISTS(SELECT 1 FROM entries e JOIN castings c ON c.id=e.casting_id
            WHERE model_id=? AND status='Затверджено' AND event_date=?
            AND (start_time IS NULL OR (start_time<? AND ?<end_time)))
            """).params(id(user),p.day(),p.ends(),p.begins()).query(Boolean.class).single();
        if(busy) throw new ScheduleConflict("На цей час уже підтверджено участь.");
        db.sql("INSERT INTO unavailable(model_id,day,begins,ends) VALUES(?,?,?,?)").params(id(user),p.day(),p.begins(),p.ends()).update();
    }
    @DeleteMapping("/api/me/unavailable/{period}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void unblock(@PathVariable long period,Principal user) {
        db.sql("DELETE FROM unavailable WHERE id=? AND model_id=?").params(period,id(user)).update();
    }
    @PostMapping("/api/work/{casting}/reserve/{entry}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void promote(@PathVariable long casting,@PathVariable long entry,Principal manager) {
        schedule.lockSchedule();
        var first=db.sql("""
            SELECT e.id,e.model_id FROM entries e JOIN casting_fit f USING(casting_id,model_id)
            JOIN casting_slots c ON c.id=e.casting_id
            WHERE e.casting_id=? AND e.status='Резерв' AND f.availability='Доступна'
            AND c.event_date+c.start_time > now() AT TIME ZONE 'Europe/Kyiv'
            ORDER BY e.queue_position LIMIT 1
            """).param(casting).query((rs,i)->new CastingEntry(rs.getLong("id"),casting,rs.getLong("model_id"),EntryStatus.APPROVED))
            .optional().orElseThrow(()->new ScheduleConflict("У черзі немає доступної моделі."));
        if(first.id()!=entry) throw new ScheduleConflict("Черга змінилася. Оновіть картку.");
        schedule.decide(entry,first,manager.getName());
    }
    @PutMapping("/api/work/{casting}/attendance/{entry}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void attend(@PathVariable long casting,@PathVariable long entry,@RequestBody Attendance a) {
        schedule.lockSchedule();
        int n=db.sql("""
            UPDATE entries SET attended=? WHERE id=? AND casting_id=? AND status='Затверджено'
            AND EXISTS(SELECT 1 FROM casting_slots WHERE id=? AND finished)
            """).params(a.present(),entry,casting,casting).update();
        if(n==0) throw new ScheduleConflict("Відмітка доступна для затвердженої моделі після завершення кастингу.");
    }
    @GetMapping("/api/work/projects")
    public List<Map<String,Object>> totals() {
        return db.sql("""
            SELECT p.id AS project_id,p.title,c.title AS casting,c.capacity,c.approved,c.present FROM projects p
            JOIN casting_slots c ON c.project_id=p.id ORDER BY p.id,c.event_date,c.id
            """).query().listOfRows();
    }
}
