package com.triageflow.service;

import com.triageflow.model.vo.TriagePresetVO;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TriagePresetService {

    private static final List<TriagePresetVO> PRESETS = List.of(
            new TriagePresetVO(
                    "webhook-hmac",
                    "Webhook HMAC-SHA256 401 Signature Failure",
                    "Webhook HMAC-SHA256 验签失败（HTTP 401）",
                    "Webhook",
                    "Our partner integration started receiving HTTP 401 WEBHOOK_SIGNATURE_INVALID on /api/v1/webhooks/events right after we refactored our Node.js Express webhook receiver. We verified the signing secret in the dashboard and the payload arrives fine.",
                    "我们在重构 Node.js Express Webhook 接收端后，调用 /api/v1/webhooks/events 时持续收到 HTTP 401 WEBHOOK_SIGNATURE_INVALID 报错。已在控制台核对过签名密钥无误，请求体也能正常到达。",
                    """
                    2026-12-06T09:12:01.102Z DEBUG HttpAccessLogger - clientIp=203.0.113.45 user=ops.partner@acme-corp.io method=POST path=/api/v1/webhooks/events
                    2026-12-06T09:12:01.115Z INFO  ExpressMiddleware - bodyParser.json() parsed payload keys=4 size=612B
                    2026-12-06T09:12:01.120Z DEBUG AuthHeaderParser - Authorization=Bearer sk-live-9a8b7c6d5e4f3a2b1c0d9e8f
                    2026-12-06T09:12:01.124Z WARN  WebhookAuthFilter - X-Request-ID=req_wh_9921084a HMAC mismatch for endpoint=ep_9921, headerSig=sha256=8f2a991c77, computedSig=sha256=1c9d440b21, skewSeconds=3
                    2026-12-06T09:12:01.125Z ERROR WebhookController - HTTP 401 WEBHOOK_SIGNATURE_INVALID for X-Request-ID=req_wh_9921084a, webhook_secret=whsec_supersecret9912
                    2026-12-06T09:12:02.410Z DEBUG MetricsReporter - flushed 12 metrics to collector 10.24.0.8
                    2026-12-06T09:12:05.881Z WARN  WebhookAuthFilter - X-Request-ID=req_wh_9921099b HMAC mismatch for endpoint=ep_9921, headerSig=sha256=3e11aa09bc, computedSig=sha256=77ab2109ef, skewSeconds=4
                    2026-12-06T09:12:05.882Z ERROR WebhookController - HTTP 401 WEBHOOK_SIGNATURE_INVALID for X-Request-ID=req_wh_9921099b
                    """,
                    "FORMAL"
            ),
            new TriagePresetVO(
                    "mysql-504-timeout",
                    "Nginx 504 Gateway Timeout on Report Export",
                    "报表导出触发 Nginx 504 网关超时（MySQL 慢查询）",
                    "Nginx",
                    "Since this morning, our finance team keeps hitting 504 Gateway Time-out whenever they export monthly order reports via /api/v2/reports/export. Smaller pages also feel sluggish and occasionally fail.",
                    "从今天早上开始，财务团队在通过 /api/v2/reports/export 导出月度订单报表时频繁遇到 504 Gateway Time-out，同时其他常规列表页面也明显变慢并偶发超时失败。",
                    """
                    2026-12-06T10:01:00.012Z INFO  HealthProbe - liveness check OK
                    2026-12-06T10:01:12.400Z DEBUG AuthFilter - verified JWT eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMDQyIiwiZW1haWwiOiJmaW5hbmNlQGVudGVycHJpc2UuY29tIn0.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c for finance@enterprise.com
                    2026-12-06T10:02:12.455Z ERROR NginxIngress - upstream timed out (110: Connection timed out) while reading response header from upstream, client: 198.51.100.22, request: "GET /api/v2/reports/export?from=2026-11-01 HTTP/1.1", status=504, X-Request-ID=req_exp_5048821
                    2026-12-06T10:02:13.019Z WARN  SlowSqlInterceptor - SQL execution exceeded 62140ms: SELECT * FROM orders WHERE tenant_id = 1042 AND created_at >= '2026-11-01' ORDER BY created_at DESC LIMIT 100
                    2026-12-06T10:02:14.220Z ERROR HikariPool-1 - Connection is not available, request timed out after 30000ms (total=20, active=20, idle=0, waiting=14) trace_id=tr_db_pool_8812
                    java.sql.SQLTransientConnectionException: HikariPool-1 - Connection is not available, request timed out after 30000ms
                        at com.zaxxer.hikari.pool.HikariPool.createTimeoutException(HikariPool.java:696)
                        at com.zaxxer.hikari.pool.HikariPool.getConnection(HikariPool.java:197)
                    2026-12-06T10:02:15.001Z INFO  HealthProbe - liveness check OK
                    """,
                    "APOLOGETIC"
            ),
            new TriagePresetVO(
                    "ios-webview-clipboard",
                    "iOS WKWebView Copy Button NotAllowedError",
                    "iOS WKWebView 剪贴板复制失败（NotAllowedError）",
                    "Mobile",
                    "Customers using our iOS app's in-app browser report that clicking 'Copy Invite Link' does nothing and shows a failure toast. Desktop Chrome and Android work fine.",
                    "使用 iOS 客户端内置浏览器（WKWebView）的客户反馈，点击“复制邀请链接”按钮后没有任何反应并弹出失败提示；桌面端 Chrome 和 Android 端均表现正常。",
                    """
                    2026-12-06T11:30:10.100Z INFO  TelemetryIngest - received client batch from 172.16.40.91 user=mobile.qa@clientapp.com
                    2026-12-06T11:30:10.112Z DEBUG ClientEnv - ua="Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148"
                    2026-12-06T11:30:11.045Z ERROR FrontendTelemetry - X-Request-ID=req_ios_clip_3301 Unhandled Promise Rejection: NotAllowedError: The request is not allowed by the user agent or the platform in the current context, possibly because the user denied permission.
                        at copyInviteLink (InviteModal.vue:84)
                        at async onClickCopy (InviteModal.vue:62)
                    2026-12-06T11:30:11.050Z WARN  ClipboardHelper - navigator.clipboard.writeText rejected after await fetch('/api/v1/invites/token')
                    2026-12-06T11:30:15.200Z DEBUG TelemetryIngest - batch ack ok
                    """,
                    "CONCISE"
            )
    );

    public List<TriagePresetVO> getPresets() {
        return PRESETS;
    }
}
