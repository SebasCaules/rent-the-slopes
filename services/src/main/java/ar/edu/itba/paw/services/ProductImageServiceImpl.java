package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ProductImageDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ProductImageServiceImpl implements ProductImageService {

    private final ProductImageDao productImageDao;
    private final ImageService imageService;

    @Autowired
    public ProductImageServiceImpl(final ProductImageDao productImageDao, final ImageService imageService) {
        this.productImageDao = productImageDao;
        this.imageService = imageService;
    }

    @Override
    @Transactional
    public List<Long> addImages(final Long productId, final List<byte[]> imageBytes) {
        if (imageBytes == null || imageBytes.isEmpty()) return Collections.emptyList();
        final List<Image> images = imageService.createImages(imageBytes);
        productImageDao.addImages(productId, images);
        return images.stream().map(Image::getId).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public List<Long> attachImageIds(final Long productId, final List<Long> imageIds) {
        if (imageIds == null || imageIds.isEmpty()) return Collections.emptyList();
        // addImages only reads Image::getId, so id-only Images (no bytes) are enough to write the
        // product_images link rows in order without loading any BLOB.
        final List<Image> idOnly = imageIds.stream()
                .map(id -> new Image(id, null))
                .collect(Collectors.toList());
        productImageDao.addImages(productId, idOnly);
        return new ArrayList<>(imageIds);
    }

    @Override
    @Transactional
    public List<Long> syncImages(final Long productId, final List<Long> existingOrder, final List<byte[]> newImageBytes) {
        final List<Long> current = productImageDao.getImageIdsByProductId(productId);
        final Set<Long> currentSet = new HashSet<>(current);
        // Intersect with current to reject foreign IDs from crafted requests; this also drives setOrder.
        final List<Long> safeExistingOrder = existingOrder == null ? Collections.emptyList() :
                existingOrder.stream().filter(currentSet::contains).collect(Collectors.toList());
        final Set<Long> keepIds = Set.copyOf(safeExistingOrder);
        final List<Long> toDelete = current.stream()
                .filter(id -> !keepIds.contains(id))
                .collect(Collectors.toList());

        if (!toDelete.isEmpty()) {
            productImageDao.removeFromProduct(productId, toDelete);
        }
        if (!safeExistingOrder.isEmpty()) {
            productImageDao.setOrder(productId, safeExistingOrder);
        }
        final List<Long> newImageIds = new ArrayList<>();
        if (newImageBytes != null && !newImageBytes.isEmpty()) {
            final List<Image> newImages = imageService.createImages(newImageBytes);
            productImageDao.addImages(productId, newImages);
            newImages.forEach(img -> newImageIds.add(img.getId()));
        }
        if (!toDelete.isEmpty()) {
            imageService.deleteByIds(toDelete);
        }
        final List<Long> result = new ArrayList<>(safeExistingOrder);
        result.addAll(newImageIds);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> getImageIdsByProductId(final Long productId) {
        return productImageDao.getImageIdsByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<Long>> findByProductIds(final Collection<Long> productIds) {
        return productImageDao.findByProductIds(productIds);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Long> findCoverImageIdsByProductIds(final Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) return Collections.emptyMap();
        final Map<Long, List<Long>> imagesByProduct = productImageDao.findByProductIds(productIds);
        final Map<Long, Long> out = new HashMap<>(imagesByProduct.size());
        for (final Map.Entry<Long, List<Long>> e : imagesByProduct.entrySet()) {
            final List<Long> imgs = e.getValue();
            if (imgs != null && !imgs.isEmpty()) {
                out.put(e.getKey(), imgs.get(0));
            }
        }
        return out;
    }
}
