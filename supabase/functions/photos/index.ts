// Aile fotoğrafları Cloudflare R2'de durur. Bu fonksiyon yalnızca aile üyesine kısa ömürlü imzalı adres verir;
// fotoğrafın kendisi telefon ile R2 arasında doğrudan gider (Supabase trafiği harcanmaz).
//
// Gizli değerler (Supabase → Edge Functions → Secrets):
//   R2_ACCOUNT_ID         Cloudflare hesap kimliği
//   R2_BUCKET             Bucket adı (herkese açık erişim KAPALI kalmalı)
//   R2_ACCESS_KEY_ID      R2 API token'ının Access Key ID'si (yalnızca bu bucket, Object Read & Write)
//   R2_SECRET_ACCESS_KEY  Aynı token'ın Secret Access Key'i
import { createClient } from "jsr:@supabase/supabase-js@2";

const env = (k: string) => (Deno.env.get(k) ?? "").trim();
const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type" };
const reply = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { ...cors, "content-type": "application/json" } });

const MAX_ITEMS = 20;
const MAX_BYTES = 1_500_000;
const EXPIRES = 600;

const utf8 = (s: string) => new TextEncoder().encode(s);
const hex = (b: ArrayBuffer) => [...new Uint8Array(b)].map((x) => x.toString(16).padStart(2, "0")).join("");
async function hmac(key: Uint8Array, msg: string): Promise<Uint8Array> {
  const k = await crypto.subtle.importKey("raw", key, { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  return new Uint8Array(await crypto.subtle.sign("HMAC", k, utf8(msg)));
}

/** AWS Signature V4 imzalı adres (R2 bölgesi "auto"). [size] verilirse yüklenecek bayt sayısı da imzalanır. */
async function presign(method: "GET" | "PUT", key: string, size?: number): Promise<string> {
  const host = `${env("R2_ACCOUNT_ID")}.r2.cloudflarestorage.com`;
  const path = `/${env("R2_BUCKET")}/${key}`;
  const stamp = new Date().toISOString().replace(/[-:]|\.\d{3}/g, "");
  const scope = `${stamp.slice(0, 8)}/auto/s3/aws4_request`;
  const signed = size === undefined ? "host" : "content-length;host";
  const query = [
    ["X-Amz-Algorithm", "AWS4-HMAC-SHA256"],
    ["X-Amz-Credential", `${env("R2_ACCESS_KEY_ID")}/${scope}`],
    ["X-Amz-Date", stamp],
    ["X-Amz-Expires", String(EXPIRES)],
    ["X-Amz-SignedHeaders", signed],
  ].map(([k, v]) => `${k}=${encodeURIComponent(v)}`).join("&");
  const headers = (size === undefined ? "" : `content-length:${size}\n`) + `host:${host}\n`;
  const canonical = [method, path, query, headers, signed, "UNSIGNED-PAYLOAD"].join("\n");
  const toSign = ["AWS4-HMAC-SHA256", stamp, scope, hex(await crypto.subtle.digest("SHA-256", utf8(canonical)))].join("\n");
  let k = utf8("AWS4" + env("R2_SECRET_ACCESS_KEY"));
  for (const part of scope.split("/")) k = await hmac(k, part);
  return `https://${host}${path}?${query}&X-Amz-Signature=${hex((await hmac(k, toSign)).buffer as ArrayBuffer)}`;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  // Uygulama bu yanıtı görünce fotoğrafları eski yoldan (veritabanı) eşitler.
  if (["R2_ACCOUNT_ID", "R2_BUCKET", "R2_ACCESS_KEY_ID", "R2_SECRET_ACCESS_KEY"].some((k) => !env(k)))
    return reply(503, { message: "r2_not_configured" });

  const jwt = (req.headers.get("authorization") ?? "").replace(/^Bearer\s+/i, "");
  const admin = createClient(env("SUPABASE_URL"), env("SUPABASE_SERVICE_ROLE_KEY"));
  const { data: auth } = await admin.auth.getUser(jwt);
  if (!auth?.user) return reply(401, { message: "unauthorized" });
  const { data: me, error } = await admin.from("family_members").select("family_id, perms").eq("user_id", auth.user.id).limit(1).maybeSingle();
  if (error) return reply(500, { message: "member_lookup_failed" });
  if (!me) return reply(403, { message: "not_member" });

  const body = await req.json().catch(() => null);
  const op = body?.op;
  const items = body?.items;
  if ((op !== "put" && op !== "get") || !Array.isArray(items) || items.length > MAX_ITEMS) return reply(400, { message: "bad_request" });
  if (op === "put" && me.perms === "read") return reply(403, { message: "read_only" });

  const urls: Record<string, string> = {};
  for (const it of items) {
    // Özet biçimi zorunlu: başka ailenin klasörüne çıkılamaz.
    if (!/^[0-9a-f]{16}$/.test(String(it?.hash))) return reply(400, { message: "bad_hash" });
    if (op === "put" && !(Number.isInteger(it.size) && it.size > 0 && it.size <= MAX_BYTES)) return reply(400, { message: "too_large" });
    urls[it.hash] = await presign(op === "put" ? "PUT" : "GET", `${me.family_id}/${it.hash}.jpg`, op === "put" ? it.size : undefined);
  }
  return reply(200, { urls });
});
