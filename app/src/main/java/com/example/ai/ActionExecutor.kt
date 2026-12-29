package com.example.ai

import android.Manifest
import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.example.voice.AssistantAccessibilityService
import com.example.voice.AssistantDeviceAdminReceiver
import com.example.voice.OverlayOrbService
import java.net.URLEncoder

class ActionExecutor(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())

    fun execute(action: AssistantAction): String = try {
        run(action)
    } catch (_: Exception) {
        "Ye kaam nahi ho saka. App ya permission check karein."
    }

    private fun startClockIntent(intent: Intent, message: String): String {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return message
    }

    private fun run(action: AssistantAction): String {
        // Security: AI-originated call/SMS always opens dialer/composer for user confirmation
        if (action.fromAi && (action.type == "CALL" || action.type == "SMS")) {
            val number = resolveNumber(action.target)
                ?: return "Contact '${action.target}' nahi mila."
            if (action.type == "SMS") {
                openSmsComposer(number, action.message)
            } else {
                context.startActivity(
                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return action.reply.ifEmpty { "Ready hai dost, aap confirm karein." }
        }

        val result = when (action.type) {
            "ALARM" -> {
                val match = Regex("(\\d{1,2})\\s*:\\s*(\\d{2})").find(action.target)
                    ?: return "Alarm ka time sahi nahi mila (misal: 07:30)."
                val h = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return "Invalid hour."
                val min = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: return "Invalid minute."
                startClockIntent(
                    Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_HOUR, h)
                        .putExtra(AlarmClock.EXTRA_MINUTES, min),
                    "Alarm %02d:%02d par set kar diya.".format(h, min)
                )
            }

            "TIMER" -> {
                val seconds = Regex("(\\d+)").find(action.target)?.groupValues?.get(1)?.toIntOrNull()
                    ?: return "Timer seconds sahi nahi mile."
                startClockIntent(
                    Intent(AlarmClock.ACTION_SET_TIMER)
                        .putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1)),
                    "$seconds second ka timer laga diya."
                )
            }

            "CALL" -> makePhoneCall(action.target)
            "SMS" -> sendSms(action.target, action.message)
            "WHATSAPP" -> sendWhatsApp(action.target, action.message, autoSend = !action.fromAi)
            "YOUTUBE" -> openYouTubeSearch(action.target)
            "BROWSER" -> openBrowser(action.target)
            "OPEN_APP" -> openAppByName(action.target)
            "OPEN_CAMERA" -> openCamera(front = false)
            "TAKE_PHOTO" -> takePhoto(front = false)
            "TAKE_SELFIE" -> takePhoto(front = true)
            "LOCK_SCREEN" -> lockScreen()

            "SAVE_MEMORY" -> {
                val fact = action.message.ifEmpty { action.target }
                AssistantMemoryStore.saveFact(context, fact)
                "Theek hai dost, maine yaad rakh liya: $fact"
            }

            "READ_MEMORY" -> "Mujhe ye sab yaad hai:\n${AssistantMemoryStore.getFactsSummary(context)}"

            "CLEAR_MEMORY" -> {
                AssistantMemoryStore.clearAll(context)
                "Saari saved memory clear kar di hai."
            }

            "SHOW_ORB" -> {
                if (Settings.canDrawOverlays(context)) {
                    ContextCompat.startForegroundService(
                        context,
                        Intent(context, OverlayOrbService::class.java)
                    )
                    "Floating AI Orb screen par aa gaya!"
                } else {
                    "Pehle Controls tab se Display Over Apps permission allow karein."
                }
            }

            "HIDE_ORB" -> {
                context.stopService(Intent(context, OverlayOrbService::class.java))
                "Floating AI Orb band kar diya."
            }

            "CLICK" -> {
                val svc = AssistantAccessibilityService.instance
                    ?: return "Pehle Screen Control enable karein."
                if (svc.clickByText(action.target)) "Clicked: ${action.target}"
                else "Screen par '${action.target}' nahi mila."
            }

            "TYPE" -> {
                val svc = AssistantAccessibilityService.instance
                    ?: return "Pehle Screen Control enable karein."
                val text = action.message.ifEmpty { action.target }
                if (svc.typeIntoFocusedOrEditable(text)) "Typed: $text"
                else "Koi input box active nahi mila."
            }

            "SCROLL_DOWN" -> {
                val svc = AssistantAccessibilityService.instance
                    ?: return "Pehle Screen Control enable karein."
                svc.scroll(down = true)
                "Neeche scroll kar diya."
            }

            "SCROLL_UP" -> {
                val svc = AssistantAccessibilityService.instance
                    ?: return "Pehle Screen Control enable karein."
                svc.scroll(down = false)
                "Oopar scroll kar diya."
            }

            "BACK" -> {
                val svc = AssistantAccessibilityService.instance
                    ?: return "Pehle Screen Control enable karein."
                svc.goBack()
                "Back press kar diya."
            }

            "HOME" -> {
                val svc = AssistantAccessibilityService.instance
                    ?: return "Pehle Screen Control enable karein."
                svc.goHome()
                "Home screen par aa gaye."
            }

            "RECENTS" -> {
                val svc = AssistantAccessibilityService.instance
                    ?: return "Pehle Screen Control enable karein."
                svc.openRecents()
                "Recent apps khol diye."
            }

            "NOTIFICATIONS" -> {
                val svc = AssistantAccessibilityService.instance
                    ?: return "Pehle Screen Control enable karein."
                svc.openNotifications()
                "Notifications panel khol diya."
            }

            "FLASHLIGHT_ON" -> setFlashlight(true)
            "FLASHLIGHT_OFF" -> setFlashlight(false)
            "VOLUME_UP" -> adjustVolume(AudioManager.ADJUST_RAISE)
            "VOLUME_DOWN" -> adjustVolume(AudioManager.ADJUST_LOWER)
            else -> action.reply.ifEmpty { "Ji dost, samajh nahi aaya. Dobara bolein!" }
        }

        return if (
            action.fromAi &&
            action.type != "REPLY" &&
            action.reply.isNotEmpty() &&
            !result.startsWith("Pehle") &&
            !result.contains("nahi mila")
        ) {
            action.reply
        } else {
            result
        }
    }

    private fun openCamera(front: Boolean): String {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (front) {
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            }
        }
        return try {
            context.startActivity(intent)
            "Camera khol diya hai."
        } catch (_: Exception) {
            "Camera app nahi mili."
        }
    }

    private fun takePhoto(front: Boolean): String {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (front) {
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            }
        }
        return try {
            context.startActivity(intent)
            if (AssistantAccessibilityService.isEnabled()) {
                handler.postDelayed({
                    val svc = AssistantAccessibilityService.instance ?: return@postDelayed
                    if (!svc.clickByText("Shutter")) {
                        svc.clickByText("Take photo")
                    }
                }, 2000)
            }
            if (front) "Selfie camera ready kar diya!" else "Photo camera ready kar diya!"
        } catch (_: Exception) {
            "Camera open karne mein masla aaya."
        }
    }

    private fun lockScreen(): String {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val comp = ComponentName(context, AssistantDeviceAdminReceiver::class.java)
        if (dpm.isAdminActive(comp)) {
            dpm.lockNow()
            return "Screen lock kar di hai."
        }
        val svc = AssistantAccessibilityService.instance
        if (svc != null && svc.lockScreenGlobal()) {
            return "Screen lock kar di hai."
        }
        return "Screen lock ke liye Admin ya Screen Control enable karein."
    }

    private fun makePhoneCall(target: String): String {
        val number = resolveNumber(target) ?: return "Contact '$target' nahi mila."
        val hasPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        val intent = if (hasPerm) {
            Intent(Intent.ACTION_CALL, Uri.parse("tel:$number"))
        } else {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return "$target ko call mila raha hoon."
    }

    private fun sendSms(target: String, message: String): String {
        val number = resolveNumber(target) ?: return "Contact '$target' nahi mila."
        val hasPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        return if (hasPerm && message.isNotBlank()) {
            try {
                @Suppress("DEPRECATION")
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java) ?: SmsManager.getDefault()
                } else {
                    SmsManager.getDefault()
                }
                smsManager.sendTextMessage(number, null, message, null, null)
                "$target ko SMS bhej diya."
            } catch (_: Exception) {
                openSmsComposer(number, message)
                "$target ke liye SMS composer khol diya."
            }
        } else {
            openSmsComposer(number, message)
            "$target ke liye SMS composer khol diya."
        }
    }

    private fun openSmsComposer(number: String, message: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun sendWhatsApp(target: String, message: String, autoSend: Boolean): String {
        val rawNumber = resolveNumber(target) ?: return "Contact '$target' nahi mila."
        val digitsOnly = rawNumber.replace(Regex("[^0-9]"), "")
        if (digitsOnly.length < 7) return "Invalid phone number for '$target'."
        val normalized = when {
            digitsOnly.startsWith("0") && digitsOnly.length == 11 -> "92" + digitsOnly.substring(1)
            else -> digitsOnly
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$normalized&text=$encoded")
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        if (autoSend && message.isNotBlank() && AssistantAccessibilityService.isEnabled()) {
            handler.postDelayed({
                AssistantAccessibilityService.instance?.clickByText("Send")
            }, 2200)
        }
        return "$target ka WhatsApp message ready kar diya."
    }

    private fun openYouTubeSearch(query: String): String {
        val clean = query.trim()
        val intent = if (clean.isEmpty()) {
            context.packageManager.getLaunchIntentForPackage("com.google.android.youtube")
                ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"))
        } else {
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=${URLEncoder.encode(clean, "UTF-8")}")
            )
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return if (clean.isEmpty()) "YouTube open kar diya." else "YouTube par '$clean' search kar raha hoon."
    }

    private fun openBrowser(queryOrUrl: String): String {
        val clean = queryOrUrl.trim()
        val uri = when {
            clean.isEmpty() -> Uri.parse("https://www.google.com")
            clean.startsWith("http://") || clean.startsWith("https://") -> Uri.parse(clean)
            clean.contains(".") && !clean.contains(" ") -> Uri.parse("https://$clean")
            else -> Uri.parse("https://www.google.com/search?q=${URLEncoder.encode(clean, "UTF-8")}")
        }
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        return if (clean.isEmpty()) "Browser open kar diya." else "Browser mein '$clean' open kar diya."
    }

    @SuppressLint("QueryPermissionsNeeded")
    private fun openAppByName(appName: String): String {
        val query = appName.lowercase().trim()
        if (query.isEmpty()) return "App ka naam batayein."
        val pm = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launchIntent, 0).map { resolve ->
            val label = resolve.loadLabel(pm).toString()
            val pkg = resolve.activityInfo.packageName
            Triple(label, pkg, pm.getLaunchIntentForPackage(pkg))
        }.filter { it.third != null }

        val best = apps.firstOrNull { it.first.equals(query, true) }
            ?: apps.firstOrNull { it.first.lowercase().startsWith(query) }
            ?: apps.firstOrNull { it.first.lowercase().contains(query) || it.second.lowercase().contains(query) }
            ?: return "App '$appName' mobile mein nahi mili."

        best.third?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(it)
            return "${best.first} open kar diya."
        }
        return "App '$appName' launch nahi ho saki."
    }

    private fun setFlashlight(on: Boolean): String = try {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull { camId ->
            cm.getCameraCharacteristics(camId)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: cm.cameraIdList.firstOrNull() ?: return "Flashlight nahi hai."
        cm.setTorchMode(id, on)
        if (on) "Flashlight ON kar di." else "Flashlight OFF kar di."
    } catch (_: Exception) {
        "Flashlight control fail hua."
    }

    private fun adjustVolume(direction: Int): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        return if (direction == AudioManager.ADJUST_RAISE) "Volume barha diya." else "Volume kam kar diya."
    }

    private fun resolveNumber(target: String): String? {
        val trimmed = target.trim()
        if (trimmed.matches(Regex("[+0-9\\s-]{6,}"))) return trimmed
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return null

        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        var partialMatch: String? = null
        val lowerTarget = trimmed.lowercase()
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val nIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val pIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            if (nIdx < 0 || pIdx < 0) return null
            while (cursor.moveToNext()) {
                val name = cursor.getString(nIdx)?.lowercase().orEmpty()
                val num = cursor.getString(pIdx) ?: continue
                if (name == lowerTarget) return num
                if (partialMatch == null && name.contains(lowerTarget)) partialMatch = num
            }
        }
        return partialMatch
    }
}
