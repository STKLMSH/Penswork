BEGIN;

INSERT INTO roles (code, title) VALUES
    ('CLIENT', 'Соискатель'),
    ('EMPLOYER', 'Работодатель'),
    ('ADMIN', 'Администратор')
ON CONFLICT (code) DO UPDATE SET title = EXCLUDED.title;

CREATE TABLE employer_profiles (
    user_id bigint PRIMARY KEY REFERENCES users (id),
    organization_name text NOT NULL CHECK (btrim(organization_name) <> '')
);

CREATE TABLE vacancies (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employer_id bigint NOT NULL REFERENCES employer_profiles (user_id),
    title text NOT NULL CHECK (btrim(title) <> ''),
    description text NOT NULL CHECK (btrim(description) <> ''),
    city text NOT NULL CHECK (btrim(city) <> ''),
    employment_type text NOT NULL
       CHECK (employment_type IN ('FULL_TIME', 'PART_TIME', 'FLEXIBLE')),
    work_mode text NOT NULL
       CHECK (work_mode IN ('ONSITE', 'REMOTE', 'HYBRID')),
    salary_min numeric(14, 2) CHECK (salary_min >= 0),
    salary_max numeric(14, 2) CHECK (salary_max >= 0),
    publication_status text NOT NULL DEFAULT 'DRAFT'
       CHECK (publication_status IN ('DRAFT', 'PUBLISHED', 'HIDDEN')),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    CHECK (salary_min <= salary_max)
);

CREATE INDEX vacancies_by_employer ON vacancies (employer_id);

CREATE TABLE vacancy_applications (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    vacancy_id bigint NOT NULL REFERENCES vacancies (id),
    applicant_id bigint NOT NULL REFERENCES client_profiles (user_id),
    status text NOT NULL DEFAULT 'SUBMITTED'
      CHECK (status IN ('SUBMITTED', 'ACCEPTED', 'REJECTED')),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    decided_at timestamptz,
    CHECK ((status = 'SUBMITTED') = (decided_at IS NULL)),
    CONSTRAINT one_response_per_vacancy UNIQUE (vacancy_id, applicant_id)
);

CREATE INDEX vacancy_applications_by_applicant
    ON vacancy_applications (applicant_id);

COMMIT;