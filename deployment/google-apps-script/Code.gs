/**
 * Minimal Gmail relay for the ZooCRM backend.
 * Store API_TOKEN in Project Settings > Script Properties before deployment.
 * Deploy as a web app that executes as the deploying user and is accessible
 * to anyone, including anonymous callers. The shared token gates every send.
 */
function doPost(e) {
  try {
    const body = JSON.parse((e && e.postData && e.postData.contents) || "{}");
    const expectedToken = PropertiesService.getScriptProperties().getProperty("API_TOKEN");
    if (!expectedToken || !constantTimeEquals_(String(body.token || ""), expectedToken)) {
      return json_({ ok: false, error: "unauthorized" });
    }

    const recipient = String(body.to || "").trim();
    const code = String(body.code || "").trim();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(recipient) || !/^\d{6}$/.test(code)) {
      return json_({ ok: false, error: "invalid_request" });
    }

    MailApp.sendEmail({
      to: recipient,
      subject: "Код подтверждения ZooCRM",
      body: "Ваш код подтверждения: " + code + "\nКод действителен 10 минут.",
      name: "ZooCRM"
    });
    return json_({ ok: true });
  } catch (error) {
    // Do not log recipient addresses, verification codes, or token values.
    return json_({ ok: false, error: "send_failed" });
  }
}

function json_(value) {
  return ContentService.createTextOutput(JSON.stringify(value))
    .setMimeType(ContentService.MimeType.JSON);
}

function constantTimeEquals_(candidate, expected) {
  if (candidate.length !== expected.length) return false;
  let difference = 0;
  for (let i = 0; i < candidate.length; i++) {
    difference |= candidate.charCodeAt(i) ^ expected.charCodeAt(i);
  }
  return difference === 0;
}
