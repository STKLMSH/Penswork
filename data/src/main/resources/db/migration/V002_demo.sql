BEGIN;

INSERT INTO users (login, full_name, role_code, email) VALUES
            ('client-01', 'Геннадий Герасимович', 'CLIENT', 'client-01@penswork.test'),
            ('client-02', 'Анна Савицкая', 'CLIENT', 'client-02@penswork.test'),
            ('client-03', 'Алексей Волков', 'CLIENT', 'client-03@penswork.test'),
            ('client-04', 'Ирина Белова', 'CLIENT', 'client-04@penswork.test'),
            ('client-05', 'Павел Козлов', 'CLIENT', 'client-05@penswork.test'),
            ('client-06', 'Татьяна Мороз', 'CLIENT', 'client-06@penswork.test'),
            ('client-07', 'Дмитрий Новик', 'CLIENT', 'client-07@penswork.test'),
            ('client-08', 'Дарья Климова', 'CLIENT', 'client-08@penswork.test'),
            ('client-09', 'Сергей Ковалёв', 'CLIENT', 'client-09@penswork.test'),
            ('client-10', 'Ольга Кравцова', 'CLIENT', 'client-10@penswork.test'),
            ('employer-01', 'Анна Смирнова', 'EMPLOYER', 'employer-01@penswork.test'),
            ('employer-02', 'Игорь Руденко', 'EMPLOYER', 'employer-02@penswork.test'),
            ('employer-03', 'Марина Панкова', 'EMPLOYER', 'employer-03@penswork.test'),
            ('admin', 'Владимир Владимирович', 'ADMIN', 'admin@penswork.test')
    ON CONFLICT (login) DO NOTHING;

INSERT INTO client_profiles (user_id, personal_number)
SELECT u.id, demo.personal_number
FROM (VALUES
          ('client-01', 'AA9000001'),
          ('client-02', 'AA9000002'),
          ('client-03', 'AA9000003'),
          ('client-04', 'AA9000004'),
          ('client-05', 'AA9000005'),
          ('client-06', 'AA9000006'),
          ('client-07', 'AA9000007'),
          ('client-08', 'AA9000008'),
          ('client-09', 'AA9000009'),
          ('client-10', 'AA9000010')
     ) AS demo(login, personal_number)
         JOIN users u ON u.login = demo.login AND u.role_code = 'CLIENT'
    ON CONFLICT (user_id) DO NOTHING;

INSERT INTO employer_profiles (user_id, organization_name, representative_passport_number)
SELECT u.id, demo.organization_name, demo.passport
FROM (VALUES
          ('employer-01', 'ООО «Меридиан»', 'AA9000101'),
          ('employer-02', 'ООО «Вектор Проект»', 'AA9000102'),
          ('employer-03', 'ООО «Маяк Сервис»', 'AA9000103')
     ) AS demo(login, organization_name, passport)
         JOIN users u ON u.login = demo.login AND u.role_code = 'EMPLOYER'
    ON CONFLICT (user_id) DO NOTHING;

INSERT INTO employment_records (client_id, employer, position, start_date, end_date, monthly_salary)
SELECT u.id, demo.employer, demo.position, demo.start_date, demo.end_date, demo.salary
FROM (VALUES
          ('client-01', 'ООО Тмыв', 'Продавец-консультант', DATE '1999-05-24', DATE '2009-06-07', 1000.00),
          ('client-01', 'ООО Греб', 'Старший продавец-консультант', DATE '2009-09-11', NULL, 2000.00),
          ('client-02', 'ООО «Меридиан»', 'Инженер-проектировщик', DATE '1994-08-01', DATE '2011-06-30', 1350.00),
          ('client-02', 'ООО «Вектор Проект»', 'Ведущий инженер', DATE '2011-07-01', NULL, 2750.00),
          ('client-03', 'ООО «Маяк Сервис»', 'Техник по эксплуатации', DATE '2008-03-10', DATE '2022-10-31', 1400.00),
          ('client-03', 'ООО «Вектор Проект»', 'Инженер по эксплуатации', DATE '2022-11-01', NULL, 2150.00),
          ('client-04', 'ООО «Меридиан»', 'Бухгалтер', DATE '1999-02-01', DATE '2020-12-31', 1200.00),
          ('client-04', 'ООО «Маяк Сервис»', 'Главный бухгалтер', DATE '2021-01-11', NULL, 2400.00),
          ('client-05', 'ООО «Вектор Проект»', 'Системный администратор', DATE '2019-08-05', NULL, 2250.00),
          ('client-06', 'ООО «Маяк Сервис»', 'Специалист по кадрам', DATE '2004-09-13', NULL, 1800.00),
          ('client-07', 'ООО «Меридиан»', 'Мастер участка', DATE '1997-04-14', DATE '2016-05-27', 1450.00),
          ('client-07', 'ООО «Вектор Проект»', 'Начальник участка', DATE '2016-06-01', NULL, 2600.00),
          ('client-08', 'ООО «Маяк Сервис»', 'Оператор клиентской службы', DATE '2023-02-06', NULL, 1150.00),
          ('client-09', 'ООО «Меридиан»', 'Механик', DATE '1995-06-05', DATE '2024-12-31', 1850.00),
          ('client-10', 'ООО «Вектор Проект»', 'Специалист по закупкам', DATE '2006-11-13', DATE '2018-03-30', 1250.00),
          ('client-10', 'ООО «Меридиан»', 'Менеджер по закупкам', DATE '2018-04-16', NULL, 1950.00)
     ) AS demo(login, employer, position, start_date, end_date, salary)
         JOIN users u ON u.login = demo.login
         JOIN client_profiles p ON p.user_id = u.id
    ON CONFLICT ON CONSTRAINT employment_no_overlap DO NOTHING;

COMMIT;