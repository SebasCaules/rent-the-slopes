# Plan: Remove PriceJdbcDaoTest populator amount constants

1. Remove populator amount and currency constants from `PriceJdbcDaoTest`.
2. Inline the corresponding expected fixture values in read-method expected prices.
3. Run `PriceJdbcDaoTest`.
