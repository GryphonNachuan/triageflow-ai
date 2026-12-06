# RCA-003: iOS WKWebView Clipboard Copy Failure (`NotAllowedError`)

- **Category**: Mobile
- **Tags**: ios, wkwebview, safari, clipboard, NotAllowedError, frontend
- **Severity**: P2

## Symptoms

Users opening the embedded support portal inside iOS native apps (`WKWebView`) or iOS Safari report that clicking "Copy Invite Link" or "Copy Diagnostic Summary" silently fails or triggers an error toast. Mobile console logs capture:

```text
Unhandled Promise Rejection: NotAllowedError: The request is not allowed by the user agent or the platform in the current context, possibly because the user denied permission.
```

Desktop Chrome and Android WebView work normally.

## Root Cause

1. **Async Call Breaks User Gesture Chain**: iOS WebKit strictly enforces that `navigator.clipboard.writeText()` must execute synchronously within the original `click`/`touchend` user gesture call stack. Performing an `await fetch(...)` call *before* invoking `writeText()` invalidates Safari's transient activation token and throws `NotAllowedError`.
2. **Non-HTTPS or Restricted WKWebView Context**: In some iOS `WKWebView` configurations (or insecure `http://` staging URLs), `navigator.clipboard` is undefined or blocked by WebKit's security sandbox.

## Diagnostic Commands

```bash
# Check frontend error telemetry for iOS WebKit NotAllowedError spikes
grep -i "NotAllowedError\|clipboard" /var/log/frontend-telemetry.log | tail -n 25

# Verify HTTPS and Permissions-Policy headers on the web host
curl -sI https://app.example.com | grep -iE "strict-transport-security|permissions-policy"
```

## Resolution & Remediation

1. **Use `ClipboardItem` with a Promise** (Safari 13.1+): Pass the async text fetch *inside* `new ClipboardItem({ 'text/plain': fetchTextPromise })` so `navigator.clipboard.write()` is called synchronously inside the click handler.
2. **Fallback to `document.execCommand('copy')`**: Create a temporary off-screen `<textarea readonly>` with `contentEditable = 'true'`, select its range with `setSelectionRange(0, text.length)`, execute `document.execCommand('copy')`, and remove the node.
3. **Native Bridge Option**: For hybrid iOS apps using `WKWebView`, expose a `window.webkit.messageHandlers.copyToClipboard.postMessage(text)` bridge that writes directly to `UIPasteboard.general.string`.

## Customer Communication Guidance

- Acknowledge the issue on iOS devices and clarify that it is caused by iOS Safari / WKWebView's strict clipboard security policy rather than an account or permission problem on their side.
- Provide a quick workaround (long-pressing the highlighted text block to copy manually) while the frontend fix is deployed.
- Ask for the exact iOS version and whether the page is accessed via Safari or an in-app browser so we can verify the patch on their environment.
