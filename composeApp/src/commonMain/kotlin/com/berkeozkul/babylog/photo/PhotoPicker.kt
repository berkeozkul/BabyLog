package com.berkeozkul.babylog.photo

enum class PhotoSource { GALLERY, CAMERA }

/**
 * Galeriden veya kameradan tek fotoğraf alır; görüntüyü küçültüp uygulamanın
 * kendi dizinine kaydeder ve kalıcı dosya yolunu döndürür (iptalde null).
 */
expect class PhotoPicker {
    fun pick(source: PhotoSource, onResult: (String?) -> Unit)
}
