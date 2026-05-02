# Foreign Key Handling in DAO Tests

To test DAOs with referential integrity enabled, follow this pattern to ensure all foreign key constraints are respected.

## 1. Schema Configuration (`schema.sql`)

Enable foreign key constraints at the database level:

```sql
SET DATABASE REFERENTIAL_INTEGRITY TRUE;
```

Define tables in **parent-to-child order** to avoid FK violations during schema creation:

```sql
-- Base entities first
CREATE TABLE users (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    phone VARCHAR(20),
    language VARCHAR(10),
    is_verified BOOLEAN DEFAULT FALSE
);

CREATE TABLE coverages (
    id BIGINT PRIMARY KEY,
    coverage_name VARCHAR(100) NOT NULL
);

CREATE TABLE specialties (
    id BIGINT PRIMARY KEY,
    key VARCHAR(100) NOT NULL
);

-- Dependent tables (reference parent entities)
CREATE TABLE patients (
    patient_id BIGINT PRIMARY KEY,
    coverage_id BIGINT NOT NULL,
    FOREIGN KEY (patient_id) REFERENCES users(id),
    FOREIGN KEY (coverage_id) REFERENCES coverages(id)
);

CREATE TABLE doctors (
    doctor_id BIGINT PRIMARY KEY,
    rating DOUBLE DEFAULT 0,
    rating_count INT DEFAULT 0,
    image_id BIGINT,
    FOREIGN KEY (doctor_id) REFERENCES users(id)
);

CREATE TABLE doctor_specialties (
    doctor_id BIGINT NOT NULL,
    specialty_id BIGINT NOT NULL,
    PRIMARY KEY (doctor_id, specialty_id),
    FOREIGN KEY (doctor_id) REFERENCES doctors(doctor_id),
    FOREIGN KEY (specialty_id) REFERENCES specialties(id)
);

-- Child tables (can reference multiple parents)
CREATE TABLE appointments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    doctor_id BIGINT NOT NULL,
    patient_id BIGINT NOT NULL,
    specialty_id BIGINT NOT NULL,
    date TIMESTAMP NOT NULL,
    status VARCHAR(20) DEFAULT 'confirmado',
    reason VARCHAR(500),
    report VARCHAR(2000),
    FOREIGN KEY (doctor_id) REFERENCES doctors(doctor_id),
    FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
    FOREIGN KEY (specialty_id) REFERENCES specialties(id)
);
```

## 2. Test Data Population (`populator.sql`)

Insert all parent records **first** with **fixed, predictable IDs**.

This ensures every FK reference has a valid parent record:

```sql
-- 1. Insert base users
INSERT INTO users (id, name, last_name, email, password, phone, language, is_verified)
VALUES
    (1, 'John', 'Doe', 'john@example.com', 'hashedpassword', '123456789', 'en', true),
    (2, 'Jane', 'Smith', 'jane@example.com', 'hashedpassword', '987654321', 'es', true),
    (3, 'Michael', 'Johnson', 'michael@example.com', 'hashedpassword', '111111111', 'en', true);

-- 2. Insert coverages
INSERT INTO coverages (id, coverage_name)
VALUES
    (1, 'Coverage A'),
    (2, 'Coverage B');

-- 3. Insert specialties
INSERT INTO specialties (id, key)
VALUES
    (1, 'Cardiology'),
    (2, 'Neurology'),
    (3, 'Orthopedics');

-- 4. Create patient records (FK → users)
INSERT INTO patients (patient_id, coverage_id)
VALUES
    (1, 1),    -- user_id=1 (John), coverage_id=1
    (3, 2);    -- user_id=3 (Michael), coverage_id=2

-- 5. Create doctor records (FK → users)
INSERT INTO doctors (doctor_id, rating, rating_count)
VALUES
    (2, 4.5, 10);  -- user_id=2 (Jane)

-- 6. Assign specialties to doctors (FK → doctors + specialties)
INSERT INTO doctor_specialties (doctor_id, specialty_id)
VALUES
    (2, 1),
    (2, 2);

-- 7. Create appointments (FK → doctors + patients + specialties)
INSERT INTO appointments (doctor_id, patient_id, specialty_id, date, status, reason)
VALUES
    (2, 1, 1, '2025-04-29 10:00:00', 'confirmado', 'General checkup'),
    (2, 1, 1, '2025-04-30 10:00:00', 'confirmado', 'Follow-up'),
    (2, 3, 2, '2025-05-01 10:00:00', 'confirmado', 'Consultation');
```

## 3. Test Class Constants

Define `static final` constants matching the IDs from `populator.sql`.

This keeps test code synchronized with data setup:

