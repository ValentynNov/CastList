SELECT m.name AS model, c.title AS casting, c.event_date, m.contact
FROM entries e
JOIN models m ON m.id = e.model_id
JOIN castings c ON c.id = e.casting_id
WHERE c.project_id = :project AND e.status = 'Затверджено'
ORDER BY c.event_date, m.name, e.id
