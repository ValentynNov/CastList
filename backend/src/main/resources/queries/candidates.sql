SELECT m.name AS model, m.specialty, e.status
FROM entries e
JOIN models m ON m.id = e.model_id
WHERE e.casting_id = :casting
ORDER BY m.name, e.id
