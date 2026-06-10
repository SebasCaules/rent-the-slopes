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

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.sql.DataSource;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ImageJpaDaoTest {

    private static final String IMAGES_TABLE = "images";
    private static final String IMAGE_ACCESS_TABLE = "image_access";
    private static final Long POPULATOR_IMAGE_ID = 2L;
    private static final byte[] POPULATOR_IMAGE_BYTES = new byte[]{10, 20, 30};
    // HSQLDB binary literals for the populator image bytes, used in DB-state assertions.
    // (PostgreSQL would write these as decode('0A141E','hex'); tests run only on HSQLDB.)
    private static final Long POPULATOR_IMAGE_ID_2 = 4L;
    private static final String POPULATOR_IMAGE_BYTES_HEX = "X'0A141E'";       // image id=2
    private static final String POPULATOR_IMAGE_2_BYTES_HEX = "X'040506'";     // image id=4
    private static final Long NON_EXISTENT_IMAGE_ID = 999L;
    private static final Long PROTECTED_IMAGE_ID = 7L;     // populator: protected = TRUE
    private static final Long PUBLIC_IMAGE_ID = POPULATOR_IMAGE_ID;   // image id=2, protected = FALSE
    private static final Long POPULATOR_USER_ID_WITH_ACCESS = 1L;
    private static final Long POPULATOR_USER_ID_WITHOUT_ACCESS = 2L;

    @Autowired
    private ImageJpaDao imageDao;

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager em;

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
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(result.getId());
        Assertions.assertArrayEquals(bytes, result.getBytes());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + result.getId()));
    }

    @Test
    public void testCopyImages() {
        // 1. Arrange
        final List<Long> sourceImageIds = List.of(POPULATOR_IMAGE_ID, POPULATOR_IMAGE_ID_2);

        // 2. Exercise
        final List<Long> newImageIds = imageDao.copyImages(sourceImageIds);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(2, newImageIds.size());
        Assertions.assertFalse(newImageIds.contains(POPULATOR_IMAGE_ID));
        Assertions.assertFalse(newImageIds.contains(POPULATOR_IMAGE_ID_2));
        // each new row holds a faithful copy of its source bytes + protected flag, positionally aligned
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + newImageIds.get(0) + " AND bytes = " + POPULATOR_IMAGE_BYTES_HEX + " AND protected = FALSE"));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + newImageIds.get(1) + " AND bytes = " + POPULATOR_IMAGE_2_BYTES_HEX + " AND protected = FALSE"));
        // the source rows are left untouched
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + POPULATOR_IMAGE_ID + " AND bytes = " + POPULATOR_IMAGE_BYTES_HEX + " AND protected = FALSE"));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + POPULATOR_IMAGE_ID_2 + " AND bytes = " + POPULATOR_IMAGE_2_BYTES_HEX + " AND protected = FALSE"));
    }

    @Test
    public void testCopyImagesWhenSingleSourceReturnsSingleNewId() {
        // 1. Arrange
        final List<Long> sourceImageIds = List.of(POPULATOR_IMAGE_ID);

        // 2. Exercise
        final List<Long> newImageIds = imageDao.copyImages(sourceImageIds);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, newImageIds.size());
        Assertions.assertNotEquals(POPULATOR_IMAGE_ID, newImageIds.get(0));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + newImageIds.get(0) + " AND bytes = " + POPULATOR_IMAGE_BYTES_HEX + " AND protected = FALSE"));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + POPULATOR_IMAGE_ID + " AND bytes = " + POPULATOR_IMAGE_BYTES_HEX + " AND protected = FALSE"));
    }

    @Test
    public void testCopyImagesWhenEmptyListReturnsEmptyList() {
        // 1. Arrange
        final List<Long> sourceImageIds = List.of();
        final int rowsBefore = JdbcTestUtils.countRowsInTable(jdbcTemplate, IMAGES_TABLE);

        // 2. Exercise
        final List<Long> result = imageDao.copyImages(sourceImageIds);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(List.of(), result);
        Assertions.assertEquals(rowsBefore, JdbcTestUtils.countRowsInTable(jdbcTemplate, IMAGES_TABLE));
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

    @Test
    public void testIsProtectedWhenImageIsProtectedReturnsTrue() {
        // 1. Arrange
        final Long imageId = PROTECTED_IMAGE_ID;

        // 2. Exercise
        final Boolean result = imageDao.isProtected(imageId);

        // 3. Assert
        Assertions.assertEquals(Boolean.TRUE, result);
    }

    @Test
    public void testIsProtectedWhenImageIsPublicReturnsFalse() {
        // 1. Arrange
        final Long imageId = PUBLIC_IMAGE_ID;

        // 2. Exercise
        final Boolean result = imageDao.isProtected(imageId);

        // 3. Assert
        Assertions.assertEquals(Boolean.FALSE, result);
    }

    @Test
    public void testIsProtectedWhenImageDoesNotExistReturnsNull() {
        // 1. Arrange
        final Long imageId = NON_EXISTENT_IMAGE_ID;

        // 2. Exercise
        final Boolean result = imageDao.isProtected(imageId);

        // 3. Assert
        Assertions.assertNull(result);
    }

    @Test
    public void testCreateProtectedImageCreatesProtectedRow() {
        // 1. Arrange
        final byte[] bytes = new byte[]{7, 8, 9};

        // 2. Exercise
        final Image result = imageDao.createProtectedImage(bytes);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + result.getId() + " AND protected = TRUE"));
    }

    @Test
    public void testCreateImagesCreatesMultipleRows() {
        // 1. Arrange
        final byte[] bytes1 = new byte[]{1, 2};
        final byte[] bytes2 = new byte[]{3, 4};
        final List<byte[]> bytesList = List.of(bytes1, bytes2);

        // 2. Exercise
        final List<Image> result = imageDao.createImages(bytesList);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(2, result.size());
        Assertions.assertNotNull(result.get(0).getId());
        Assertions.assertNotNull(result.get(1).getId());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + result.get(0).getId()));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + result.get(1).getId()));
    }

    @Test
    public void testGrantAccessSingleUserInsertsRow() {
        // 1. Arrange — image 1 exists; user 2 has no access to it (image_access only has (2,1))
        final Long imageId = 1L;
        final Long userId = 2L;

        // 2. Exercise
        imageDao.grantAccess(imageId, userId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGE_ACCESS_TABLE,
                "image_id = " + imageId + " AND user_id = " + userId));
    }

    @Test
    public void testGrantAccessMultipleUsersInsertsRows() {
        // 1. Arrange — image 1 exists; users 3 and 4 have no existing access to it
        final Long imageId = 1L;
        final Collection<Long> userIds = List.of(3L, 4L);

        // 2. Exercise
        imageDao.grantAccess(imageId, userIds);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGE_ACCESS_TABLE,
                "image_id = " + imageId + " AND user_id = 3"));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGE_ACCESS_TABLE,
                "image_id = " + imageId + " AND user_id = 4"));
    }

    @Test
    public void testHasAccessWhenAccessGrantedReturnsTrue() {
        // 1. Arrange — populator seeds image_access (image_id=2, user_id=1)
        final Long imageId = POPULATOR_IMAGE_ID;
        final Long userId = POPULATOR_USER_ID_WITH_ACCESS;

        // 2. Exercise
        final boolean result = imageDao.hasAccess(imageId, userId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testHasAccessWhenAccessNotGrantedReturnsFalse() {
        // 1. Arrange — user 2 has no entry in image_access for image 2
        final Long imageId = POPULATOR_IMAGE_ID;
        final Long userId = POPULATOR_USER_ID_WITHOUT_ACCESS;

        // 2. Exercise
        final boolean result = imageDao.hasAccess(imageId, userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testDeleteByIdWhenImageExistsRemovesFromDb() {
        // 1. Arrange — image 4 exists in the populator and has no foreign-key references
        final Long imageId = 4L;

        // 2. Exercise
        imageDao.deleteById(imageId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = " + imageId));
    }

    @Test
    public void testDeleteByIdsRemovesMultipleImages() {
        // 1. Arrange — insert two fresh images via JdbcTemplate (no foreign-key references)
        jdbcTemplate.update("INSERT INTO images (id, bytes, protected) VALUES (200, X'010203', FALSE)");
        jdbcTemplate.update("INSERT INTO images (id, bytes, protected) VALUES (201, X'040506', FALSE)");
        final Collection<Long> idsToDelete = List.of(200L, 201L);

        // 2. Exercise
        imageDao.deleteByIds(idsToDelete);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = 200"));
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, IMAGES_TABLE,
                "id = 201"));
    }
}
