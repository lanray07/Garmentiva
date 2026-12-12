import { limitedJson } from './http.js';

const CLIENT = /^amzn1\.(?:application-oa2-client|o2-client|oa2-client)\.[A-Za-z0-9_-]{1,64}$/;
const ORIGINS = {
  lat: /^https:\/\/garmentiva-billing-lat\.[a-z0-9-]+\.workers\.dev$/,
  production: /^https:\/\/garmentiva-billing\.[a-z0-9-]+\.workers\.dev$/,
};
const SUBJECT = /^amzn1\.account\.[A-Za-z0-9_-]{1,200}$/;

export class LwaIdentityError extends Error {
  constructor(reason) { super(reason); this.reason = reason; }
}

export function lwaConfiguration(env) {
  const origin = ORIGINS[env.BILLING_ENVIRONMENT];
  if (!origin || !CLIENT.test(env.LWA_CLIENT_ID ?? '') ||
      !origin.test(env.PUBLIC_ORIGIN ?? '') || !env.DB) throw new Error('Unconfigured identity');
  const variant = env.APP_VARIANT ?? 'qa';
  if (!['qa', 'commercial'].includes(variant) || (env.BILLING_ENVIRONMENT === 'production' && variant !== 'commercial'))
    throw new Error('Application variant not configured');
  // A commercial LAT candidate uses the main app callback but LAT receipt rules.
  // Production activation needs a separate reviewed public client and host.
  // Changing only the environment can never promote the QA identity to production.
  if (variant === 'commercial' && (env.PRODUCTION_AUTH_READY !== 'true' ||
      !CLIENT.test(env.LWA_QA_CLIENT_ID ?? '') || env.LWA_CLIENT_ID === env.LWA_QA_CLIENT_ID))
    throw new Error('Production identity not configured separately');
}

/** No cached identity or client-selected subject. Provider is pinned by server config. */
export async function lwaIdentity(request, env, now, transport) {
  const header = request.headers.get('Authorization') ?? '';
  if (!/^Bearer Atza\|[\x21-\x7e]{1,2043}$/.test(header)) throw new Error('Bearer required');
  // Shared pilot throttle before provider work; quota failures never bypass auth.
  const db = env.DB.withSession('first-primary');
  const limits = await db.batch([
    db.prepare(`INSERT INTO request_limits VALUES (?,?,?,1) ON CONFLICT(environment,account) DO UPDATE SET
      count=CASE WHEN request_limits.bucket=excluded.bucket THEN request_limits.count+1 ELSE 1 END,
      bucket=excluded.bucket`).bind(env.BILLING_ENVIRONMENT, '$lwa-preauth', Math.floor(now / 3_600_000)),
    db.prepare('SELECT count FROM request_limits WHERE environment=? AND account=?').bind(env.BILLING_ENVIRONMENT, '$lwa-preauth'),
  ]);
  if (limits[1].results[0].count > 300) throw new Error('Pilot authentication limit');
  // Amazon documents this endpoint with the bearer in the URL. Never log URLs/errors.
  const url = new URL('https://api.amazon.com/auth/o2/tokeninfo');
  url.searchParams.set('access_token', header.slice(7));
  let response;
  try {
    // The pinned Workers compatibility date does not enable redirect:"error".
    // Receive redirects without following them; only HTTP 200 is accepted below.
    response = await transport(url.href, { headers: { Accept: 'application/json' },
      redirect: 'manual', signal: AbortSignal.timeout(10_000) });
  } catch { throw new LwaIdentityError('PROVIDER_TRANSPORT'); }
  if (response.status !== 200) {
    await response.body?.cancel();
    if (response.status === 400 || response.status === 401) throw new Error('Invalid token');
    throw new LwaIdentityError('PROVIDER_HTTP');
  }
  const body = await limitedJson(response.body, 16_384);
  if (!body || body.iss !== 'https://www.amazon.com' || body.aud !== env.LWA_CLIENT_ID ||
      !SUBJECT.test(body.user_id ?? '') || !Number.isSafeInteger(body.exp) || body.exp <= 0 ||
      body.exp > 3600 || Object.hasOwn(body, 'error')) throw new Error('Invalid identity');
  return `https://www.amazon.com|${env.LWA_CLIENT_ID}|${body.user_id}`;
}

