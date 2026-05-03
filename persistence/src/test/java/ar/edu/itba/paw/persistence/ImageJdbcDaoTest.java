/*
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
public class ImageJdbcDaoTest {

    private static final String IMAGES_TABLE = "images";

    @Autowired
    private ImageDao imageDao;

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
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE, "id = " + result.getId()));
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        jdbcTemplate.update("INSERT INTO images (bytes) VALUES (?)", new byte[]{10, 20, 30});
        final Long imageId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM images", Long.class);

        // 2. Exercise
        final Optional<Image> result = imageDao.findById(imageId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(imageId, result.get().getId());
        Assertions.assertArrayEquals(new byte[]{10, 20, 30}, result.get().getBytes());
    }

    @Test
    public void testFindByIdWhenNotExists() {
        // 1. Arrange
        final Long imageId = 999L;

        // 2. Exercise
        final Optional<Image> result = imageDao.findById(imageId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testDeleteByIdWhenImageExists() {
        // 1. Arrange
        jdbcTemplate.update("INSERT INTO images (bytes) VALUES (?)", new byte[]{1, 2, 3});
        final Long imageId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM images", Long.class);

        // 2. Exercise
        imageDao.deleteById(imageId);

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTable(jdbcTemplate, "images"));
    }
}
*/