# RentStatus Dashboard Category

## Goal

Make `RentStatus` own its dashboard category in the same style that `Category`
owns its `CategoryGroup`.

## Steps

1. Add a `RentDashboardCategory` field to each `RentStatus` enum value and expose
   it through a getter.
2. Replace duplicated dashboard-status lists in `RentJdbcDao` with helpers that
   derive statuses from `RentStatus.getDashboardCategory()`.
3. Compile/test the affected modules to catch enum constructor or SQL parameter
   regressions.

## Scope

No database migration is needed. Persistence continues storing `RentStatus.name()`
exactly as before.
