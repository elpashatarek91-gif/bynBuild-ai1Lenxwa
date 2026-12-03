package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.EmailTeal
import com.example.ui.theme.FacebookBlue
import com.example.ui.theme.InstagramPink
import com.example.ui.theme.LenxwaViolet
import com.example.ui.theme.SnapchatGold
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.XSlate
import com.example.ui.theme.YouTubeRed
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LinkCategory(val arabicLabel: String) {
    ALL("الكل"),
    MESSAGING("تليجرام وواتساب"),
    SOCIAL("منصات التواصل"),
    WEB_CONTACT("مواقع وبريد")
}

enum class LinkPlatform(
    val arabicName: String,
    val shortBadge: String,
    val category: LinkCategory,
    val inputLabel: String,
    val inputPlaceholder: String,
    val helperText: String,
    val supportsExtraParam: Boolean = false,
    val extraParamLabel: String = "",
    val extraParamPlaceholder: String = "",
    val accentColor: Color,
) {
    TELEGRAM_CHANNEL(
        arabicName = "قناة تليجرام",
        shortBadge = "تليجرام",
        category = LinkCategory.MESSAGING,
        inputLabel = "اسم مستخدم القناة (بدون @ أو رابط t.me)",
        inputPlaceholder = "lenxwa_news",
        helperText = "ينشئ رابطاً مباشراً للقناة بصيغة https://t.me/username",
        accentColor = TelegramBlue
    ),
    TELEGRAM_INVITE(
        arabicName = "دعوة تليجرام خاصة",
        shortBadge = "دعوة تليجرام",
        category = LinkCategory.MESSAGING,
        inputLabel = "كود الدعوة أو رابط الانضمام",
        inputPlaceholder = "+AbCdEfGhIjKlMnOp",
        helperText = "ينشئ رابط دعوة خاصة للقناة أو الجروب بصيغة https://t.me/+code",
        accentColor = TelegramBlue
    ),
    TELEGRAM_BOT(
        arabicName = "بوت تليجرام",
        shortBadge = "بوت تليجرام",
        category = LinkCategory.MESSAGING,
        inputLabel = "معرّف البوت (Username)",
        inputPlaceholder = "lenxwa_helper_bot",
        helperText = "يدعم إضافة كود تشغيل مبدئي (?start=) للبوت",
        supportsExtraParam = true,
        extraParamLabel = "كود البداية start (اختياري)",
        extraParamPlaceholder = "welcome_vip",
        accentColor = TelegramBlue
    ),
    WHATSAPP_GROUP(
        arabicName = "جروب واتساب",
        shortBadge = "جروب واتساب",
        category = LinkCategory.MESSAGING,
        inputLabel = "كود دعوة الجروب أو رابط chat.whatsapp.com",
        inputPlaceholder = "H7kLmN9pQrStUvWxYz1234",
        helperText = "ينشئ رابط دعوة موثّقاً لجروب واتساب عبر chat.whatsapp.com",
        accentColor = WhatsAppGreen
    ),
    WHATSAPP_DIRECT(
        arabicName = "محادثة واتساب",
        shortBadge = "واتساب مباشر",
        category = LinkCategory.MESSAGING,
        inputLabel = "رقم الهاتف مع رمز الدولة",
        inputPlaceholder = "201012345678",
        helperText = "ينشئ رابط محادثة فورية مع رسالة ترحيبية مشفّرة آلياً",
        supportsExtraParam = true,
        extraParamLabel = "رسالة تلقائية جاهزة (اختياري)",
        extraParamPlaceholder = "مرحباً، أود الاستفسار عن...",
        accentColor = WhatsAppGreen
    ),
    WHATSAPP_CHANNEL(
        arabicName = "قناة واتساب",
        shortBadge = "قناة واتساب",
        category = LinkCategory.MESSAGING,
        inputLabel = "معرّف قناة واتساب أو رابط القناة",
        inputPlaceholder = "0029VaXXXXXXXXXXXXXX",
        helperText = "ينشئ رابط اشتراك مباشر لقناة واتساب",
        accentColor = WhatsAppGreen
    ),
    INSTAGRAM(
        arabicName = "إنستجرام",
        shortBadge = "إنستجرام",
        category = LinkCategory.SOCIAL,
        inputLabel = "اسم المستخدم (Username)",
        inputPlaceholder = "lenxwa.app",
        helperText = "ينشئ رابط الحساب الرسمي على instagram.com",
        accentColor = InstagramPink
    ),
    TIKTOK(
        arabicName = "تيك توك",
        shortBadge = "تيك توك",
        category = LinkCategory.SOCIAL,
        inputLabel = "اسم المستخدم",
        inputPlaceholder = "lenxwa",
        helperText = "ينشئ رابط ملفك الشخصي بصيغة tiktok.com/@username",
        accentColor = TikTokCyan
    ),
    YOUTUBE(
        arabicName = "يوتيوب",
        shortBadge = "يوتيوب",
        category = LinkCategory.SOCIAL,
        inputLabel = "معرّف القناة (@handle) أو رابط الفيديو",
        inputPlaceholder = "LenxwaOfficial",
        helperText = "ينشئ رابط قناة يوتيوب أو يحقق أمان رابط فيديو يوتيوب",
        accentColor = YouTubeRed
    ),
    X_TWITTER(
        arabicName = "منصة X (تويتر)",
        shortBadge = "منصة X",
        category = LinkCategory.SOCIAL,
        inputLabel = "اسم المستخدم",
        inputPlaceholder = "lenxwa",
        helperText = "ينشئ رابط الحساب الرسمي عبر x.com",
        accentColor = XSlate
    ),
    FACEBOOK(
        arabicName = "فيسبوك",
        shortBadge = "فيسبوك",
        category = LinkCategory.SOCIAL,
        inputLabel = "اسم الصفحة أو الحساب",
        inputPlaceholder = "lenxwa.official",
        helperText = "ينشئ رابط صفحة أو حساب فيسبوك موثّق",
        accentColor = FacebookBlue
    ),
    SNAPCHAT(
        arabicName = "سناب شات",
        shortBadge = "سناب شات",
        category = LinkCategory.SOCIAL,
        inputLabel = "اسم المستخدم للإضافة",
        inputPlaceholder = "lenxwa.snap",
        helperText = "ينشئ رابط إضافة مباشرة على snapchat.com/add",
        accentColor = SnapchatGold
    ),
    CUSTOM_HTTPS(
        arabicName = "رابط مخصص (HTTPS)",
        shortBadge = "موقع ويب",
        category = LinkCategory.WEB_CONTACT,
        inputLabel = "عنوان الموقع الإلكتروني الآمن",
        inputPlaceholder = "https://lenxwa.example.com",
        helperText = "يدعم بروتوكول HTTPS الآمن فقط مع إمكانية إضافة وسوم UTM للتتبع",
        accentColor = LenxwaViolet
    ),
    EMAIL_MAILTO(
        arabicName = "بريد إلكتروني",
        shortBadge = "إيميل",
        category = LinkCategory.WEB_CONTACT,
        inputLabel = "عنوان البريد الإلكتروني",
        inputPlaceholder = "contact@lenxwa.com",
        helperText = "ينشئ رابط تواصل بريدي mailto: مع موضوع جاهز",
        supportsExtraParam = true,
        extraParamLabel = "موضوع الرسالة (اختياري)",
        extraParamPlaceholder = "استفسار جديد من Lenxwa",
        accentColor = EmailTeal
    );

    companion object {
        fun fromName(raw: String): LinkPlatform =
            entries.firstOrNull { it.name == raw } ?: CUSTOM_HTTPS
    }
}

@Keep
@IgnoreExtraProperties
data class SavedLink(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val platform: String = LinkPlatform.TELEGRAM_CHANNEL.name,
    val url: String = "",
    val handleOrTarget: String = "",
    val note: String = "",
    val pinned: Boolean = false,
    val clickCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val resolvedPlatform: LinkPlatform
        get() = LinkPlatform.fromName(platform)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
