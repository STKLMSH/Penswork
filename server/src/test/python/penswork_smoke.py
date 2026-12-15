import os
import json
import socket
import time
from contextlib import contextmanager

# --- Роль ---
CLIENT, EMPLOYER, ADMIN = 'CLIENT', 'EMPLOYER', 'ADMIN'
# --- Вид пенсии ---
STANDARD, PREFERENTIAL = 'STANDARD', 'PREFERENTIAL'
# --- Статус ---
QUEUED, APPROVED, REJECTED = 'QUEUED', 'APPROVED', 'REJECTED'
DRAFT, PENDING, PUBLISHED = 'DRAFT', 'PENDING', 'PUBLISHED'
SUBMITTED, ACCEPTED = 'SUBMITTED', 'ACCEPTED'

# --- Код ответа сервера ---
OK = 'OK'
AUTH_REQUIRED, FORBIDDEN, CONFLICT = 'AUTH_REQUIRED', 'FORBIDDEN', 'CONFLICT'
BAD_REQUEST, INVALID_CREDENTIALS = 'BAD_REQUEST', 'INVALID_CREDENTIALS'

# --- Соединение ---
SERVER_HOST = '127.0.0.1'
SOCKET_TIMEOUT_SECONDS = 5

# --- Пользователи ---
SEEDED_USERS = 14        # те что создаются после схемы V002_demo.sql
REGISTERED_USERS = 4     # пользователи из этого теста
TOTAL_USERS = SEEDED_USERS + REGISTERED_USERS
WRONG_PASSWORD = 'wrong'
TOO_LONG_PASSWORD = 'a' * 101

# --- Трудовая запись клиента и ожидаемый расчёт ---
JOB_START, JOB_END = '1990-01-01', '2020-01-01'
JOB_YEARS = 30
JOB_SALARY = 1000
EXPECTED_MONTHS = JOB_YEARS * 12            # 360
EXPECTED_PENSION = JOB_SALARY * 65 // 100   # 55% + 1% за каждый год сверх 20 = 65%
TIMELINE_YEARS = 5                          # горизонт графика назад и вперёд

# --- Ожидаемые итоги ----
EXPECTED_APPLICATIONS = 2    # APPROVED и REJECTED
EXPECTED_VACANCIES = 1
EXPECTED_NOTICES = 2
REJECT_REASON = 'Данные требуют уточнения'

# --- Ожидание уведомлений из Kafka ---
NOTICE_ATTEMPTS = 40
NOTICE_PAUSE_SECONDS = 0.5


@contextmanager
def session():
    with socket.create_connection((SERVER_HOST, int(os.environ['PENSWORK_SERVER_PORT'])),
                                  timeout=SOCKET_TIMEOUT_SECONDS) as conn:
        with conn.makefile('rwb') as pipe:
            def send(action, code=OK, **fields):
                pipe.write(json.dumps(dict(action=action, **fields), ensure_ascii=False).encode() + b'\n')
                pipe.flush()
                reply = json.loads(pipe.readline())
                assert reply['code'] == code, (action, code, reply)
                return reply['data']
            yield send


password = os.environ['PENSWORK_SETUP_PASSWORD']


def define(email, role, passport, organization=None):
    return dict(email=email, role=role, passportNumber=passport, organization=organization,
                firstName='Тест', lastName='Участник')


client = define('smoke.client@example.test', CLIENT, 'ab0000001')
other = define('smoke.other@example.test', CLIENT, 'AA000000000002')
employer = define('smoke.office@example.test', EMPLOYER, 'AB0000003', 'Тестовое бюро')
foreign = define('smoke.foreign@example.test', EMPLOYER, 'AB0000004', 'Другая организация')
admin = dict(email='admin@penswork.test', role=ADMIN)
registered = [client, other, employer, foreign]
assert len(registered) == REGISTERED_USERS


def login(send, profile):
    assert send('LOGIN', login=profile['email'].upper(), password=password)['role'] == profile['role']


