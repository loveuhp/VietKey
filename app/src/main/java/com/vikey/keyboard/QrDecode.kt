package com.vikey.keyboard

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/** Đọc mã QR từ ảnh (xử lý hoàn toàn trên máy, ZXing). Dùng chung cho màn quét QR và việc tự nhận QR trong ảnh chụp màn hình. */
object QrDecode {
    /** Đọc file ảnh, thu nhỏ nếu quá lớn (tối đa khoảng 2400 điểm ảnh mỗi chiều) rồi tìm mã QR. null = không có. */
    fun decodeFile(path: String): String? {
        val bmp = try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 2400 || bounds.outHeight / sample > 2400) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (e: Throwable) { null } ?: return null
        return try { decodeBitmap(bmp) } finally { try { bmp.recycle() } catch (e: Throwable) { } }
    }

    /** Thử nhiều cách (hai kiểu nhị phân hoá, ảnh đảo màu, thu nhỏ dần) vì ảnh chụp màn hình thường rất lớn. */
    fun decodeBitmap(bmp: Bitmap): String? {
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        var cur = bmp
        for (round in 0 until 4) {
            try {
                val w = cur.width
                val h = cur.height
                val px = IntArray(w * h)
                cur.getPixels(px, 0, w, 0, 0, w, h)
                val src = RGBLuminanceSource(w, h, px)
                val inv = src.invert()
                val tries = listOf(
                    BinaryBitmap(HybridBinarizer(src)), BinaryBitmap(GlobalHistogramBinarizer(src)),
                    BinaryBitmap(HybridBinarizer(inv))
                )
                for (b in tries) {
                    try { return QRCodeReader().decode(b, hints).text } catch (e: Exception) { }
                }
                if (w < 500 || h < 500) break
                cur = Bitmap.createScaledBitmap(cur, w / 2, h / 2, true)
            } catch (e: Throwable) { return null }
        }
        return null
    }
}
