SELECT c.event_date, c.title AS casting, c.location, p.title AS project
FROM castings c
JOIN projects p ON p.id = c.project_id
WHERE c.event_date BETWEEN :start AND :finish
ORDER BY c.event_date, c.id
