# Davet bağlantısı dosyaları

`https://babylog.app/aile/{kod}` bağlantısının uygulamayı açması için bu klasördeki
`.well-known` dosyaları sitenin köküne konmalıdır:

- `https://babylog.app/.well-known/apple-app-site-association` — `Content-Type: application/json`, yönlendirmesiz, HTTPS.
- `https://babylog.app/.well-known/assetlinks.json` — `sha256_cert_fingerprints` alanına yayın (release / Play App Signing) anahtarının SHA-256 parmak izini yazın:
  `keytool -list -v -keystore <release.jks> -alias <alias>` ya da Play Console › Uygulama bütünlüğü.

Uygulama yüklü değilse `/aile/{kod}` sayfası kodu gösterip mağaza bağlantısı vermelidir.

Alan adını değiştirirseniz şu üç yeri birlikte güncelleyin:
`FamilyInviteLink.HOST` (FamilyScreens.kt), `AndroidManifest.xml` intent-filter, `iosApp.entitlements` applinks.
