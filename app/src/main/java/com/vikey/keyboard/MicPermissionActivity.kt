package com.vikey.keyboard

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast

/** Màn hình trong suốt chỉ để xin quyền micro (bàn phím không tự xin quyền được). */
class MicPermissionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            finish(); return
        }
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 78)
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        val ok = res.isNotEmpty() && res[0] == PackageManager.PERMISSION_GRANTED
        Toast.makeText(
            this,
            if (ok) "Đã cấp quyền micro. Chạm lại biểu tượng micro trên bàn phím để nói."
            else "Chưa được cấp quyền micro, không thể nhận diện giọng nói.",
            Toast.LENGTH_LONG
        ).show()
        finish()
    }
}
