package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ImageJpaDaoTest {

    private static final String IMAGES_TABLE = "images";
    private static final Long POPULATOR_IMAGE_ID = 2L;
    private static final byte[] POPULATOR_IMAGE_BYTES = new byte[]{10, 20, 30};
    private static final Long NON_EXISTENT_IMAGE_ID = 999L;

    @Autowired
    private ImageJpaDao imageDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    public void testCreateImage() {
        // 1. Arrange
        final byte[] bytes = new byte[]{1, 2, 3, 4, 5};

        // 2. Exercise
        final Image result = imageDao.createImage(bytes);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(result.getId());
        Assertions.assertArrayEquals(bytes, result.getBytes());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + result.getId()));
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        final Long imageId = POPULATOR_IMAGE_ID;

        // 2. Exercise
        final Optional<Image> result = imageDao.findById(imageId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(imageId, result.get().getId());
        Assertions.assertArrayEquals(POPULATOR_IMAGE_BYTES, result.get().getBytes());
    }

    @Test
    public void testFindByIdWhenNotExists() {
        // 1. Arrange
        final Long nonExistentId = NON_EXISTENT_IMAGE_ID;

        // 2. Exercise
        final Optional<Image> result = imageDao.findById(nonExistentId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }
}
