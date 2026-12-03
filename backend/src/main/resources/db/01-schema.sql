BEGIN;
CREATE TABLE clients (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name varchar(100) NOT NULL CHECK (trim(name) <> ''),
    contact varchar(160) NOT NULL CHECK (trim(contact) <> '')
);
CREATE TABLE projects (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    client_id bigint NOT NULL REFERENCES clients(id),
    title varchar(120) NOT NULL CHECK (trim(title) <> ''),
    brief varchar(500) NOT NULL CHECK (trim(brief) <> '')
);
CREATE TABLE castings (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id bigint NOT NULL REFERENCES projects(id),
    title varchar(120) NOT NULL CHECK (trim(title) <> ''),
    event_date date NOT NULL,
    start_time time,
    end_time time,
    location varchar(160) NOT NULL CHECK (trim(location) <> '')
);
CREATE TABLE models (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name varchar(100) NOT NULL CHECK (trim(name) <> ''),
    specialty varchar(100) NOT NULL CHECK (trim(specialty) <> ''),
    contact varchar(160) NOT NULL CHECK (trim(contact) <> '')
);
CREATE TABLE entries (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    casting_id bigint NOT NULL REFERENCES castings(id),
    model_id bigint NOT NULL REFERENCES models(id),
    status varchar(20) NOT NULL CHECK (status IN ('Подано','Затверджено','Резерв','Відхилено')),
    UNIQUE (casting_id, model_id)
);
CREATE INDEX castings_date_idx ON castings(event_date);
CREATE INDEX projects_client_idx ON projects(client_id);
CREATE INDEX castings_project_idx ON castings(project_id);
CREATE INDEX entries_model_idx ON entries(model_id);
COMMIT;
