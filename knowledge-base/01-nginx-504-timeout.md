# RCA-001: Nginx 504 Gateway Timeout Caused by Unindexed MySQL Slow Queries

- **Category**: Nginx
- **Tags**: nginx, 504, gateway-timeout, mysql, slow-query, hikari
- **Severity**: P1

## Symptoms

Customers experience intermittent `HTTP 504 Gateway Time-out` responses when exporting reports or loading dashboard endpoints (`/api/v2/reports/export`, `/api/v2/orders/search`). Nginx error logs show:

```text
upstream timed out (110: Connection timed out) while reading response header from upstream
```

Simultaneously, backend application logs record HikariCP connection pool starvation (`HikariPool-1 - Connection is not available, request timed out after 30000ms`) and slow SQL execution warnings exceeding 60 seconds.

## Root Cause

1. The `proxy_read_timeout` in Nginx defaults to `60s`, while heavy date-range queries on `orders` perform full table scans because the composite index `(tenant_id, created_at)` is missing.
2. Long-running queries exhaust the HikariCP database connection pool (`maximum-pool-size: 20`), cascading into 504 timeouts for unrelated lightweight endpoints.

## Diagnostic Commands

```bash
# Check Nginx upstream timeout entries and correlation Request-IDs
grep -E "upstream timed out|504" /var/log/nginx/error.log | tail -n 30

# Inspect active slow queries in MySQL
mysql -e "SELECT id, user, time, state, LEFT(info, 120) FROM information_schema.processlist WHERE time > 5 ORDER BY time DESC;"

# Verify execution plan for the slow query
mysql -e "EXPLAIN SELECT * FROM orders WHERE tenant_id = 1042 AND created_at >= '2026-11-01' ORDER BY created_at DESC LIMIT 100;"
```

## Resolution & Remediation

1. **Immediate Mitigation**: Add the missing composite index online without locking writes:
   ```sql
   CREATE INDEX idx_orders_tenant_created ON orders (tenant_id, created_at DESC) ALGORITHM=INPLACE, LOCK=NONE;
   ```
2. **Backend Safeguard**: Enforce query timeouts (`spring.jpa.properties.jakarta.persistence.query.timeout` or MyBatis `default-statement-timeout: 15`) and move large CSV exports to asynchronous background jobs.
3. **Nginx Tuning**: Keep `proxy_read_timeout` at `60s` for synchronous APIs (do not blindly increase timeouts for broken queries), and ensure `X-Request-ID` is forwarded to upstream for tracing.

## Customer Communication Guidance

- Acknowledge the 504 timeout error on report/dashboard endpoints and reassure the customer that no data was lost.
- Request the approximate UTC timestamp and the `X-Request-ID` header (if available from browser DevTools) to correlate with backend slow-query traces.
- Provide an ETA once the index migration completes and offer to narrow the date range as a temporary workaround.
