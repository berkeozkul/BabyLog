package com.berkeozkul.babylog.photo

enum class PhotoSource { GALLERY, CAMERA }

/**
 * Galeriden veya kameradan tek fotoğraf alır; görüntüyü küçültüp uygulamanın
 * kendi dizinine kaydeder ve kalıcı dosya yolunu döndürür (iptalde null).
 */
expect class PhotoPicker {
    fun pick(source: PhotoSource, onResult: (String?) -> Unit)
}

/**
 * Kayıtlı fotoğraf yolunu bu kurulumdaki gerçek konuma çevirir.
 * iOS her yeniden kurulumda uygulama klasörünün yolunu değiştirir; dosya aynı adla yeni klasörde durur.
 */
expect fun resolvePhotoPath(path: String): String

/** Görüntü yükleyici için dosya adresi. */
fun photoUri(path: String): String = "file://" + resolvePhotoPath(path)
