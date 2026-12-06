# RCA-002: Webhook HMAC-SHA256 Signature Verification Failure (HTTP 401)

- **Category**: Webhook
- **Tags**: webhook, hmac, sha256, 401, signature, timestamp-skew
- **Severity**: P1

## Symptoms

External partner integrations fail with `HTTP 401 Unauthorized` and error code `WEBHOOK_SIGNATURE_INVALID` when delivering event callbacks to `/api/v1/webhooks/events`. Backend logs show:

```text
WARN WebhookAuthFilter - HMAC mismatch for endpoint=ep_9921, headerSig=sha256=8f2a..., computedSig=sha256=1c9d..., skewSeconds=4
```

Or in replay-protection failures:

```text
WARN WebhookAuthFilter - Webhook timestamp outside tolerance window: delta=412s (max=300s)
```

## Root Cause

Webhook signature verification computes `HMAC-SHA256(secret, timestamp + "." + rawBody)`. Failures almost always stem from one of three causes:

1. **JSON Body Re-serialization**: The receiver parses the JSON payload into an object and re-stringifies it (`JSON.stringify(req.body)`) before verifying the HMAC, altering key order, whitespace, or Unicode escaping compared to the exact raw bytes sent over the wire.
2. **Stale Signing Secret After Rotation**: The partner rotated their webhook signing secret in the dashboard, but the backend environment variable still holds the previous secret.
3. **Clock Skew / Delayed Retries**: The sender's server clock drifts by more than 300 seconds (5 minutes), triggering replay-attack rejection on `X-Webhook-Timestamp`.

## Diagnostic Commands

```bash
# Inspect recent webhook signature failures with Request-ID
grep "WEBHOOK_SIGNATURE_INVALID\|HMAC mismatch" /var/log/app/triageflow.log | tail -n 20

# Verify local server NTP clock synchronization
timedatectl status

# Reproduce HMAC-SHA256 calculation locally against raw payload file
echo -n "${TIMESTAMP}.$(cat raw_payload.json)" | openssl dgst -sha256 -hmac "${WEBHOOK_SECRET}"
```

## Resolution & Remediation

1. **Use Raw Request Bytes**: Ensure the webhook controller reads the untouched `byte[]` raw request body before any JSON deserialization middleware mutates it.
2. **Verify Secret Version**: Confirm the active signing secret ID (`whsec_...`) in the Customer Portal matches the configured `WEBHOOK_SIGNING_SECRET` on the receiver.
3. **Sync NTP Clock**: Enable `chronyd` or `systemd-timesyncd` on the sender host if timestamp drift exceeds 300 seconds.

## Customer Communication Guidance

- Politely explain that our server rejected the callback because the `X-Webhook-Signature` header did not match the expected HMAC-SHA256 digest of the raw request payload.
- Ask the customer to confirm whether they recently rotated their webhook secret and whether their integration hashes the raw HTTP body string rather than a re-serialized JSON object.
- Share the exact `X-Request-ID` and server UTC timestamp so their engineering team can compare signatures.