const returns = {
  en: 'Return to Garmentiva', fr: 'Revenir à Garmentiva', es: 'Volver a Garmentiva',
  de: 'Zurück zu Garmentiva', it: 'Torna a Garmentiva', pt: 'Voltar ao Garmentiva',
  nl: 'Terug naar Garmentiva', pl: 'Wróć do Garmentiva', ar: 'العودة إلى Garmentiva',
  hi: 'Garmentiva पर वापस जाएँ', ja: 'Garmentivaに戻る', ko: 'Garmentiva로 돌아가기',
  'zh-Hans': '返回 Garmentiva', 'zh-Hant': '返回 Garmentiva', tr: 'Garmentiva’ya dön', id: 'Kembali ke Garmentiva', sv: 'Tillbaka till Garmentiva',
};
const invalid = {
  en: 'Sign-in could not be verified. Return to the app and try again.',
  fr: 'La connexion n’a pas pu être vérifiée. Revenez dans l’application et réessayez.',
  es: 'No se pudo verificar el acceso. Vuelve a la aplicación e inténtalo de nuevo.',
  de: 'Die Anmeldung konnte nicht bestätigt werden. Kehre zur App zurück und versuche es erneut.',
  it: 'Impossibile verificare l’accesso. Torna all’app e riprova.',
  pt: 'Não foi possível verificar o acesso. Volte ao aplicativo e tente novamente.',
  nl: 'De aanmelding kon niet worden gecontroleerd. Ga terug naar de app en probeer opnieuw.',
  pl: 'Nie udało się zweryfikować logowania. Wróć do aplikacji i spróbuj ponownie.',
  ar: 'تعذّر التحقق من تسجيل الدخول. عُد إلى التطبيق وحاول مرة أخرى.',
  hi: 'साइन इन की पुष्टि नहीं हो सकी। ऐप पर वापस जाकर फिर कोशिश करें।',
  ja: 'サインインを確認できませんでした。アプリに戻ってもう一度お試しください。',
  ko: '로그인을 확인할 수 없습니다. 앱으로 돌아가 다시 시도해 주세요.',
  'zh-Hans': '无法验证登录。请返回应用重试。', 'zh-Hant': '無法驗證登入。請返回應用程式重試。',
  tr: 'Oturum açma doğrulanamadı. Uygulamaya dönüp tekrar deneyin.',
  id: 'Proses masuk tidak dapat diverifikasi. Kembali ke aplikasi dan coba lagi.',
  sv: 'Inloggningen kunde inte verifieras. Gå tillbaka till appen och försök igen.',
};

/** HTTPS provider callback -> fixed QA app link. It exchanges/stores no tokens. */
export function amazonCallback(request, env) {
  const url = new URL(request.url);
  const requested = (request.headers.get('Accept-Language') ?? '').split(',')[0].split(';')[0].trim().toLowerCase();
  const language = requested.startsWith('zh') ? (/hant|tw|hk/.test(requested) ? 'zh-Hant' : 'zh-Hans') : requested.split('-')[0];
  const lang = Object.hasOwn(returns, language) ? language : 'en';
  const headers = { 'Cache-Control': 'no-store', 'Referrer-Policy': 'no-referrer',
    'Content-Security-Policy': "default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'",
    'X-Content-Type-Options': 'nosniff', 'Content-Type': 'text/html; charset=utf-8' };
  if (request.method !== 'GET' || url.origin !== env.PUBLIC_ORIGIN || url.search.length > 4096)
    return new Response(invalid[lang], { status: 400, headers });
  const allowed = new Set(['code', 'state', 'scope', 'error', 'error_description']);
  for (const key of url.searchParams.keys()) if (!allowed.has(key) || url.searchParams.getAll(key).length !== 1)
    return new Response(invalid[lang], { status: 400, headers });
  const state = url.searchParams.get('state') ?? '';
  const code = url.searchParams.get('code');
  const error = url.searchParams.get('error');
  if (!/^[A-Za-z0-9_-]{16,256}$/.test(state) || (!!code === !!error) ||
      (code !== null && !/^[A-Za-z0-9._~+/-]{18,256}$/.test(code)))
    return new Response(invalid[lang], { status: 400, headers });
  const target = new URL(env.APP_VARIANT === 'commercial'
    ? 'com.garmentiva.app://oauth/callback' : 'com.garmentiva.app.qa://oauth/callback');
  target.searchParams.set('state', state);
  target.searchParams.set(code ? 'code' : 'error', code || 'access_denied');
  const label = returns[lang];
  const href = target.href.replaceAll('&', '&amp;');
  return new Response(`<!doctype html><html lang="${lang}" dir="${lang === 'ar' ? 'rtl' : 'ltr'}"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Garmentiva</title><style>body{margin:0;background:#f8f5ef;color:#214c43;font:18px/1.6 system-ui,sans-serif;display:grid;min-height:100vh;place-items:center}main{max-width:36rem;padding:2.5rem}h1{font:36px/1.3 Georgia,serif}a{display:inline-block;padding:.8rem 1.3rem;border:1px solid;border-radius:2rem;color:inherit;text-decoration:none}a:focus-visible{outline:3px solid;outline-offset:5px}@media(prefers-color-scheme:dark){body{background:#182723;color:#e8e5da}}</style><main><p>GARMENTIVA</p><h1>${label}</h1><a href="${href}">${label}</a></main></html>`, { headers });
}
