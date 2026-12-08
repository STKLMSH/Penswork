BEGIN;

INSERT INTO roles (code, title) VALUES
    ('CLIENT', 'Клиент'), ('ADMIN', 'Администратор');

INSERT INTO users (id, login, full_name, role_code) VALUES
    (1, '@sunboy', 'Геннадий Герасимович', 'CLIENT'),
    (100, 'admin', 'Владимир Владимирович', 'ADMIN');

SELECT setval(pg_get_serial_sequence('users', 'id'), (SELECT max(id) FROM users));

INSERT INTO client_profiles (user_id, personal_number)
VALUES (1, '3010160A001PB1');

INSERT INTO employment_records
    (client_id, employer, position, start_date, end_date, monthly_salary)
VALUES
    (1, 'ООО Тмыв', 'Продавец-консультант', '1999-05-24', '2009-06-07', 1000.00),
    (1, 'ООО Греб', 'Старший продавец-консультант', '2009-09-11', NULL, 2000.00);

COMMIT;