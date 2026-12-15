// Bir telefonda uyku/uyanıklık/emzirme değişince ailedeki diğer iPhone'larda
// kilit ekranı canlı etkinliğini başlatır, günceller ya da bitirir (APNs).
//
// Gizli değerler (Supabase → Edge Functions → Secrets):
//   APNS_KEY_ID       .p8 anahtarının Key ID'si (10 karakter)
//   APNS_TEAM_ID      Apple Team ID (10 karakter)
//   APNS_PRIVATE_KEY  .p8 dosyasının tüm içeriği (BEGIN/END satırları dahil)
//   APNS_BUNDLE_ID    com.berkeozkul.babylog
//   APNS_PRODUCTION   Xcode'dan yüklenen sürüm için "false", TestFlight/App Store için "true"
import { createClient } from "jsr:@supabase/supabase-js@2";

const env = (k: string) => Deno.env.get(k) ?? "";
const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type" };

function b64url(data: ArrayBuffer | Uint8Array | string): string {
  const bytes = typeof data === "string" ? new TextEncoder().encode(data) : new Uint8Array(data);
  let s = "";
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

let cachedJwt: { token: string; at: number } | null = null;
async function apnsJwt(): Promise<string> {
  // Apple aynı token'ın 20–60 dk içinde yeniden kullanılmasını ister.
  if (cachedJwt && Date.now() - cachedJwt.at < 40 * 60_000) return cachedJwt.token;
  const pem = env("APNS_PRIVATE_KEY").replace(/-----[^-]+-----/g, "").replace(/\s+/g, "");
  const der = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "ECDSA", namedCurve: "P-256" }, false, ["sign"]);
  const header = b64url(JSON.stringify({ alg: "ES256", kid: env("APNS_KEY_ID") }));
  const claims = b64url(JSON.stringify({ iss: env("APNS_TEAM_ID"), iat: Math.floor(Date.now() / 1000) }));
  const sig = await crypto.subtle.sign({ name: "ECDSA", hash: "SHA-256" }, key, new TextEncoder().encode(`${header}.${claims}`));
  cachedJwt = { token: `${header}.${claims}.${b64url(sig)}`, at: Date.now() };
  return cachedJwt.token;
}

async function sendApns(token: string, payload: unknown, background = false): Promise<number> {
  const host = env("APNS_PRODUCTION") === "true" ? "api.push.apple.com" : "api.sandbox.push.apple.com";
  const res = await fetch(`https://${host}/3/device/${token}`, {
    method: "POST",
    headers: background ? {
      // Sessiz push: bildirim göstermez, uygulamayı arka planda uyandırır (Apple önceliği 5 ister).
      authorization: `bearer ${await apnsJwt()}`,
      "apns-topic": env("APNS_BUNDLE_ID"),
      "apns-push-type": "background",
      "apns-priority": "5",
      "apns-collapse-id": "bl-sync",
    } : {
      authorization: `bearer ${await apnsJwt()}`,
      "apns-topic": `${env("APNS_BUNDLE_ID")}.push-type.liveactivity`,
      "apns-push-type": "liveactivity",
      "apns-priority": "10",
    },
    body: JSON.stringify(payload),
  });
  if (!res.ok) console.log("apns", res.status, await res.text());
  return res.status;
}

const titles: Record<string, string> = { AWAKE: "uyandı", SLEEP: "uyudu", NURSE: "emziriliyor" };

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  const jwt = (req.headers.get("authorization") ?? "").replace(/^Bearer\s+/i, "");
  const admin = createClient(env("SUPABASE_URL"), env("SUPABASE_SERVICE_ROLE_KEY"));
  const { data: auth } = await admin.auth.getUser(jwt);
  if (!auth?.user) return new Response("unauthorized", { status: 401, headers: cors });

  const body = await req.json();
  const { data: me } = await admin.from("family_members").select("family_id").eq("user_id", auth.user.id).limit(1).maybeSingle();
  if (!me) return new Response("not_member", { status: 403, headers: cors });

  // Aile verisi değişti: diğer telefonlara sessiz push (uygulama kapalıyken de eşitlesinler).
  if (body.sync === true) {
    const { data: devs } = await admin.from("push_tokens").select("device_id, token")
      .eq("family_id", me.family_id).eq("kind", "device").neq("device_id", body.device_id ?? "");
    let n = 0;
    for (const d of devs ?? []) {
      const st = await sendApns(d.token, { aps: { "content-available": 1 }, bl_sync: 1 }, true);
      if (st === 200) n++;
      else if (st === 400 || st === 410) await admin.from("push_tokens").delete().eq("device_id", d.device_id).eq("kind", "device");
    }
    return new Response(JSON.stringify({ sent: n }), { headers: { ...cors, "content-type": "application/json" } });
  }

  const { data: rows } = await admin.from("push_tokens").select("device_id, kind, token")
    .eq("family_id", me.family_id).in("kind", ["start", "activity"]).neq("device_id", body.device_id ?? "");
  const byDevice = new Map<string, { start?: string; activity?: string }>();
  for (const r of rows ?? []) {
    const d = byDevice.get(r.device_id) ?? {};
    d[r.kind as "start" | "activity"] = r.token;
    byDevice.set(r.device_id, d);
  }

  const now = Math.floor(Date.now() / 1000);
  // ActivityKit Date alanlarını 2001-01-01'den beri geçen saniye olarak çözer.
  const state = body.kind ? {
    kind: body.kind,
    start: Number(body.start) - 978307200,
    windowStart: body.window_start ?? "",
    windowEnd: body.window_end ?? "",
    side: body.side ?? "",
    ...(body.window_from ? { windowFrom: Number(body.window_from) - 978307200 } : {}),
    ...(body.window_to ? { windowTo: Number(body.window_to) - 978307200 } : {}),
    ...(body.note ? { note: body.note } : {}),
  } : null;

  let sent = 0;
  for (const [deviceId, t] of byDevice) {
    if (state && t.activity) {
      const s = await sendApns(t.activity, { aps: { timestamp: now, event: "update", "content-state": state } });
      if (s === 200) { sent++; continue; }
      // Etkinlik kapanmış: adresini sil, aşağıda yeniden başlat
      await admin.from("push_tokens").delete().eq("device_id", deviceId).eq("kind", "activity");
    }
    if (state && t.start) {
      const s = await sendApns(t.start, {
        aps: {
          timestamp: now, event: "start", "content-state": state,
          "attributes-type": "BabyActivityAttributes", attributes: { babyName: body.baby_name ?? "" },
          alert: { title: `${body.baby_name ?? "Bebek"} ${titles[state.kind] ?? ""}`, body: "Kilit ekranında takip ediliyor" },
        },
      });
      if (s === 200) sent++;
    } else if (!state && t.activity) {
      await sendApns(t.activity, { aps: { timestamp: now, event: "end", "content-state": { kind: "AWAKE", start: 0, windowStart: "", windowEnd: "", side: "" }, "dismissal-date": now } });
      await admin.from("push_tokens").delete().eq("device_id", deviceId).eq("kind", "activity");
      sent++;
    }
  }
  return new Response(JSON.stringify({ sent }), { headers: { ...cors, "content-type": "application/json" } });
});
