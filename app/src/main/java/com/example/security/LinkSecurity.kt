package com.example.security

import com.example.model.LinkPlatform
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

sealed interface LinkBuildResult {
    data class Valid(
        val url: String,
        val normalizedTarget: String,
        val securityNotes: List<String> = emptyList(),
    ) : LinkBuildResult

    data class Invalid(val reason: String) : LinkBuildResult
}

data class LinkInspectionReport(
    val originalInput: String,
    val isSafe: Boolean,
    val protocol: String,
    val host: String,
    val hasUserInfoSpoof: Boolean,
    val hasLocalNetworkHost: Boolean,
    val trackingParamsFound: List<String>,
    val cleanedUrl: String?,
    val issues: List<String>,
)

object LinkSecurity {

    // Strips ASCII control chars, zero-width chars, and BiDi override chars (e.g. U+202E RLO spoofing)
    private val INVISIBLE_AND_CONTROL_CHARS = Regex("[\\u0000-\\u001F\\u007F\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]")
    private val TELEGRAM_HANDLE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]{3,31}$")
    private val TELEGRAM_INVITE_REGEX = Regex("^[a-zA-Z0-9_-]{8,64}$")
    private val TELEGRAM_START_REGEX = Regex("^[a-zA-Z0-9_-]{1,64}$")
    private val WHATSAPP_GROUP_REGEX = Regex("^[a-zA-Z0-9]{15,35}$")
    private val WHATSAPP_CHANNEL_REGEX = Regex("^[a-zA-Z0-9_-]{10,48}$")
    private val INSTAGRAM_REGEX = Regex("^[a-zA-Z0-9._]{1,30}$")
    private val TIKTOK_REGEX = Regex("^[a-zA-Z0-9._]{2,24}$")
    private val YOUTUBE_HANDLE_REGEX = Regex("^[a-zA-Z0-9._-]{3,30}$")
    private val YOUTUBE_PATH_REGEX = Regex("^[a-zA-Z0-9_/@.-]{1,120}$")
    private val YOUTUBE_QUERY_VAL_REGEX = Regex("^[a-zA-Z0-9_-]{1,64}$")
    private val X_HANDLE_REGEX = Regex("^[a-zA-Z0-9_]{1,15}$")
    private val FACEBOOK_REGEX = Regex("^[a-zA-Z0-9.]{5,50}$")
    private val SNAPCHAT_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9._-]{2,14}$")
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,24}$")
    private val UTM_PARAM_REGEX = Regex("^[a-zA-Z0-9_.-]{1,40}$")
    private val STRICT_HOSTNAME_REGEX = Regex("^([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,24}$")
    private val TRACKING_QUERY_KEYS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "fbclid", "gclid", "igshid", "si", "mc_cid", "mc_eid"
    )
    private val ALLOWED_YOUTUBE_QUERY_KEYS = setOf("v", "list", "t", "index")

    private fun sanitizeRawInput(input: String): String {
        return input.replace(INVISIBLE_AND_CONTROL_CHARS, "").trim()
    }

    private fun encodeQueryParam(value: String): String {
        return URLEncoder.encode(value.trim(), StandardCharsets.UTF_8.name())
            .replace("+", "%20")
    }

    fun buildAndValidateLink(
        platform: LinkPlatform,
        rawInput: String,
        extraParam: String = "",
        utmSource: String = "",
        utmMedium: String = "",
        utmCampaign: String = "",
    ): LinkBuildResult {
        val cleaned = sanitizeRawInput(rawInput)
        if (cleaned.isEmpty()) {
            return LinkBuildResult.Invalid("أدخل البيانات المطلوبة لإنشاء الرابط.")
        }
        if (cleaned.length > 300 && platform != LinkPlatform.CUSTOM_HTTPS) {
            return LinkBuildResult.Invalid("النص المدخل طويل جداً (الحد الأقصى 300 حرف).")
        }
        if (cleaned.contains('\\')) {
            return LinkBuildResult.Invalid("تم حظر الرمز (\\) لمنع تشويه أو تضليل مسار الرابط.")
        }
        if (hasDangerousSchemePrefix(cleaned)) {
            return LinkBuildResult.Invalid("تم حظر هذا النوع من الروابط لحمايتك (بروتوكول غير آمن).")
        }

        return when (platform) {
            LinkPlatform.TELEGRAM_CHANNEL -> buildTelegramChannel(cleaned)
            LinkPlatform.TELEGRAM_INVITE -> buildTelegramInvite(cleaned)
            LinkPlatform.TELEGRAM_BOT -> buildTelegramBot(cleaned, sanitizeRawInput(extraParam))
            LinkPlatform.WHATSAPP_GROUP -> buildWhatsAppGroup(cleaned)
            LinkPlatform.WHATSAPP_DIRECT -> buildWhatsAppDirect(cleaned, sanitizeRawInput(extraParam))
            LinkPlatform.WHATSAPP_CHANNEL -> buildWhatsAppChannel(cleaned)
            LinkPlatform.INSTAGRAM -> buildHandleUrl(
                raw = cleaned,
                prefixHosts = listOf("instagram.com", "www.instagram.com"),
                regex = INSTAGRAM_REGEX,
                urlPrefix = "https://instagram.com/",
                invalidMsg = "اسم مستخدم إنستجرام غير صالح (حروف وأرقام ونقطة و _ فقط)."
            )
            LinkPlatform.TIKTOK -> buildHandleUrl(
                raw = cleaned,
                prefixHosts = listOf("tiktok.com", "www.tiktok.com"),
                regex = TIKTOK_REGEX,
                urlPrefix = "https://www.tiktok.com/@",
                invalidMsg = "اسم مستخدم تيك توك غير صالح (2 إلى 24 حرفاً)."
            )
            LinkPlatform.YOUTUBE -> buildYouTubeUrl(cleaned)
            LinkPlatform.X_TWITTER -> buildHandleUrl(
                raw = cleaned,
                prefixHosts = listOf("x.com", "www.x.com", "twitter.com", "www.twitter.com"),
                regex = X_HANDLE_REGEX,
                urlPrefix = "https://x.com/",
                invalidMsg = "اسم مستخدم X غير صالح (1 إلى 15 حرفاً أو أرقاماً أو _)."
            )
            LinkPlatform.FACEBOOK -> buildHandleUrl(
                raw = cleaned,
                prefixHosts = listOf("facebook.com", "www.facebook.com", "fb.com"),
                regex = FACEBOOK_REGEX,
                urlPrefix = "https://www.facebook.com/",
                invalidMsg = "اسم صفحة فيسبوك غير صالح (5 إلى 50 حرفاً)."
            )
            LinkPlatform.SNAPCHAT -> buildHandleUrl(
                raw = cleaned,
                prefixHosts = listOf("snapchat.com", "www.snapchat.com"),
                regex = SNAPCHAT_REGEX,
                urlPrefix = "https://www.snapchat.com/add/",
                extraPathPrefix = "add/",
                invalidMsg = "اسم مستخدم سناب شات غير صالح (3 إلى 15 حرفاً يبدأ بحرف)."
            )
            LinkPlatform.CUSTOM_HTTPS -> buildCustomHttpsUrl(
                raw = cleaned,
                utmSource = sanitizeRawInput(utmSource),
                utmMedium = sanitizeRawInput(utmMedium),
                utmCampaign = sanitizeRawInput(utmCampaign)
            )
            LinkPlatform.EMAIL_MAILTO -> buildMailtoUrl(cleaned, sanitizeRawInput(extraParam))
        }
    }

    private fun hasDangerousSchemePrefix(raw: String): Boolean {
        val lower = raw.lowercase(Locale.ROOT).trimStart()
        return lower.startsWith("javascript:") ||
            lower.startsWith("data:") ||
            lower.startsWith("vbscript:") ||
            lower.startsWith("file:") ||
            lower.startsWith("content:") ||
            lower.startsWith("intent:") ||
            lower.startsWith("ftp:") ||
            lower.startsWith("tel:")
    }

    private fun hasPathTraversal(path: String?): Boolean {
        if (path.isNullOrEmpty()) return false
        return path.split('/').any { it == ".." || it == "." }
    }

    private fun extractPathFromUrlIfMatched(raw: String, allowedHosts: List<String>): String? {
        if (!raw.contains("://") && !allowedHosts.any { raw.lowercase(Locale.ROOT).startsWith("$it/") }) {
            return null
        }
        val candidate = if (raw.contains("://")) raw else "https://$raw"
        val uri = try {
            URI(candidate)
        } catch (_: Exception) {
            return ""
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "https" && scheme != "http") return ""
        if (!uri.rawUserInfo.isNullOrEmpty() || !uri.userInfo.isNullOrEmpty()) return ""
        if (uri.port != -1 && uri.port != 443) return ""
        val host = uri.host?.lowercase(Locale.ROOT) ?: return ""
        if (host !in allowedHosts) return ""
        return (uri.path ?: "").trim('/')
    }

    private fun buildTelegramChannel(cleaned: String): LinkBuildResult {
        val extracted = extractPathFromUrlIfMatched(
            cleaned,
            listOf("t.me", "www.t.me", "telegram.me", "www.telegram.me")
        )
        val handle = (extracted ?: cleaned).removePrefix("@").substringBefore('/').substringBefore('?')
        if (!TELEGRAM_HANDLE_REGEX.matches(handle)) {
            return LinkBuildResult.Invalid(
                "معرّف قناة تليجرام يجب أن يبدأ بحرف إنجليزي (5 إلى 32 حرفاً، أرقام أو _)."
            )
        }
        return LinkBuildResult.Valid(
            url = "https://t.me/$handle",
            normalizedTarget = handle,
            securityNotes = listOf("نطاق t.me الرسمي موثّق", "بروتوكول HTTPS مشفّر")
        )
    }

    private fun buildTelegramInvite(cleaned: String): LinkBuildResult {
        val extracted = extractPathFromUrlIfMatched(
            cleaned,
            listOf("t.me", "www.t.me", "telegram.me", "www.telegram.me")
        )
        var code = (extracted ?: cleaned).substringBefore('?').trim('/')
        if (code.startsWith("joinchat/")) {
            code = code.removePrefix("joinchat/")
        }
        code = code.removePrefix("+")
        if (!TELEGRAM_INVITE_REGEX.matches(code)) {
            return LinkBuildResult.Invalid(
                "كود دعوة تليجرام غير صالح. أدخل الكود بعد علامة + أو الصق رابط الدعوة كاملاً."
            )
        }
        return LinkBuildResult.Valid(
            url = "https://t.me/+$code",
            normalizedTarget = "+$code",
            securityNotes = listOf("رابط دعوة خاصة عبر t.me الرسمي", "محمي من التوجيه المزيّف")
        )
    }

    private fun buildTelegramBot(cleaned: String, startParam: String): LinkBuildResult {
        val extracted = extractPathFromUrlIfMatched(
            cleaned,
            listOf("t.me", "www.t.me", "telegram.me", "www.telegram.me")
        )
        val handle = (extracted ?: cleaned).removePrefix("@").substringBefore('/').substringBefore('?')
        if (!TELEGRAM_HANDLE_REGEX.matches(handle)) {
            return LinkBuildResult.Invalid(
                "معرّف البوت يجب أن يكون اسم مستخدم تليجرام صالحاً (مثل my_helper_bot)."
            )
        }
        if (startParam.isNotEmpty() && !TELEGRAM_START_REGEX.matches(startParam)) {
            return LinkBuildResult.Invalid(
                "كود البداية start يقبل فقط الحروف الإنجليزية والأرقام و - و _ (حتى 64 حرفاً)."
            )
        }
        val finalUrl = if (startParam.isEmpty()) {
            "https://t.me/$handle"
        } else {
            "https://t.me/$handle?start=$startParam"
        }
        return LinkBuildResult.Valid(
            url = finalUrl,
            normalizedTarget = handle,
            securityNotes = listOf("رابط بوت تليجرام رسمي", "معامل start منقّح وآمن")
        )
    }

    private fun buildWhatsAppGroup(cleaned: String): LinkBuildResult {
        val extracted = extractPathFromUrlIfMatched(
            cleaned,
            listOf("chat.whatsapp.com", "www.chat.whatsapp.com")
        )
        val code = (extracted ?: cleaned).substringBefore('?').trim('/')
        if (!WHATSAPP_GROUP_REGEX.matches(code)) {
            return LinkBuildResult.Invalid(
                "كود دعوة جروب واتساب غير صالح. الصق رابط chat.whatsapp.com أو الكود المكوّن من حروف وأرقام."
            )
        }
        return LinkBuildResult.Valid(
            url = "https://chat.whatsapp.com/$code",
            normalizedTarget = code,
            securityNotes = listOf("نطاق chat.whatsapp.com الرسمي", "بروتوكول HTTPS مشفّر")
        )
    }

    private fun buildWhatsAppDirect(cleaned: String, message: String): LinkBuildResult {
        if (message.length > 240) {
            return LinkBuildResult.Invalid("الرسالة التلقائية يجب ألا تتجاوز 240 حرفاً.")
        }

        if (cleaned.equals("share", ignoreCase = true)) {
            val safeMessage = message.ifBlank { "مرحباً! تواصل معي عبر Lenxwa" }
            val shareUrl = "https://wa.me/?text=${encodeQueryParam(safeMessage)}"
            if (shareUrl.length > 1000) {
                return LinkBuildResult.Invalid("الرابط الناتج أطول من الحد الآمن المسموح.")
            }
            return LinkBuildResult.Valid(
                url = shareUrl,
                normalizedTarget = "share",
                securityNotes = listOf("نطاق wa.me الرسمي للمشاركة الفورية", "تشفير UTF-8 آمن لنص الرسالة")
            )
        }

        val extracted = extractPathFromUrlIfMatched(
            cleaned,
            listOf("wa.me", "www.wa.me", "api.whatsapp.com")
        )
        val rawDigits = (extracted ?: cleaned).let {
            if (it.startsWith("00")) it.drop(2) else it
        }.filter { it.isDigit() }

        if (rawDigits.length !in 7..15) {
            return LinkBuildResult.Invalid(
                "أدخل رقم هاتف دولي صحيح (من 7 إلى 15 رقماً) أو استخدم الإنشاء التلقائي."
            )
        }
        val finalUrl = if (message.isEmpty()) {
            "https://wa.me/$rawDigits"
        } else {
            "https://wa.me/$rawDigits?text=${encodeQueryParam(message)}"
        }
        if (finalUrl.length > 1000) {
            return LinkBuildResult.Invalid("الرابط الناتج أطول من الحد الآمن المسموح.")
        }
        return LinkBuildResult.Valid(
            url = finalUrl,
            normalizedTarget = "+$rawDigits",
            securityNotes = listOf("نطاق wa.me الرسمي", "تشفير UTF-8 آمن لنص الرسالة")
        )
    }

    private fun buildWhatsAppChannel(cleaned: String): LinkBuildResult {
        val extracted = extractPathFromUrlIfMatched(
            cleaned,
            listOf("whatsapp.com", "www.whatsapp.com")
        )
        val code = (extracted ?: cleaned)
            .removePrefix("channel/")
            .substringBefore('?')
            .trim('/')
        if (!WHATSAPP_CHANNEL_REGEX.matches(code)) {
            return LinkBuildResult.Invalid(
                "معرّف قناة واتساب غير صالح. الصق رابط القناة أو المعرّف الصحيح."
            )
        }
        return LinkBuildResult.Valid(
            url = "https://whatsapp.com/channel/$code",
            normalizedTarget = code,
            securityNotes = listOf("نطاق whatsapp.com/channel الرسمي", "HTTPS مشفّر")
        )
    }

    private fun buildHandleUrl(
        raw: String,
        prefixHosts: List<String>,
        regex: Regex,
        urlPrefix: String,
        invalidMsg: String,
        extraPathPrefix: String = "",
    ): LinkBuildResult {
        val extracted = extractPathFromUrlIfMatched(raw, prefixHosts)
        var handle = (extracted ?: raw).removePrefix("@")
        if (extraPathPrefix.isNotEmpty()) {
            handle = handle.removePrefix(extraPathPrefix)
        }
        handle = handle.substringBefore('/').substringBefore('?')
        if (!regex.matches(handle)) {
            return LinkBuildResult.Invalid(invalidMsg)
        }
        return LinkBuildResult.Valid(
            url = "$urlPrefix$handle",
            normalizedTarget = handle,
            securityNotes = listOf("تم التحقق من صيغة اسم المستخدم", "بروتوكول HTTPS إلزامي")
        )
    }

    private fun buildYouTubeUrl(raw: String): LinkBuildResult {
        val lower = raw.lowercase(Locale.ROOT)
        if (lower.startsWith("http://")) {
            return LinkBuildResult.Invalid("استخدم https:// فقط لحماية الرابط.")
        }
        if (lower.startsWith("https://")) {
            val uri = try {
                URI(raw)
            } catch (_: Exception) {
                return LinkBuildResult.Invalid("رابط يوتيوب غير صالح.")
            }
            val host = uri.host?.lowercase(Locale.ROOT) ?: return LinkBuildResult.Invalid("نطاق الرابط غير صالح.")
            if (!uri.rawUserInfo.isNullOrEmpty() || !uri.userInfo.isNullOrEmpty()) {
                return LinkBuildResult.Invalid("الرابط يحتوي على بيانات انتحال هوية (@) مرفوضة أمنياً.")
            }
            if (uri.port != -1 && uri.port != 443) {
                return LinkBuildResult.Invalid("المنفذ غير مسموح به في الرابط.")
            }
            val allowedHosts = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be")
            if (host !in allowedHosts) {
                return LinkBuildResult.Invalid("يُسمح فقط بنطاقات youtube.com أو youtu.be الرسمية.")
            }
            val path = (uri.path ?: "").trim('/')
            if (path.isEmpty() || hasPathTraversal(path) || !YOUTUBE_PATH_REGEX.matches(path)) {
                return LinkBuildResult.Invalid("مسار القناة أو الفيديو في يوتيوب غير صالح.")
            }
            val safeQueryParams = (uri.rawQuery ?: "")
                .split('&')
                .filter { it.isNotBlank() }
                .mapNotNull { pair ->
                    val k = pair.substringBefore('=').lowercase(Locale.ROOT)
                    val v = pair.substringAfter('=', "")
                    if (k in ALLOWED_YOUTUBE_QUERY_KEYS && YOUTUBE_QUERY_VAL_REGEX.matches(v)) {
                        "$k=$v"
                    } else {
                        null
                    }
                }
            val cleanQuery = if (safeQueryParams.isEmpty()) "" else "?${safeQueryParams.joinToString("&")}"
            val finalUrl = "https://$host/$path$cleanQuery"
            if (finalUrl.length > 1000) {
                return LinkBuildResult.Invalid("الرابط طويل جداً.")
            }
            return LinkBuildResult.Valid(
                url = finalUrl,
                normalizedTarget = path,
                securityNotes = listOf("نطاق يوتيوب رسمي موثّق", "تم تنظيف معاملات التتبع غير الضرورية")
            )
        }

        val handle = raw.removePrefix("@").trim('/')
        if (!YOUTUBE_HANDLE_REGEX.matches(handle)) {
            return LinkBuildResult.Invalid("أدخل معرّف قناة يوتيوب صالحاً أو رابطاً كاملاً بصيغة https://")
        }
        return LinkBuildResult.Valid(
            url = "https://www.youtube.com/@$handle",
            normalizedTarget = "@$handle",
            securityNotes = listOf("رابط قناة يوتيوب رسمي", "HTTPS مشفّر")
        )
    }

    private fun buildCustomHttpsUrl(
        raw: String,
        utmSource: String,
        utmMedium: String,
        utmCampaign: String,
    ): LinkBuildResult {
        val lower = raw.lowercase(Locale.ROOT)
        if (lower.startsWith("http://")) {
            return LinkBuildResult.Invalid("الروابط غير المشفّرة http:// مرفوضة. استخدم https:// فقط.")
        }
        if (raw.contains(' ')) {
            return LinkBuildResult.Invalid("الرابط لا يمكن أن يحتوي على مسافات.")
        }
        val candidate = if (lower.startsWith("https://")) raw else "https://$raw"
        val uri = try {
            URI(candidate)
        } catch (_: Exception) {
            return LinkBuildResult.Invalid("صيغة الرابط غير صحيحة.")
        }
        if (uri.scheme?.lowercase(Locale.ROOT) != "https") {
            return LinkBuildResult.Invalid("يُسمح فقط ببروتوكول https:// الآمن.")
        }
        if (!uri.rawUserInfo.isNullOrEmpty() || !uri.userInfo.isNullOrEmpty() || candidate.substringAfter("://").substringBefore('/').contains('@')) {
            return LinkBuildResult.Invalid("تم حظر الرابط لاحتوائه على userinfo (@) قد يُستخدم للانتحال.")
        }
        if (uri.port != -1 && uri.port != 443) {
            return LinkBuildResult.Invalid("يُسمح فقط بالمنفذ الآمن القياسي (443) للروابط.")
        }
        val asciiUri = try {
            URI(uri.toASCIIString())
        } catch (_: Exception) {
            return LinkBuildResult.Invalid("صيغة النطاق غير صالحة.")
        }
        val host = asciiUri.host?.lowercase(Locale.ROOT)
            ?: return LinkBuildResult.Invalid("النطاق (Domain) غير موجود في الرابط.")
        if (host.startsWith("xn--") || host.contains(".xn--")) {
            return LinkBuildResult.Invalid("تم حظر نطاقات Punycode (xn--) لاحتمال انتحال الأسماء المتشابهة.")
        }
        if (!STRICT_HOSTNAME_REGEX.matches(host)) {
            return LinkBuildResult.Invalid("أدخل اسم نطاق إنجليزي صحيح مثل example.com.")
        }
        if (isBlockedInternalHost(host)) {
            return LinkBuildResult.Invalid("تم حظر العناوين المحلية والداخلية لحماية الشبكة.")
        }
        if (hasPathTraversal(asciiUri.rawPath)) {
            return LinkBuildResult.Invalid("تم حظر مسار التجاوز (..) في الرابط.")
        }

        val extraParams = mutableListOf<String>()
        if (utmSource.isNotEmpty()) {
            if (!UTM_PARAM_REGEX.matches(utmSource)) {
                return LinkBuildResult.Invalid("وسم utm_source يقبل حروفاً وأرقاماً و _ - . فقط.")
            }
            extraParams += "utm_source=${encodeQueryParam(utmSource)}"
        }
        if (utmMedium.isNotEmpty()) {
            if (!UTM_PARAM_REGEX.matches(utmMedium)) {
                return LinkBuildResult.Invalid("وسم utm_medium يقبل حروفاً وأرقاماً و _ - . فقط.")
            }
            extraParams += "utm_medium=${encodeQueryParam(utmMedium)}"
        }
        if (utmCampaign.isNotEmpty()) {
            if (!UTM_PARAM_REGEX.matches(utmCampaign)) {
                return LinkBuildResult.Invalid("وسم utm_campaign يقبل حروفاً وأرقاماً و _ - . فقط.")
            }
            extraParams += "utm_campaign=${encodeQueryParam(utmCampaign)}"
        }

        val base = asciiUri.toASCIIString().substringBefore('#')
        val joined = if (extraParams.isEmpty()) {
            base
        } else {
            val sep = if (base.contains('?')) "&" else "?"
            "$base$sep${extraParams.joinToString("&")}"
        }
        if (joined.contains(' ') || joined.contains('\\') || joined.length > 1000) {
            return LinkBuildResult.Invalid("الرابط الناتج يحتوي على محارف غير آمنة أو يتجاوز الحد المسموح (1000 حرف).")
        }
        return LinkBuildResult.Valid(
            url = joined,
            normalizedTarget = host,
            securityNotes = listOf(
                "بروتوكول HTTPS مشفّر ومنفذ قياسي",
                "خالي من الانتحال والروابط الداخلية وPunycode"
            )
        )
    }

    private fun buildMailtoUrl(cleaned: String, subject: String): LinkBuildResult {
        val email = cleaned.removePrefix("mailto:").substringBefore('?').trim()
        if (!EMAIL_REGEX.matches(email)) {
            return LinkBuildResult.Invalid("أدخل عنوان بريد إلكتروني صحيح.")
        }
        if (subject.length > 150) {
            return LinkBuildResult.Invalid("موضوع البريد يجب ألا يتجاوز 150 حرفاً.")
        }
        val finalUrl = if (subject.isEmpty()) {
            "mailto:$email"
        } else {
            "mailto:$email?subject=${encodeQueryParam(subject)}"
        }
        return LinkBuildResult.Valid(
            url = finalUrl,
            normalizedTarget = email,
            securityNotes = listOf("عنوان بريد موثّق", "موضوع البريد مشفّر آلياً")
        )
    }

    fun isBlockedInternalHost(host: String): Boolean {
        val h = host.lowercase(Locale.ROOT).trim('[', ']')
        if (h == "localhost" || h.endsWith(".localhost") || h.endsWith(".local") || h.endsWith(".internal")) {
            return true
        }
        if (h == "::1" || h == "0:0:0:0:0:0:0:1" || h == "::" || h == "0.0.0.0") return true
        if (h.startsWith("fe80:") || h.startsWith("fc") || h.startsWith("fd") || h.startsWith("::ffff:127.") || h.startsWith("::ffff:10.") || h.startsWith("::ffff:192.168.")) {
            return true
        }

        // Single-integer obfuscated IPv4 (e.g. 2130706433) or hex IPv4 (0x7f000001)
        if (h.matches(Regex("^0x[0-9a-f]+$")) || h.matches(Regex("^\\d+$"))) {
            return true
        }

        val ipv4Parts = h.split('.')
        if (ipv4Parts.size == 4 && ipv4Parts.all { it.toIntOrNull() in 0..255 }) {
            val a = ipv4Parts[0].toInt()
            val b = ipv4Parts[1].toInt()
            if (a == 127 || a == 10 || a == 0) return true
            if (a == 169 && b == 254) return true
            if (a == 172 && b in 16..31) return true
            if (a == 192 && b == 168) return true
            if (a == 100 && b in 64..127) return true
        }
        return false
    }

    fun isSafeToOpenExternally(url: String): Boolean {
        val trimmed = sanitizeRawInput(url)
        if (trimmed != url.trim()) return false
        if (trimmed.isEmpty() || trimmed.length > 1000 || trimmed.contains(' ') || trimmed.contains('\\')) return false
        if (hasDangerousSchemePrefix(trimmed)) return false
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            when (scheme) {
                "https" -> {
                    if (!uri.rawUserInfo.isNullOrEmpty() || !uri.userInfo.isNullOrEmpty()) return false
                    if (trimmed.substringAfter("://").substringBefore('/').contains('@')) return false
                    if (uri.port != -1 && uri.port != 443) return false
                    val host = uri.host?.lowercase(Locale.ROOT) ?: return false
                    if (host.startsWith("xn--") || host.contains(".xn--")) return false
                    STRICT_HOSTNAME_REGEX.matches(host) &&
                        !isBlockedInternalHost(host) &&
                        !hasPathTraversal(uri.rawPath)
                }
                "mailto" -> EMAIL_REGEX.matches(trimmed.removePrefix("mailto:").substringBefore('?'))
                else -> false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun inspectAnyUrl(rawUrl: String): LinkInspectionReport {
        val trimmed = sanitizeRawInput(rawUrl)
        if (trimmed.isEmpty()) {
            return LinkInspectionReport(
                originalInput = rawUrl,
                isSafe = false,
                protocol = "غير محدد",
                host = "-",
                hasUserInfoSpoof = false,
                hasLocalNetworkHost = false,
                trackingParamsFound = emptyList(),
                cleanedUrl = null,
                issues = listOf("أدخل رابطاً لفحصه.")
            )
        }
        if (hasDangerousSchemePrefix(trimmed)) {
            val scheme = trimmed.substringBefore(':').lowercase(Locale.ROOT)
            return LinkInspectionReport(
                originalInput = trimmed,
                isSafe = false,
                protocol = scheme,
                host = "محظور",
                hasUserInfoSpoof = false,
                hasLocalNetworkHost = false,
                trackingParamsFound = emptyList(),
                cleanedUrl = null,
                issues = listOf("بروتوكول خطير ($scheme:) قد ينفّذ شيفرات أو يسرق بيانات.")
            )
        }

        val uri = try {
            URI(if (trimmed.contains("://") || trimmed.startsWith("mailto:", ignoreCase = true)) trimmed else "https://$trimmed")
        } catch (_: Exception) {
            return LinkInspectionReport(
                originalInput = trimmed,
                isSafe = false,
                protocol = "غير صالح",
                host = "-",
                hasUserInfoSpoof = false,
                hasLocalNetworkHost = false,
                trackingParamsFound = emptyList(),
                cleanedUrl = null,
                issues = listOf("تعذّر تحليل الرابط؛ الصيغة غير سليمة.")
            )
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: "غير معروف"
        val host = uri.host?.lowercase(Locale.ROOT) ?: "-"
        val hasUserInfo = !uri.rawUserInfo.isNullOrEmpty() || !uri.userInfo.isNullOrEmpty() ||
            (scheme == "https" && trimmed.substringAfter("://").substringBefore('/').contains('@'))
        val isLocal = host != "-" && isBlockedInternalHost(host)
        val issues = mutableListOf<String>()

        if (scheme != "https" && scheme != "mailto") {
            issues += "البروتوكول ($scheme) غير مشفّر؛ يُنصح باستخدام HTTPS فقط."
        }
        if (trimmed.contains('\\')) {
            issues += "الرابط يحتوي على شرطة مائلة عكسية (\\) قد تسبب تضليل التوجيه."
        }
        if (hasUserInfo) {
            issues += "تحذير انتحال: الرابط يحتوي على @ قبل النطاق لإخفاء الوجهة الحقيقية."
        }
        if (isLocal) {
            issues += "تحذير: الرابط يشير إلى عنوان شبكة داخلية أو محلية."
        }
        if (host.startsWith("xn--") || host.contains(".xn--")) {
            issues += "تحذير: النطاق يستخدم ترميز Punycode (xn--) الذي قد يُستخدم للانتحال."
        }
        if (scheme == "https" && (host == "-" || !host.contains('.'))) {
            issues += "اسم النطاق غير مكتمل."
        }

        val queryPairs = (uri.rawQuery ?: "")
            .split('&')
            .filter { it.isNotBlank() }
        val trackingFound = mutableListOf<String>()
        val cleanPairs = mutableListOf<String>()
        for (pair in queryPairs) {
            val key = pair.substringBefore('=').lowercase(Locale.ROOT)
            if (key in TRACKING_QUERY_KEYS) {
                trackingFound += key
            } else {
                cleanPairs += pair
            }
        }

        val cleanedUrl = if (scheme == "https" && issues.isEmpty() && host.contains('.')) {
            val base = uri.toASCIIString().substringBefore('?').substringBefore('#')
            if (cleanPairs.isEmpty()) base else "$base?${cleanPairs.joinToString("&")}"
        } else {
            null
        }

        return LinkInspectionReport(
            originalInput = trimmed,
            isSafe = issues.isEmpty(),
            protocol = scheme.uppercase(Locale.ROOT),
            host = host,
            hasUserInfoSpoof = hasUserInfo,
            hasLocalNetworkHost = isLocal,
            trackingParamsFound = trackingFound.distinct(),
            cleanedUrl = cleanedUrl,
            issues = issues
        )
    }
}
