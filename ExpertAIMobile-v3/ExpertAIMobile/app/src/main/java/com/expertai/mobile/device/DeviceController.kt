package com.expertai.mobile.device

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.net.URLEncoder

/**
 * Runs device commands with official Android APIs and intents only.
 * Android does not let apps toggle Wi-Fi or Bluetooth directly, so those open settings.
 */
class DeviceController(private val ctx: Context) {

    fun execute(cmd: Command): String = when (cmd) {
        is Command.OpenApp -> openApp(cmd.name)
        is Command.Volume -> {
            val dir = if (cmd.up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
            (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
                .adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
            if (cmd.up) "Volume badha diya" else "Volume kam kar diya"
        }
        is Command.Flashlight -> if (setTorch(cmd.on)) {
            "Flashlight ${if (cmd.on) "on" else "off"} kar di"
        } else {
            "Is phone par flashlight control nahi mil raha"
        }
        is Command.OpenSettings -> openSettings(cmd.page)
        Command.OpenCamera -> launch(
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Camera khol diya"
        )
        is Command.Alarm -> launch(
            Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, cmd.hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, cmd.minute)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false),
            "Alarm set karne ke liye clock khol diya"
        )
        is Command.Search -> launch(
            Intent(Intent.ACTION_VIEW, Uri.parse(
                "https://www.google.com/search?q=" + URLEncoder.encode(cmd.query, "UTF-8")
            )),
            "Google par \"${cmd.query}\" search khol diya"
        )
        is Command.Call -> call(cmd.target)
        is Command.WhatsApp -> whatsapp(cmd.number, cmd.message)
    }

    private fun openApp(name: String): String {
        val pm = ctx.packageManager
        val launchers = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        )
        val match = launchers.firstOrNull { it.loadLabel(pm).toString().equals(name, true) }
            ?: launchers.firstOrNull { it.loadLabel(pm).toString().contains(name, true) }
            ?: return "$name naam ka app nahi mila"
        val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: return "$name khul nahi paya"
        return launch(intent, "${match.loadLabel(pm)} khol diya")
    }

    private fun setTorch(on: Boolean): Boolean {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return try {
            cm.cameraIdList.any { id ->
                val hasFlash = cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                if (hasFlash) cm.setTorchMode(id, on)
                hasFlash
            }
        } catch (e: CameraAccessException) {
            false
        }
    }

    private fun openSettings(page: String): String {
        val action = when (page) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val msg = if (page == "wifi") {
            "Wi-Fi settings khol di. Android apps ko direct Wi-Fi on/off nahi karne deta, toggle wahan se karo"
        } else {
            "Settings khol di"
        }
        return launch(Intent(action), msg)
    }

    private fun call(target: String): String {
        val number = if (target.count { it.isDigit() } >= 6) {
            target.filter { it.isDigit() || it == '+' }
        } else {
            lookupContact(target) ?: return "$target ka number nahi mila. Contacts permission bhi check karo"
        }
        return launch(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")),
            "Dialer mein $target khul gaya, call tum dabaoge"
        )
    }

    private fun lookupContact(name: String): String? {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) return null
        return ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$name%"),
            null
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }

    private fun whatsapp(number: String, message: String): String {
        val digits = number.filter { it.isDigit() }
        val url = if (message.isBlank()) {
            "https://wa.me/$digits"
        } else {
            "https://wa.me/$digits?text=" + URLEncoder.encode(message, "UTF-8")
        }
        return launch(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)),
            "WhatsApp chat khol diya. Message check karke send tum karoge"
        )
    }

    private fun launch(intent: Intent, successMessage: String): String = try {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        successMessage
    } catch (e: ActivityNotFoundException) {
        "Ye action is phone par available nahi hai"
    }
}
