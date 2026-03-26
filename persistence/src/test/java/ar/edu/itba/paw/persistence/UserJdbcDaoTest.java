package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.User;//
import org.junit.jupiter.api.Assertions;//
import org.junit.jupiter.api.Test;//
import org.springframework.beans.factory.annotation.Autowired;//
import org.springframework.test.context.ContextConfiguration;//
import org.springframework.test.context.junit.jupiter.SpringExtension;//
import org.springframework.jdbc.core.JdbcTemplate;//
import org.springframework.test.jdbc.JdbcTestUtils;//
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;
import javax.sql.DataSource;//
import org.junit.jupiter.api.extension.ExtendWith;//
import org.junit.jupiter.api.BeforeEach;//

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class UserJdbcDaoTest {

    @Autowired
    private UserDao userDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    public void testCreateUserWhenUserDoesNotExist() {
        // 1. Arrange
        final String username = "[USERNAME]";
        final String email = "[EMAIL]";
        final String password = "[PASSWORD]";

        // 2. Exercise
        final User result = userDao.createUser(email, password, username);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(username, result.getUsername());
        Assertions.assertEquals(email, result.getEmail());
        Assertions.assertEquals(password, result.getPassword());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "users"));
    }

    @Test
    public void testCreateUserWhenUserDoesNotExist2() {
        // 1. Arrange
        final String username = "[USERNAME]";
        final String email = "[EMAIL2]";
        final String password = "[PASSWORD]";

        // 2. Exercise
        final User result = userDao.createUser(email, password, username);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(username, result.getUsername());
        Assertions.assertEquals(email, result.getEmail());
        Assertions.assertEquals(password, result.getPassword());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "users")); // ninguno de los 2 tests falla pq después de cada uno hace rollback
    }

}