with session() as send:
    send('PENSION_ADMIN_CASES', AUTH_REQUIRED)
    for account in registered:
        assert send('REGISTER', registration=account, password=password)['role'] == account['role']
    send('REGISTER', CONFLICT, registration=client | dict(email=client['email'].upper()),
         password=password)
    send('REGISTER', BAD_REQUEST, registration=client | dict(email='not-an-email'), password=password)
    send('REGISTER', BAD_REQUEST, registration=client | dict(email='long@example.test'),
         password=TOO_LONG_PASSWORD)
    send('REGISTER', BAD_REQUEST, registration=employer | dict(organization=' '), password=password)
    send('REGISTER', CONFLICT, registration=client | dict(email='smoke.duplicate@example.test'),
         password=password)
    send('REGISTER', BAD_REQUEST, registration=client | dict(role=ADMIN), password=password)
    send('LOGIN', INVALID_CREDENTIALS, login=client['email'], password=WRONG_PASSWORD)
    login(send, client)
    send('ADMIN_USERS', FORBIDDEN)
    send('ADMIN_DELETE_USER', FORBIDDEN, id=1)
    send('ADMIN_VACANCIES', FORBIDDEN)
    send('PENSION_SUBMIT', CONFLICT, pensionType=STANDARD)
    assert send('EMPLOYMENT_HISTORY')['records'] == []
    assert send('FORECAST_TIMELINE', pensionType=STANDARD)['fixedSalary'] == []
    job = dict(employer='Организация', position='Специалист',
               startDate=JOB_START, endDate=JOB_END, monthlySalary=JOB_SALARY)
    send('EMPLOYMENT_ADD', employment=job)
    send('EMPLOYMENT_ADD', BAD_REQUEST, employment=job)
    history = send('EMPLOYMENT_HISTORY')
    assert history['insuranceMonths'] == EXPECTED_MONTHS, history
    assert history['records'][0]['startDate'] == JOB_START
    graph = send('FORECAST_TIMELINE', pensionType=STANDARD)
    assert graph['current']['monthlyAmount'] == EXPECTED_PENSION
    assert [point['offset'] for point in graph['past']] == list(range(-TIMELINE_YEARS, 0))
    assert [point['offset'] for point in graph['fixedSalary']] == list(range(TIMELINE_YEARS + 1))
    assert graph['risingSalary'][-1]['amount'] > graph['fixedSalary'][-1]['amount'] > EXPECTED_PENSION
    approved = send('PENSION_SUBMIT', pensionType=STANDARD)
    send('PENSION_SUBMIT', CONFLICT, pensionType=STANDARD)
    assert send('PENSION_CASES')[0]['status'] == QUEUED
    send('PENSION_START_REVIEW', FORBIDDEN, id=approved)
    send('LOGOUT')
    send('PENSION_CASES', AUTH_REQUIRED)

with session() as send:
    login(send, other)
    assert send('PENSION_CASES') == []
    assert send('PENSION_NOTICES') == []

with session() as send:
    login(send, admin)
    send('PENSION_APPROVE', FORBIDDEN, id=approved)
    send('PENSION_START_REVIEW', id=approved)
    send('PENSION_APPROVE', id=approved)
    case = send('PENSION_ADMIN_CASES')[0]
    assert case['status'] == APPROVED and case['assignedAmount'] == EXPECTED_PENSION and case['createdAt']
    assert len(send('ADMIN_USERS')) == TOTAL_USERS

with session() as send:
    login(send, client)
    rejected = send('PENSION_SUBMIT', pensionType=PREFERENTIAL)

with session() as send:
    login(send, admin)
    send('PENSION_START_REVIEW', id=rejected)
    send('PENSION_REJECT', BAD_REQUEST, id=rejected, reason=' ')
    send('PENSION_REJECT', id=rejected, reason=REJECT_REASON)
    rejected_case = next(case for case in send('PENSION_ADMIN_CASES') if case['id'] == rejected)
    assert rejected_case['rejectionReason'] == REJECT_REASON

with session() as send:
    login(send, employer)
    vacancy = dict(title='Испытатель', city='Минск', description='Проверять работу приложения',
                   employmentType='FULL_TIME', workMode='HYBRID')
    send('VACANCY_CREATE', vacancy=vacancy)
    draft = send('EMPLOYER_VACANCIES')[0]
    assert draft['publication'] == DRAFT
    vacancy_id = draft['id']

with session() as send:
    login(send, client)
    assert send('VACANCIES') == []
    send('VACANCY_APPLY', CONFLICT, id=vacancy_id)

with session() as send:
    login(send, foreign)
    assert send('EMPLOYER_VACANCIES') == []
    send('VACANCY_PUBLISH', CONFLICT, id=vacancy_id)

with session() as send:
    login(send, employer)
    assert send('VACANCY_PUBLISH', id=vacancy_id) == PENDING
    send('ADMIN_APPROVE_VACANCY', FORBIDDEN, id=vacancy_id)

with session() as send:
    login(send, client)
    assert send('VACANCIES') == []
    send('VACANCY_APPLY', CONFLICT, id=vacancy_id)

with session() as send:
    login(send, admin)
    assert [row['id'] for row in send('ADMIN_VACANCIES')] == [vacancy_id]
    send('ADMIN_REJECT_VACANCY', BAD_REQUEST, id=vacancy_id, reason=' ')
    assert send('ADMIN_REJECT_VACANCY', id=vacancy_id, reason=REJECT_REASON) == REJECTED
    assert send('ADMIN_VACANCIES') == []
    send('ADMIN_APPROVE_VACANCY', CONFLICT, id=vacancy_id)

