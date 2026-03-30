package ar.edu.itba.paw.services;

import ar.edu.itba.paw.persistence.PriceDao;
import org.springframework.stereotype.Service;

@Service
public class PriceServiceImpl implements PriceService {
    PriceDao priceDao;
}
