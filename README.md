# BebekTakip 🍼

Kotlin Multiplatform + Compose Multiplatform ile yazılmış bebek takip uygulaması (Android + iOS).

## Özellikler (MVP)

- **Bugün:** Uyku 😴 / Mama 🍼 / Bez 🧷 hızlı kayıt, günün kayıt listesi
- **Büyüme:** Boy/kilo ölçümleri + basit çizgi grafik
- **Aşılar:** T.C. Sağlık Bakanlığı aşı takvimi, bebeğin doğum tarihine göre tarihlendirilmiş, geciken aşı uyarısı
- **Profil:** Bebek adı + doğum tarihi, yaş gösterimi

Veriler tamamen cihazda, SQLite'ta tutulur (SQLDelight). İnternet gerekmez.

## Yol haritası

- [x] AI tavsiye — Asistan sekmesi (Gemini ücretsiz katman, kullanıcı kendi API anahtarını girer)
- [x] Uyku sesleri (beyaz gürültü / süpürge / pembe — cihazda sentezlenir)
- [x] Uyanıklık penceresi algoritması + sonraki uyku önerisi
- [x] Uyku kronometresi (Uyudu → Uyandı, süre otomatik)
- [x] Son 7 gün istatistikleri (özet kartlar + uyku bar grafiği)
- [x] Bildirimler (uyku penceresi + aşı hatırlatma)
- [x] DSÖ persentil bantları (cinsiyete göre, boy/kilo grafiklerinde)
- [ ] Abonelik (RevenueCat)
- [ ] Uygulama ikonu + açılış ekranı, mağaza yayını
- [ ] Eş senkronizasyonu (backend gerekir)

## Çalıştırma

**Android:**
```bash
./gradlew :composeApp:installDebug
```
veya Android Studio'da `composeApp` konfigürasyonunu çalıştır.

**iOS:**
`iosApp/iosApp.xcodeproj` dosyasını Xcode'da aç ve çalıştır (ilk build'de Kotlin framework'ü Gradle üzerinden derlenir).

## Yapı

- `composeApp/src/commonMain` — tüm UI ve iş mantığı (iki platformda ortak)
- `composeApp/src/commonMain/sqldelight` — veritabanı şeması
- `composeApp/src/androidMain` / `iosMain` — sadece platform giriş noktaları ve SQLite sürücüleri
