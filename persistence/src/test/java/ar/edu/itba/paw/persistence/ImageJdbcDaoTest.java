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
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ImageJdbcDaoTest {

    private static final String IMAGES_TABLE = "images";
    private static final String IMAGE_ACCESS_TABLE = "image_access";

    private static final Long POPULATOR_IMAGE_ID = 2L;
    private static final Long POPULATOR_DELETABLE_IMAGE_ID = 4L;
    private static final Long POPULATOR_USER_ID = 1L;
    private static final byte[] POPULATOR_IMAGE_BYTES = new byte[]{10, 20, 30};

    @Autowired
    private ImageJdbcDao imageDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    public void testCreateImageReturnsPublicImage() {
        // 1. Arrange
        final byte[] bytes = new byte[]{1, 2, 3, 4, 5};

        // 2. Exercise
        final Image result = imageDao.createImage(bytes);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(result.getId());
        Assertions.assertArrayEquals(bytes, result.getBytes());
        Assertions.assertFalse(result.isProtected());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + result.getId() + " AND protected = FALSE"));
    }

    @Test
    public void testCreateProtectedImageReturnsProtectedImage() {
        // 1. Arrange
        final byte[] bytes = new byte[]{6, 7, 8};

        // 2. Exercise
        final Image result = imageDao.createProtectedImage(bytes);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(result.getId());
        Assertions.assertArrayEquals(bytes, result.getBytes());
        Assertions.assertTrue(result.isProtected());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + result.getId() + " AND protected = TRUE"));
    }

    @Test
    public void testCreateImagesReturnsPublicImagesInInputOrder() {
        // 1. Arrange
        final byte[] bytes1 = new byte[]{1, 2, 3};
        final byte[] bytes2 = new byte[]{4, 5, 6};
        final List<byte[]> bytes = Arrays.asList(bytes1, bytes2);

        // 2. Exercise
        final List<Image> result = imageDao.createImages(bytes);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
        Assertions.assertNotNull(result.get(0).getId());
        Assertions.assertNotNull(result.get(1).getId());
        Assertions.assertTrue(result.get(0).getId() < result.get(1).getId());
        Assertions.assertArrayEquals(bytes1, result.get(0).getBytes());
        Assertions.assertArrayEquals(bytes2, result.get(1).getBytes());
        Assertions.assertFalse(result.get(0).isProtected());
        Assertions.assertFalse(result.get(1).isProtected());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + result.get(0).getId() + " AND protected = FALSE"));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + result.get(1).getId() + " AND protected = FALSE"));
    }

    @Test
    public void testFindByIdWhenExistsReturnsImage() {
        // 1. Arrange
        final Long imageId = POPULATOR_IMAGE_ID;

        // 2. Exercise
        final Optional<Image> result = imageDao.findById(imageId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(imageId, result.get().getId());
        Assertions.assertArrayEquals(POPULATOR_IMAGE_BYTES, result.get().getBytes());
        Assertions.assertFalse(result.get().isProtected());
    }

    @Test
    public void testFindByIdWhenNotExistsReturnsEmptyOptional() {
        // 1. Arrange
        final Long imageId = 999L;

        // 2. Exercise
        final Optional<Image> result = imageDao.findById(imageId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testGrantAccessReturnsPersistedAccess() {
        // 1. Arrange
        final Long imageId = POPULATOR_DELETABLE_IMAGE_ID;
        final Long userId = POPULATOR_USER_ID;

        // 2. Exercise
        imageDao.grantAccess(imageId, userId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGE_ACCESS_TABLE,
                "image_id = " + imageId + " AND user_id = " + userId));
    }

    @Test
    public void testGrantAccessWhenMultipleUsersReturnsPersistedAccesses() {
        // 1. Arrange
        final Long imageId = POPULATOR_DELETABLE_IMAGE_ID;
        final Long userId1 = POPULATOR_USER_ID;
        final Long userId2 = 2L;

        // 2. Exercise
        imageDao.grantAccess(imageId, Arrays.asList(userId1, userId2));

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGE_ACCESS_TABLE,
                "image_id = " + imageId + " AND user_id = " + userId1));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGE_ACCESS_TABLE,
                "image_id = " + imageId + " AND user_id = " + userId2));
    }

    @Test
    public void testHasAccessWhenExistsReturnsTrue() {
        // 1. Arrange
        final Long imageId = POPULATOR_IMAGE_ID;
        final Long userId = POPULATOR_USER_ID;

        // 2. Exercise
        final boolean result = imageDao.hasAccess(imageId, userId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testHasAccessWhenNotExistsReturnsFalse() {
        // 1. Arrange
        final Long imageId = POPULATOR_DELETABLE_IMAGE_ID;
        final Long userId = POPULATOR_USER_ID;

        // 2. Exercise
        final boolean result = imageDao.hasAccess(imageId, userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testDeleteByIdReturnsDeletedImage() {
        // 1. Arrange
        final Long imageId = POPULATOR_DELETABLE_IMAGE_ID;

        // 2. Exercise
        imageDao.deleteById(imageId);

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + imageId));
    }

    @Test
    public void testDeleteByIdsReturnsDeletedImages() {
        // 1. Arrange
        final Long imageId1 = 100L;
        final Long imageId2 = 101L;
        jdbcTemplate.update("INSERT INTO images (id, bytes, protected) VALUES (?, ?, FALSE)", imageId1, new byte[]{1, 2, 3});
        jdbcTemplate.update("INSERT INTO images (id, bytes, protected) VALUES (?, ?, FALSE)", imageId2, new byte[]{4, 5, 6});

        // 2. Exercise
        imageDao.deleteByIds(Arrays.asList(imageId1, imageId2));

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + imageId1));
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + imageId2));
    }
}
