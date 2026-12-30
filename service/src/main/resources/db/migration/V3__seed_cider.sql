-- M1: seed ONE template — cider (primary 14 d → Rack to secondary → age 60 d → Bottle).

INSERT INTO program_template (key, name, type) VALUES
    ('cider', 'Cider', 'cider');

INSERT INTO stage (template_id, ord, name, duration_value, duration_unit,
                   recurring_action, recurring_interval_d, exit_action, auto_advance)
SELECT id, 0, 'Primary fermentation', 14, 'd', NULL, NULL, 'Rack to secondary', true
FROM program_template WHERE key = 'cider';

INSERT INTO stage (template_id, ord, name, duration_value, duration_unit,
                   recurring_action, recurring_interval_d, exit_action, auto_advance)
SELECT id, 1, 'Aging', 60, 'd', NULL, NULL, 'Bottle', true
FROM program_template WHERE key = 'cider';