```java
public class AppointmentDaoTest {
    
    private static final String APPOINTMENT_TABLE = "appointments";
    
    // User IDs (from populator.sql)
    private static final long PATIENT_ID = 1L;
    private static final long DOCTOR_ID = 2L;
    
    // Entity constants
    private static final String DOCTOR_NAME = "Jane";
    private static final String DOCTOR_LASTNAME = "Smith";
    private static final double DOCTOR_RATING = 4.5;
    private static final int DOCTOR_RATING_COUNT = 10;
    
    private static final String PATIENT_NAME = "John";
    private static final String PATIENT_LASTNAME = "Doe";
    private static final long COVERAGE_ID = 1L;
    
    // Lookup IDs
    private static final long SPECIALTY_ID = 1L;
    
    // ... rest of test class
}
```

## 4. Inserting Test Data with SimpleJdbcInsert

Use `SimpleJdbcInsert` with `Map.of()` to insert records that reference parent IDs.

The database automatically validates FK constraints:

```java
@BeforeEach
public void setUp() {
    jdbcTemplate = new JdbcTemplate(dataSource);
    insertAppointment = new SimpleJdbcInsert(dataSource)
        .withTableName("appointments")
        .usingGeneratedKeyColumns("id");
}

@Test
public void testCreateAppointment() {
    // 1. Arrange
    LocalDateTime appointmentDate = LocalDateTime.now().plusDays(1);
    
    // 2. Exercise
    insertAppointment.execute(Map.of(
        "doctor_id", DOCTOR_ID,        // FK → doctors(doctor_id)
        "patient_id", PATIENT_ID,      // FK → patients(patient_id)
        "specialty_id", SPECIALTY_ID,  // FK → specialties(id)
        "date", appointmentDate,
        "status", "confirmado"
    ));
    
    // 3. Assert
    int count = JdbcTestUtils.countRowsInTableWhere(
        jdbcTemplate,
        "appointments",
        "doctor_id = " + DOCTOR_ID + " AND patient_id = " + PATIENT_ID
    );
    Assertions.assertEquals(1, count);
}
```

**⚠️ Common FK Error:**
If you try to insert with an invalid FK ID (one that doesn't exist in the parent table), HSQLDB will throw:
```
org.hsqldb.HsqlException: integrity constraint violation: foreign key no parent
```

Solution: Always verify the referenced ID exists in `populator.sql`.

## 5. Isolation via @Transactional

Each test runs in its own transaction and rolls back after execution:

```java
@Rollback(true)
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class AppointmentDaoTest {
    // ...
}
```

**What this guarantees:**
- Before each test: `populator.sql` is re-run → all parent records are available
- During test: Any `INSERT`, `UPDATE`, `DELETE` is executed within a transaction
- After test: Entire transaction is rolled back → test leaves no state behind
- Next test: Starts fresh with clean data from `populator.sql`

## 6. Example: Multi-Level FK Test

Testing a query that joins multiple FK relationships:

```java
@Test
public void testGetAppointmentsByDoctor() {
    // 1. Arrange
    // Data already exists from populator.sql:
    // - user_id=2 (Jane) → doctor_id=2
    // - user_id=1 (John) → patient_id=1
    // - appointment(id=1, doctor_id=2, patient_id=1, specialty_id=1)
    
    long doctorId = DOCTOR_ID;  // 2L
    
    // 2. Exercise
    List<Appointment> appointments = appointmentDao.getByDoctor(doctorId);
    
    // 3. Assert
    Assertions.assertFalse(appointments.isEmpty());
    Assertions.assertTrue(appointments.stream()
        .allMatch(a -> a.getDoctor().getId() == doctorId)
    );
}
```

## Checklist: FK Setup Validation

- [ ] `schema.sql` has `SET DATABASE REFERENTIAL_INTEGRITY TRUE`
- [ ] Tables are defined in parent-to-child order (no forward FK references)
- [ ] `populator.sql` inserts parents before children
- [ ] All constant IDs in test class match `populator.sql`
- [ ] `SimpleJdbcInsert` uses existing IDs from constants
- [ ] Test class has `@Transactional` + `@Rollback(true)`
- [ ] `JdbcTestUtils.countRowsInTableWhere()` validates DB state
- [ ] FK error messages are checked if any constraint violations occur

## Debugging FK Violations

If you see: `integrity constraint violation: foreign key no parent`

**Steps:**
1. Check the FK column value in your `Map.of()` call
2. Verify that ID exists in the parent table in `populator.sql`
3. Ensure table names and column names match exactly
4. Review `schema.sql` for FK definition order and column mappings
