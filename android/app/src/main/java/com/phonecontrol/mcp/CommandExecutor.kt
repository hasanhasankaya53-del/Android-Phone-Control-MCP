package com.phonecontrol.mcp

import android.accessibilityservice.AccessibilityService
import org.json.JSONObject

object CommandExecutor {
    fun execute(cmd: ServerCommand): JSONObject {
        val svc = ControlAccessibilityService.instance
            ?: return JSONObject().put("ok", false).put("error", "Erisebilirlik hizmeti kapali")

        return when (cmd.type) {
            "screen_capture" -> {
                val shot = svc.takeScreenshotJpegBase64()
                    ?: return JSONObject().put("ok", false).put("error", "Ekran goruntusu alinamadi (API 30+)")
                JSONObject()
                    .put("ok", true)
                    .put("image", shot.first)
                    .put("width", shot.second)
                    .put("height", shot.third)
            }
            "move_cursor" -> {
                val x = cmd.args.optInt("x")
                val y = cmd.args.optInt("y")
                JSONObject().put("ok", true).put("message", "Isaretci: $x,$y (dokunus yok)")
            }
            "tap" -> {
                val x = cmd.args.optDouble("x").toFloat()
                val y = cmd.args.optDouble("y").toFloat()
                if (!svc.gestureTap(x, y)) JSONObject().put("ok", false).put("error", "Dokunus basarisiz")
                else JSONObject().put("ok", true).put("message", "Tamam")
            }
            "swipe" -> {
                val dm = svc.resources.displayMetrics
                val w = dm.widthPixels.toFloat()
                val h = dm.heightPixels.toFloat()
                val pts = if (cmd.args.has("direction")) {
                    when (cmd.args.getString("direction")) {
                        "up" -> listOf(w / 2, h * 0.7f, w / 2, h * 0.3f)
                        "down" -> listOf(w / 2, h * 0.3f, w / 2, h * 0.7f)
                        "left" -> listOf(w * 0.7f, h / 2, w * 0.3f, h / 2)
                        "right" -> listOf(w * 0.3f, h / 2, w * 0.7f, h / 2)
                        else -> return JSONObject().put("ok", false).put("error", "Gecersiz direction")
                    }
                } else {
                    listOf(
                        cmd.args.optDouble("x1").toFloat(),
                        cmd.args.optDouble("y1").toFloat(),
                        cmd.args.optDouble("x2").toFloat(),
                        cmd.args.optDouble("y2").toFloat()
                    )
                }
                val (x1, y1, x2, y2) = pts
                if (!svc.gestureSwipe(x1, y1, x2, y2)) JSONObject().put("ok", false).put("error", "Kaydirma basarisiz")
                else JSONObject().put("ok", true).put("message", "Tamam")
            }
            "type_text" -> {
                val text = cmd.args.optString("text", "")
                if (text.isBlank()) return JSONObject().put("ok", false).put("error", "Bos metin")
                if (Sensitive.looksSensitive(text)) {
                    return JSONObject().put("ok", false).put("error", "Hassas gorunen metin reddedildi")
                }
                if (!svc.typeIntoFocused(text)) {
                    JSONObject().put("ok", false).put("error", "Yazilamadi (odak yok veya parola alani)")
                } else JSONObject().put("ok", true).put("message", "Tamam")
            }
            "open_app" -> {
                val name = cmd.args.optString("name", "")
                if (name.isBlank()) return JSONObject().put("ok", false).put("error", "Uygulama adi yok")
                if (!svc.openAppByLabel(name)) JSONObject().put("ok", false).put("error", "Uygulama bulunamadi")
                else JSONObject().put("ok", true).put("message", "Tamam")
            }
            "press_button" -> {
                val button = cmd.args.optString("button", "")
                val action = when (button) {
                    "back" -> AccessibilityService.GLOBAL_ACTION_BACK
                    "home" -> AccessibilityService.GLOBAL_ACTION_HOME
                    "recents" -> AccessibilityService.GLOBAL_ACTION_RECENTS
                    else -> return JSONObject().put("ok", false).put("error", "Gecersiz dugme")
                }
                if (!svc.pressGlobal(action)) JSONObject().put("ok", false).put("error", "Dugme basarisiz")
                else JSONObject().put("ok", true).put("message", "Tamam")
            }
            else -> JSONObject().put("ok", false).put("error", "Bilinmeyen komut: ${cmd.type}")
        }
    }

    fun summarize(cmd: ServerCommand): String {
        val a = cmd.args
        val base = when (cmd.type) {
            "screen_capture" -> "Ekran goruntusu al"
            "move_cursor" -> "Isaretci (${a.optInt("x")}, ${a.optInt("y")}) - dokunus yok"
            "tap" -> "Dokun (${a.optInt("x")}, ${a.optInt("y")})"
            "swipe" -> if (a.has("direction")) "Kaydir: ${a.optString("direction")}"
            else "Kaydir (${a.optInt("x1")},${a.optInt("y1")}) -> (${a.optInt("x2")},${a.optInt("y2")})"
            "type_text" -> "Metin yaz: \"${a.optString("text").take(40)}\""
            "open_app" -> "Uygulama ac: ${a.optString("name")}"
            "press_button" -> "Sistem: ${a.optString("button")}"
            else -> cmd.type
        }
        return base + if (!cmd.client.isNullOrBlank()) "\nIstemci: ${cmd.client}" else ""
    }
}
