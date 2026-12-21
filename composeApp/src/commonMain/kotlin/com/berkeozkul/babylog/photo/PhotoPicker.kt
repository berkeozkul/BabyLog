package com.berkeozkul.babylog.photo

enum class PhotoSource { GALLERY, CAMERA }

/**
 * Galeriden veya kameradan tek fotoğraf alır; görüntüyü küçültüp uygulamanın
 * kendi dizinine kaydeder ve kalıcı dosya yolunu döndürür (iptalde null).
 */
expect class PhotoPicker {
    fun pick(source: PhotoSource, onResult: (String?) -> Unit)
    /** Kamerayı açar; [guidePath] verilirse vizörün üstünde yarı saydam gösterir (iOS). */
    fun pickCameraWithGuide(guidePath: String?, onResult: (String?) -> Unit)
}

/**
 * Kayıtlı fotoğraf yolunu bu kurulumdaki gerçek konuma çevirir.
 * iOS her yeniden kurulumda uygulama klasörünün yolunu değiştirir; dosya aynı adla yeni klasörde durur.
 */
expect fun resolvePhotoPath(path: String): String

/** Görüntü yükleyici için dosya adresi. */
fun photoUri(path: String): String = "file://" + resolvePhotoPath(path)

/**
 * Fotoğrafın [x],[y],[w],[h] (0–1, yönü düzeltilmiş görüntüye göre) bölgesini kırpıp
 * 160 px kare JPEG yapar ve base64 döndürür. Aile içinde paylaşılan profil fotoğrafı için.
 */
expect fun cropAvatarJpeg(path: String, x: Float, y: Float, w: Float, h: Float): String?

/**
 * Nini'ye gönderilecek fotoğraf: [jpeg] en uzun kenarı en fazla 1280 px, yeniden kodlanmış
 * (EXIF/konum dahil hiçbir meta veri yok); [thumb] sohbet geçmişinde kalan ~32 px küçük önizleme.
 * Yalnız bellekte tutulur.
 */
class ChatImage(val jpeg: ByteArray, val thumb: ByteArray)

/** [path]'teki fotoğrafı [ChatImage]'e çevirir ve kaynak dosyayı siler (cihazda saklanmasın). */
expect fun prepareChatImage(path: String): ChatImage?

/**
 * Aile eşitlemesi için fotoğrafı küçültür: en uzun kenar [edge] px, JPEG. Zaten küçükse ya da
 * çözülemezse null döner (çağıran özgün veriyi kullanır). Tam boy fotoğraflar her eşitlemede
 * yeniden gönderildiği için istek zaman aşımına düşüyordu.
 */
expect fun shrinkPhotoBase64(b64: String, edge: Int): String?