with session() as send:
    login(send, employer)
    vacancy = send('EMPLOYER_VACANCIES')[0]
    assert vacancy['publication'] == REJECTED and vacancy['rejectionReason'] == REJECT_REASON
    assert send('VACANCY_PUBLISH', id=vacancy_id) == PENDING
    assert send('EMPLOYER_VACANCIES')[0]['rejectionReason'] is None

with session() as send:
    login(send, admin)
    assert send('ADMIN_APPROVE_VACANCY', id=vacancy_id) == PUBLISHED
    send('ADMIN_APPROVE_VACANCY', CONFLICT, id=vacancy_id)

with session() as send:
    login(send, client)
    assert send('VACANCIES')[0]['id'] == vacancy_id
    send('VACANCY_APPLY', id=vacancy_id)
    send('VACANCY_APPLY', CONFLICT, id=vacancy_id)
    assert send('VACANCIES')[0]['myResponse'] == SUBMITTED
    for case in send('PENSION_CASES'):
        assert case['status'] in {APPROVED, REJECTED}

with session() as send:
    login(send, employer)
    reply = send('VACANCY_RESPONSES')[0]['id']

with session() as send:
    login(send, foreign)
    assert send('VACANCY_RESPONSES') == []
    send('VACANCY_ACCEPT', CONFLICT, id=reply)

with session() as send:
    login(send, employer)
    send('VACANCY_ACCEPT', id=reply)
    send('VACANCY_REJECT', CONFLICT, id=reply)

with session() as send:
    login(send, client)
    assert send('VACANCIES')[0]['myResponse'] == ACCEPTED

with session() as send:
    login(send, employer)
    send('VACANCY_HIDE', id=vacancy_id)

with session() as send:
    login(send, client)
    assert send('VACANCIES') == []

with session() as send:
    login(send, admin)
    assert send('ADMIN_DASHBOARD') == dict(users=TOTAL_USERS, applications=EXPECTED_APPLICATIONS,
                                           vacancies=EXPECTED_VACANCIES)
    assert {(row['pensionType'], row['status'], row['count']) for row in send('PENSION_STATISTICS')} == {
        (STANDARD, APPROVED, 1), (PREFERENTIAL, REJECTED, 1)
    }

with session() as send:
    login(send, client)
    for _ in range(NOTICE_ATTEMPTS):
        notices = send('PENSION_NOTICES')
        if len(notices) == EXPECTED_NOTICES:
            break
        time.sleep(NOTICE_PAUSE_SECONDS)
    assert {(row['applicationId'], row['status']) for row in notices} == {
        (approved, APPROVED), (rejected, REJECTED)
    }
    assert len({row['eventId'] for row in notices}) == len(notices) == EXPECTED_NOTICES

with session() as admin_send, session() as employer_send, session() as observer_send:
    login(admin_send, admin)
    login(employer_send, employer)
    login(observer_send, other)
    profiles = {row['login']: row for row in admin_send('ADMIN_USERS')}
    admin_send('ADMIN_DELETE_USER', CONFLICT, id=profiles[admin['email']]['id'])

    with session() as client_send:
        login(client_send, client)
        client_id = profiles[client['email']]['id']
        assert admin_send('ADMIN_DELETE_USER', id=client_id) == 'DELETED'
        client_send('PENSION_CASES', AUTH_REQUIRED)
        client_send('LOGIN', INVALID_CREDENTIALS, login=client['email'], password=password)
        admin_send('ADMIN_DELETE_USER', CONFLICT, id=client_id)

    assert len(admin_send('PENSION_ADMIN_CASES')) == EXPECTED_APPLICATIONS
    assert employer_send('VACANCY_RESPONSES')[0]['status'] == ACCEPTED
    assert employer_send('VACANCY_PUBLISH', id=vacancy_id) == PENDING
    assert admin_send('ADMIN_APPROVE_VACANCY', id=vacancy_id) == PUBLISHED
    assert observer_send('VACANCIES')[0]['id'] == vacancy_id
    assert admin_send('ADMIN_DELETE_USER', id=profiles[employer['email']]['id']) == 'DELETED'
    assert observer_send('VACANCIES') == []
    observer_send('VACANCY_APPLY', CONFLICT, id=vacancy_id)
    employer_send('EMPLOYER_VACANCIES', AUTH_REQUIRED)
    employer_send('LOGIN', INVALID_CREDENTIALS, login=employer['email'], password=password)
    assert {row['login'] for row in admin_send('ADMIN_USERS') if row['deleted']} == {
        client['email'], employer['email']
    }
    assert admin_send('ADMIN_DASHBOARD')['users'] == TOTAL_USERS - 2

print('PostgreSQL / real TCP passed: registration, ACL, pension workflows, vacancy moderation and account deletion.')
