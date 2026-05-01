package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ProductImageDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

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
    public void addImages(final Long productId, final List<byte[]> imageBytes) {
        if (imageBytes == null || imageBytes.isEmpty()) return;
        final List<Image> images = new ArrayList<>();
        for (final byte[] bytes : imageBytes) {
            images.add(imageService.createImage(bytes));
        }
        productImageDao.addImages(productId, images);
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
