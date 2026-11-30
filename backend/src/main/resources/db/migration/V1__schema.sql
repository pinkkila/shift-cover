-- The whole schema. Flyway owns it; Spring Data JDBC never generates DDL.
-- Enums are stored as their Java names (varchar), with a CHECK that lists the allowed values.
-- The database is the last line of defense: the services check every rule first.

-- Lets one GiST exclusion constraint combine "same cleaner" (= on a bigint) with "overlapping time" (&&).
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE cleaner (
    id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name          varchar(100)     NOT NULL,
    last_name           varchar(100)     NOT NULL,
    home_lat            double precision NOT NULL,
    home_lon            double precision NOT NULL,
    -- Working hours apply Monday to Friday.
    work_start          time             NOT NULL,
    work_end            time             NOT NULL,
    -- Visit minutes plus the travel between visits.
    max_minutes_per_day integer          NOT NULL CHECK (max_minutes_per_day BETWEEN 60 AND 600),
    CONSTRAINT ck_cleaner_working_hours CHECK (work_start < work_end)
);

CREATE TABLE cleaner_restriction (
    cleaner_id bigint      NOT NULL REFERENCES cleaner (id),
    -- A work restriction, never the reason for it (e.g. an allergy).
    type       varchar(30) NOT NULL CHECK (type IN ('NO_DOGS', 'NO_CATS')),
    PRIMARY KEY (cleaner_id, type)
);

CREATE TABLE customer (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name     varchar(100)     NOT NULL,
    last_name      varchar(100)     NOT NULL,
    street_address varchar(200)     NOT NULL,
    postal_code    varchar(5)       NOT NULL CHECK (postal_code ~ '^[0-9]{5}$'),
    city           varchar(100)     NOT NULL,
    phone          varchar(30)      NOT NULL,
    lat            double precision NOT NULL,
    lon            double precision NOT NULL,
    -- Only the type, never a key box or door code.
    key_handling   varchar(30)      NOT NULL CHECK (key_handling IN ('AT_OFFICE', 'CUSTOMER_HOME', 'KEY_BOX')),
    -- An empty string when there are none.
    notes          varchar(300)     NOT NULL
);

CREATE TABLE customer_pet (
    customer_id bigint      NOT NULL REFERENCES customer (id),
    type        varchar(30) NOT NULL CHECK (type IN ('DOG', 'CAT')),
    PRIMARY KEY (customer_id, type)
);

CREATE TABLE contract (
    id                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id        bigint      NOT NULL REFERENCES customer (id),
    regular_cleaner_id bigint      NOT NULL REFERENCES cleaner (id),
    frequency          varchar(30) NOT NULL CHECK (frequency IN ('WEEKLY', 'BIWEEKLY')),
    -- Sets the weekday and, for BIWEEKLY, which weeks the visits fall on. Weekdays only (ISODOW 1-5), as in
    -- ScheduleRules.
    first_visit_date   date        NOT NULL CHECK (EXTRACT(ISODOW FROM first_visit_date) BETWEEN 1 AND 5),
    start_time         time        NOT NULL,
    duration_minutes   integer     NOT NULL CHECK (duration_minutes BETWEEN 30 AND 480)
);

CREATE TABLE visit (
    id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    contract_id         bigint      NOT NULL REFERENCES contract (id),
    customer_id         bigint      NOT NULL REFERENCES customer (id),
    assigned_cleaner_id bigint      NOT NULL REFERENCES cleaner (id),
    regular_cleaner_id  bigint      NOT NULL REFERENCES cleaner (id),
    -- Weekdays only (ISODOW 1-5), as in ScheduleRules.
    visit_date          date        NOT NULL CHECK (EXTRACT(ISODOW FROM visit_date) BETWEEN 1 AND 5),
    start_time          time        NOT NULL,
    duration_minutes    integer     NOT NULL CHECK (duration_minutes BETWEEN 30 AND 480),
    status              varchar(30) NOT NULL CHECK (status IN ('SCHEDULED', 'NEEDS_REASSIGNMENT', 'CANCELLED')),
    -- Optimistic locking (@Version): Spring Data JDBC sets and increments it.
    version             integer     NOT NULL,
    -- Not mapped in the Visit record, so Spring Data JDBC never tries to write it.
    -- tsrange (wall-clock time), not tstzrange: a generated column needs an immutable expression.
    -- STORED explicitly: Postgres 18 makes generated columns VIRTUAL by default, and the exclusion constraint's
    -- index needs a stored column.
    period              tsrange     NOT NULL GENERATED ALWAYS AS (
        tsrange(visit_date + start_time, visit_date + start_time + make_interval(mins => duration_minutes))
    ) STORED,
    -- No double booking, even when two requests race past the service check. The default [) bounds allow
    -- back-to-back visits (10-12 and 12-14), and cancelled visits block nothing. A violation (SQLSTATE 23P01)
    -- becomes 409 SCHEDULE_CONFLICT.
    CONSTRAINT ex_visit_cleaner_overlap
        EXCLUDE USING gist (assigned_cleaner_id WITH =, period WITH &&) WHERE (status <> 'CANCELLED')
);

-- The day board and the open visits are loaded by date.
CREATE INDEX ix_visit_visit_date ON visit (visit_date);

CREATE TABLE absence (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cleaner_id bigint      NOT NULL REFERENCES cleaner (id),
    -- Both inclusive.
    start_date date        NOT NULL,
    end_date   date        NOT NULL,
    -- Only the type, never a free-text reason: no diagnoses.
    type       varchar(30) NOT NULL CHECK (type IN ('SICK_LEAVE', 'CHILD_CARE_LEAVE', 'VACATION', 'OTHER')),
    -- No DEFAULT now(): the time always comes from the injected Clock.
    created_at timestamptz NOT NULL,
    -- 1 to 14 days.
    CONSTRAINT ck_absence_range CHECK (end_date - start_date BETWEEN 0 AND 13),
    -- An expression instead of a generated column, so the Absence record has nothing to leave unmapped.
    -- A violation (SQLSTATE 23P01) becomes 409 ABSENCE_EXISTS.
    CONSTRAINT ex_absence_cleaner_overlap
        EXCLUDE USING gist (cleaner_id WITH =, daterange(start_date, end_date, '[]') WITH &&)
);

CREATE TABLE change_event (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- At least one of the two is set.
    visit_id   bigint REFERENCES visit (id),
    absence_id bigint REFERENCES absence (id),
    type       varchar(30)  NOT NULL
        CHECK (type IN ('ABSENCE_REPORTED', 'VISIT_REASSIGNED', 'VISIT_RESCHEDULED', 'VISIT_CANCELLED')),
    actor      varchar(100) NOT NULL,
    -- Never names the absence type.
    summary    varchar(300) NOT NULL,
    -- No DEFAULT now(): the time always comes from the injected Clock.
    created_at timestamptz  NOT NULL,
    CONSTRAINT ck_change_event_target CHECK (visit_id IS NOT NULL OR absence_id IS NOT NULL)
);
