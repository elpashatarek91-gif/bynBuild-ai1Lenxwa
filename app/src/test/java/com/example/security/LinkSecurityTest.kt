package com.example.security

import com.example.model.LinkPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkSecurityTest {

    @Test
    fun telegramChannel_buildsAndNormalizesHandle() {
        val res1 = LinkSecurity.buildAndValidateLink(LinkPlatform.TELEGRAM_CHANNEL, "@lenxwa_news")
        assertTrue(res1 is LinkBuildResult.Valid)
        assertEquals("https://t.me/lenxwa_news", (res1 as LinkBuildResult.Valid).url)

        val res2 = LinkSecurity.buildAndValidateLink(LinkPlatform.TELEGRAM_CHANNEL, "https://t.me/lenxwa_news/42")
        assertTrue(res2 is LinkBuildResult.Valid)
        assertEquals("https://t.me/lenxwa_news", (res2 as LinkBuildResult.Valid).url)
    }

    @Test
    fun whatsappGroupAndDirect_buildSecureLinks() {
        val group = LinkSecurity.buildAndValidateLink(
            LinkPlatform.WHATSAPP_GROUP,
            "https://chat.whatsapp.com/H7kLmN9pQrStUvWxYz1234"
        )
        assertTrue(group is LinkBuildResult.Valid)
        assertEquals("https://chat.whatsapp.com/H7kLmN9pQrStUvWxYz1234", (group as LinkBuildResult.Valid).url)

        val direct = LinkSecurity.buildAndValidateLink(
            LinkPlatform.WHATSAPP_DIRECT,
            "+20 101-234-5678",
            extraParam = "مرحبا بكم"
        )
        assertTrue(direct is LinkBuildResult.Valid)
        val directUrl = (direct as LinkBuildResult.Valid).url
        assertTrue(directUrl.startsWith("https://wa.me/201012345678?text="))
        assertFalse(directUrl.contains(" "))
    }

    @Test
    fun dangerousSpoofedAndObfuscatedUrls_areRejected() {
        val xss = LinkSecurity.buildAndValidateLink(LinkPlatform.CUSTOM_HTTPS, "javascript:alert(1)")
        assertTrue(xss is LinkBuildResult.Invalid)

        val http = LinkSecurity.buildAndValidateLink(LinkPlatform.CUSTOM_HTTPS, "http://example.com")
        assertTrue(http is LinkBuildResult.Invalid)

        val spoof = LinkSecurity.buildAndValidateLink(LinkPlatform.CUSTOM_HTTPS, "https://t.me@evil.com/login")
        assertTrue(spoof is LinkBuildResult.Invalid)

        val metadata = LinkSecurity.buildAndValidateLink(LinkPlatform.CUSTOM_HTTPS, "https://169.254.169.254/latest")
        assertTrue(metadata is LinkBuildResult.Invalid)

        val non443Port = LinkSecurity.buildAndValidateLink(LinkPlatform.CUSTOM_HTTPS, "https://example.com:8443/app")
        assertTrue(non443Port is LinkBuildResult.Invalid)

        val backslash = LinkSecurity.buildAndValidateLink(LinkPlatform.CUSTOM_HTTPS, "https://example.com\\evil.com")
        assertTrue(backslash is LinkBuildResult.Invalid)

        val traversal = LinkSecurity.buildAndValidateLink(LinkPlatform.CUSTOM_HTTPS, "https://example.com/a/../b")
        assertTrue(traversal is LinkBuildResult.Invalid)

        val punycode = LinkSecurity.buildAndValidateLink(LinkPlatform.CUSTOM_HTTPS, "https://xn--pple-43d.com")
        assertTrue(punycode is LinkBuildResult.Invalid)

        // BiDi RLO character stripped before validation
        val bidi = LinkSecurity.buildAndValidateLink(LinkPlatform.TELEGRAM_CHANNEL, "\u202Elenxwa_news")
        assertTrue(bidi is LinkBuildResult.Valid)
        assertEquals("https://t.me/lenxwa_news", (bidi as LinkBuildResult.Valid).url)

        assertFalse(LinkSecurity.isSafeToOpenExternally("javascript:alert(1)"))
        assertFalse(LinkSecurity.isSafeToOpenExternally("http://example.com"))
        assertFalse(LinkSecurity.isSafeToOpenExternally("https://example.com:22/ssh"))
        assertFalse(LinkSecurity.isSafeToOpenExternally("https://t.me/lenxwa\u202E"))
        assertTrue(LinkSecurity.isSafeToOpenExternally("https://t.me/lenxwa"))
        assertTrue(LinkSecurity.isSafeToOpenExternally("https://www.tiktok.com/@lenxwa"))
    }

    @Test
    fun youtubeBuilder_stripsTrackingSiAndBlocksUnsafeQueries() {
        val yt = LinkSecurity.buildAndValidateLink(
            LinkPlatform.YOUTUBE,
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=tracking123"
        )
        assertTrue(yt is LinkBuildResult.Valid)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", (yt as LinkBuildResult.Valid).url)
    }

    @Test
    fun urlInspector_detectsRisksAndCleansTrackingParams() {
        val dirty = LinkSecurity.inspectAnyUrl("https://example.com/page?id=5&utm_source=tg&fbclid=abc")
        assertTrue(dirty.isSafe)
        assertEquals(listOf("utm_source", "fbclid"), dirty.trackingParamsFound)
        assertEquals("https://example.com/page?id=5", dirty.cleanedUrl)

        val spoof = LinkSecurity.inspectAnyUrl("https://google.com@evil.example/phish")
        assertFalse(spoof.isSafe)
        assertTrue(spoof.hasUserInfoSpoof)
    }

    @Test
    fun autoGenerator_producesValidSafeLinksForEveryPlatformWithoutUserUrl() {
        val topics = listOf("", "متجر العطور الفاخرة", "قناة التقنية والأخبار", "My VIP Shop")
        for (platform in LinkPlatform.entries) {
            for (topic in topics) {
                val draft = LinkAutoGenerator.generateDraft(platform = platform, topicOrTitle = topic)
                val built = LinkSecurity.buildAndValidateLink(
                    platform = draft.platform,
                    rawInput = draft.rawTarget,
                    extraParam = draft.extraParam
                )
                assertTrue(
                    "Expected Valid link for $platform with topic='$topic', got $built",
                    built is LinkBuildResult.Valid
                )
                val url = (built as LinkBuildResult.Valid).url
                assertTrue(
                    "Expected externally safe URL for $platform: $url",
                    LinkSecurity.isSafeToOpenExternally(url)
                )
            }
        }
    }

    @Test
    fun autoGenerator_detectsPlatformsFromArabicDescriptions() {
        assertEquals(LinkPlatform.WHATSAPP_GROUP, LinkAutoGenerator.detectPlatform("جروب العائلة"))
        assertEquals(LinkPlatform.TELEGRAM_CHANNEL, LinkAutoGenerator.detectPlatform("قناة أخبار تليجرام"))
        assertEquals(LinkPlatform.TELEGRAM_BOT, LinkAutoGenerator.detectPlatform("بوت خدمة العملاء"))
        assertEquals(LinkPlatform.INSTAGRAM, LinkAutoGenerator.detectPlatform("حساب انستقرام متجري"))
        assertEquals(LinkPlatform.EMAIL_MAILTO, LinkAutoGenerator.detectPlatform("بريد التواصل الرسمي"))
    }
}
