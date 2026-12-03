-- Демонстраційні дані для нової БД
BEGIN;
INSERT INTO clients(name, contact) VALUES
('Ательє Лінія','studio@example.org'),('Журнал Форма','editor@example.org');
INSERT INTO projects(client_id,title,brief) VALUES
(1,'Тиха геометрія','Каталог лляної колекції та редакційна зйомка.'),
(2,'Портрет міста','Серія вуличних портретів для весняного випуску.');
INSERT INTO castings(project_id,title,event_date,start_time,end_time,location) VALUES
(1,'Студійний відбір','2027-03-12','10:00','12:00','Київ · студія 04'),
(1,'Примірка колекції','2027-03-15','12:00','14:00','Київ · ательє Лінія'),
(2,'Вуличний портрет','2027-04-02','11:00','13:00','Львів · площа Ринок');
INSERT INTO models(name,specialty,contact) VALUES
('Софія Клен','Каталог','sofia@example.org'),
('Марко Сивий','Портрет','marko@example.org'),
('Ірина Лісова','Подіум','iryna@example.org'),
('Данило Терен','Каталог','danylo@example.org');
INSERT INTO entries(casting_id,model_id,status) VALUES
(1,1,'Затверджено'),(1,2,'Резерв'),(2,1,'Подано'),(3,3,'Затверджено');
COMMIT;
