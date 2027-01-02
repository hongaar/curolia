package com.curolia.app.session

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.curolia.app.nav.Captcha
import org.json.JSONObject

/**
 * Cloudflare Turnstile, the check that a person is not a robot. It has no library for Android,
 * only a web page's script, so this is the one place where the app still uses the phone's web
 * view: a small page that holds nothing but the check. It stays out of sight unless the check
 * wants the person to tap it, as on the web (`captcha-widget.tsx`).
 */
class TurnstileCaptcha(
    private val activity: Activity,
    private val siteKey: String,
    /** The check only runs on a page of a site it is set up for. */
    private val siteOrigin: String,
) : Captcha {
    private val main = Handler(Looper.getMainLooper())

    @SuppressLint("SetJavaScriptEnabled")
    override fun pass(then: (String?) -> Unit) {
        val dialog = Dialog(activity)
        val view = WebView(activity)
        var answered = false
        fun answer(token: String?) = main.post {
            if (answered) return@post
            answered = true
            dialog.dismiss()
            view.destroy()
            then(token)
        }
        view.settings.javaScriptEnabled = true
        view.addJavascriptInterface(
            object {
                @JavascriptInterface
                fun passed(token: String) = answer(token)

                @JavascriptInterface
                fun failed() = answer(null)

                @JavascriptInterface
                fun wantsTap() {
                    main.post { if (!answered && !activity.isFinishing) dialog.show() }
                }
            },
            "app",
        )
        dialog.setContentView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        dialog.setOnCancelListener { answer(null) }
        view.loadDataWithBaseURL("$siteOrigin/", page(siteKey), "text/html", "utf-8", null)
        main.postDelayed({ answer(null) }, GIVE_UP_MILLIS)
    }

    private companion object {
        /** A check nobody finished is given up after this long, so the form does not wait for ever. */
        const val GIVE_UP_MILLIS = 120_000L

        fun page(siteKey: String) = """
            <!doctype html><meta name="viewport" content="width=device-width, initial-scale=1">
            <body style="margin:0;padding:16px"><div id="check"></div>
            <script>
              function ready() {
                turnstile.render("#check", {
                  sitekey: ${JSONObject.quote(siteKey)},
                  appearance: "interaction-only",
                  size: "flexible",
                  callback: function (token) { app.passed(token); },
                  "error-callback": function () { app.failed(); return true; },
                  "before-interactive-callback": function () { app.wantsTap(); }
                });
              }
            </script>
            <script src="https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit&onload=ready" async defer></script>
            </body>
        """.trimIndent()
    }
}
