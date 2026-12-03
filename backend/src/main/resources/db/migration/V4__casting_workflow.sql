ALTER TABLE castings ADD COLUMN capacity integer CHECK(capacity > 0),
 ADD COLUMN deadline date, ADD COLUMN specialty varchar(100) NOT NULL DEFAULT '',
 ADD COLUMN published boolean NOT NULL DEFAULT false,
 ADD CHECK (deadline IS NULL OR deadline <= event_date),
 ADD CHECK (NOT published OR (deadline IS NOT NULL AND capacity IS NOT NULL AND start_time IS NOT NULL));
CREATE TABLE unavailable (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, model_id bigint NOT NULL REFERENCES models ON DELETE CASCADE,
 day date NOT NULL, begins time NOT NULL, ends time NOT NULL, CHECK(begins < ends)
);
CREATE INDEX unavailable_model_day ON unavailable(model_id,day);
CREATE TABLE invitations (
 casting_id bigint REFERENCES castings ON DELETE CASCADE, model_id bigint REFERENCES models ON DELETE CASCADE,
 state text NOT NULL DEFAULT 'Очікує' CHECK(state IN ('Очікує','Прийнято','Відмовлено')), PRIMARY KEY(casting_id,model_id)
);
CREATE TABLE portfolio (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, model_id bigint NOT NULL REFERENCES models ON DELETE CASCADE,
 category varchar(80) NOT NULL, photo bytea NOT NULL
);
CREATE SEQUENCE reserve_position;
ALTER TABLE entries ADD COLUMN queue_position bigint, ADD COLUMN attended boolean;
UPDATE entries SET queue_position=nextval('reserve_position') WHERE status='Резерв';
CREATE FUNCTION track_entry() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF NEW.status='Резерв' AND (TG_OP='INSERT' OR OLD.status IS DISTINCT FROM NEW.status OR OLD.casting_id<>NEW.casting_id OR OLD.model_id<>NEW.model_id) THEN NEW.queue_position=nextval('reserve_position');
 ELSIF NEW.status<>'Резерв' THEN NEW.queue_position=NULL;
 END IF;
 IF NEW.status<>'Затверджено' OR (TG_OP='UPDATE' AND (OLD.casting_id<>NEW.casting_id OR OLD.model_id<>NEW.model_id)) THEN NEW.attended=NULL; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER track_entry BEFORE INSERT OR UPDATE ON entries FOR EACH ROW EXECUTE FUNCTION track_entry();
CREATE VIEW casting_slots AS
 SELECT c.*, (SELECT count(*) FROM entries e WHERE e.casting_id=c.id AND e.status='Затверджено') AS approved,
 (SELECT count(*) FROM entries e WHERE e.casting_id=c.id AND e.attended IS TRUE) AS present,
 (c.event_date + c.end_time <= now() AT TIME ZONE 'Europe/Kyiv') AS finished,
 (c.published AND c.deadline >= (now() AT TIME ZONE 'Europe/Kyiv')::date AND
  c.event_date + c.start_time > now() AT TIME ZONE 'Europe/Kyiv') AS accepting
 FROM castings c;
CREATE VIEW casting_fit AS
 SELECT c.id AS casting_id,m.id AS model_id,m.name,m.specialty,
 (c.specialty='' OR lower(m.specialty)=lower(c.specialty)) AS matches,
 CASE WHEN c.start_time IS NULL THEN 'Час не визначено'
 WHEN EXISTS(SELECT 1 FROM unavailable u WHERE u.model_id=m.id AND u.day=c.event_date AND u.begins<c.end_time AND c.start_time<u.ends)
 THEN 'Модель недоступна'
 WHEN EXISTS(SELECT 1 FROM entries e JOIN castings o ON o.id=e.casting_id WHERE e.model_id=m.id AND e.status='Затверджено' AND o.id<>c.id AND o.event_date=c.event_date AND (o.start_time IS NULL OR (o.start_time<c.end_time AND c.start_time<o.end_time)))
 THEN 'Інший кастинг' ELSE 'Доступна' END AS availability
 FROM castings c CROSS JOIN models m;
