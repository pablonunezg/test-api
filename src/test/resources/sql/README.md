# sql/

Place your SQL seed scripts here. They are referenced from feature files with:

```gherkin
And I execute the SQL script "my_script.sql" to setup test data
```

## Naming convention

| Pattern              | Purpose                                      |
|----------------------|----------------------------------------------|
| `setup_<entity>.sql` | Seeds rows required by a group of scenarios  |
| `cleanup_<entity>.sql` | Removes seed data (if not using `@After` hook) |

## Tips

- Scripts are split on `;` and executed statement by statement.
- Make scripts **idempotent**: use `DELETE ... WHERE` or `ON CONFLICT DO NOTHING`
  before inserting so re-running the suite never fails due to duplicates.
- Prefer the `Given I have data in the table "..."` step for simple single-row
  inserts — it handles idempotency and `@After` cleanup automatically.
  Use SQL scripts only for complex multi-table setups.
