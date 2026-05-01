package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ImageDao;
import ar.edu.itba.paw.persistence.ProductImageDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ProductImageServiceImpl implements ProductImageService {

    private final ProductImageDao productImageDao;
    private final ImageService imageService;
    private final ImageDao imageDao;

    @Autowired
    public ProductImageServiceImpl(final ProductImageDao productImageDao, final ImageService imageService,
                                   final ImageDao imageDao) {
        this.productImageDao = productImageDao;
        this.imageService = imageService;
        this.imageDao = imageDao;
    }

    @Override
    @Transactional
    public void addImages(final Long productId, final List<byte[]> imageBytes) {
        if (imageBytes == null || imageBytes.isEmpty()) return;
        final List<Image> images = new ArrayList<>();
        for (final byte[] bytes : imageBytes) {
            images.add(imageService.createImage(bytes));
        }
        productImageDao.addImages(productId, images);
    }

    @Override
    @Transactional
    public void syncImages(final Long productId, final List<Long> existingOrder, final List<byte[]> newImageBytes) {
        final List<Long> current = productImageDao.getImageIdsByProductId(productId);
        final Set<Long> keepIds = existingOrder == null ? Set.of() : Set.copyOf(existingOrder);
        final List<Long> toDelete = current.stream()
                .filter(id -> !keepIds.contains(id))
                .collect(Collectors.toList());

        if (!toDelete.isEmpty()) {
            productImageDao.removeFromProduct(productId, toDelete);
        }
        if (existingOrder != null && !existingOrder.isEmpty()) {
            productImageDao.setOrder(productId, existingOrder);
        }
        if (newImageBytes != null && !newImageBytes.isEmpty()) {
            final List<Image> newImages = new ArrayList<>();
            for (final byte[] bytes : newImageBytes) {
                newImages.add(imageService.createImage(bytes));
            }
            productImageDao.addImages(productId, newImages);
        }
        for (final Long id : toDelete) {
            imageDao.deleteById(id);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Image> findByProductId(final Long productId) {
        return productImageDao.findByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<Image>> findByProductIds(final Collection<Long> productIds) {
        return productImageDao.findByProductIds(productIds);
    }
}
