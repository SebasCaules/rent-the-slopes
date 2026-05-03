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
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ProductImagesJdbcDaoTest {

    private static final String PRODUCT_IMAGES_TABLE = "product_images";

    private static final long POPULATOR_PRODUCT_ID = 1L;
    private static final long POPULATOR_PRODUCT_WITHOUT_IMAGES_ID = 2L;
    private static final long POPULATOR_IMAGE_ID_1 = 1L;
    private static final long POPULATOR_IMAGE_ID_2 = 2L;
    private static final long POPULATOR_IMAGE_ID_3 = 3L;
    private static final long POPULATOR_IMAGE_ID_4 = 4L;

    @Autowired
    private ProductImageDao productImageDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    public void testAddImagesWhenImagesExist() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_IMAGES_ID;
        final List<Image> images = List.of(new Image(POPULATOR_IMAGE_ID_4, null));

        // 2. Exercise
        productImageDao.addImages(productId, images);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCT_IMAGES_TABLE,
                "product_id = " + productId
                        + " AND image_id = " + POPULATOR_IMAGE_ID_4
                        + " AND position = 1"));
    }

    @Test
    public void testAddImagesWhenEmptyListDoesNothing() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_IMAGES_ID;
        final List<Image> images = Collections.emptyList();

        // 2. Exercise
        productImageDao.addImages(productId, images);

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCT_IMAGES_TABLE,
                "product_id = " + productId));
    }

    @Test
    public void testFindByProductIdWhenExists() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;

        // 2. Exercise
        final List<Image> result = productImageDao.findByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(3, result.size());
        Assertions.assertEquals(POPULATOR_IMAGE_ID_1, result.get(0).getId());
        Assertions.assertEquals(POPULATOR_IMAGE_ID_2, result.get(1).getId());
        Assertions.assertEquals(POPULATOR_IMAGE_ID_3, result.get(2).getId());
        Assertions.assertEquals(1, result.get(0).getPosition());
        Assertions.assertEquals(2, result.get(1).getPosition());
        Assertions.assertEquals(3, result.get(2).getPosition());
    }

    @Test
    public void testFindByProductIdWhenNotExists() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_IMAGES_ID;

        // 2. Exercise
        final List<Image> result = productImageDao.findByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testGetImageIdsByProductIdWhenExists() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;

        // 2. Exercise
        final List<Long> result = productImageDao.getImageIdsByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(List.of(POPULATOR_IMAGE_ID_1, POPULATOR_IMAGE_ID_2, POPULATOR_IMAGE_ID_3), result);
    }

    @Test
    public void testGetImageIdsByProductIdWhenNotExists() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_IMAGES_ID;

        // 2. Exercise
        final List<Long> result = productImageDao.getImageIdsByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByProductIdsWhenSomeMatch() {
        // 1. Arrange
        final Collection<Long> productIds = List.of(POPULATOR_PRODUCT_ID, POPULATOR_PRODUCT_WITHOUT_IMAGES_ID);
        final Map<Long, List<Long>> expectedImageIdsByProductId = Map.of(
                POPULATOR_PRODUCT_ID, List.of(POPULATOR_IMAGE_ID_1, POPULATOR_IMAGE_ID_2, POPULATOR_IMAGE_ID_3));

        // 2. Exercise
        final Map<Long, List<Image>> result = productImageDao.findByProductIds(productIds);

        // 3. Assert
        final Map<Long, List<Long>> resultImageIdsByProductId = result.entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue().stream().map(Image::getId).toList()));
        Assertions.assertEquals(expectedImageIdsByProductId, resultImageIdsByProductId);
    }

    @Test
    public void testFindByProductIdsWhenNoMatch() {
        // 1. Arrange
        final Collection<Long> productIds = List.of(POPULATOR_PRODUCT_WITHOUT_IMAGES_ID);

        // 2. Exercise
        final Map<Long, List<Image>> result = productImageDao.findByProductIds(productIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByProductIdsWhenEmptyCollection() {
        // 1. Arrange
        final Collection<Long> productIds = Collections.emptyList();

        // 2. Exercise
        final Map<Long, List<Image>> result = productImageDao.findByProductIds(productIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testRemoveFromProductWhenSomeImagesExist() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final List<Long> imageIds = List.of(POPULATOR_IMAGE_ID_1, POPULATOR_IMAGE_ID_3);

        // 2. Exercise
        productImageDao.removeFromProduct(productId, imageIds);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCT_IMAGES_TABLE,
                "product_id = " + productId));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCT_IMAGES_TABLE,
                "product_id = " + productId
                        + " AND image_id = " + POPULATOR_IMAGE_ID_2
                        + " AND position = 2"));
    }

    @Test
    public void testRemoveFromProductWhenEmptyListDoesNothing() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final List<Long> imageIds = Collections.emptyList();

        // 2. Exercise
        productImageDao.removeFromProduct(productId, imageIds);

        // 3. Assert
        Assertions.assertEquals(3, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCT_IMAGES_TABLE,
                "product_id = " + productId));
    }

    @Test
    public void testSetOrderWhenImagesExist() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final List<Long> imageIds = List.of(POPULATOR_IMAGE_ID_3, POPULATOR_IMAGE_ID_2, POPULATOR_IMAGE_ID_1);

        // 2. Exercise
        productImageDao.setOrder(productId, imageIds);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCT_IMAGES_TABLE,
                "product_id = " + productId + " AND image_id = " + POPULATOR_IMAGE_ID_3 + " AND position = 1"));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCT_IMAGES_TABLE,
                "product_id = " + productId + " AND image_id = " + POPULATOR_IMAGE_ID_2 + " AND position = 2"));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCT_IMAGES_TABLE,
                "product_id = " + productId + " AND image_id = " + POPULATOR_IMAGE_ID_1 + " AND position = 3"));
    }
}
