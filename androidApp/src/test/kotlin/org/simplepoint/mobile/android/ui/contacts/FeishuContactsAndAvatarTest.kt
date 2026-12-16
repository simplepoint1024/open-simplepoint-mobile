package org.simplepoint.mobile.android.ui.contacts

import org.junit.Assert.assertEquals
import org.junit.Test
import org.simplepoint.mobile.android.theme.formatAvatarMonogram

class FeishuContactsAndAvatarTest {

    @Test
    fun avatarMonogramFollowsFeishuDingTalkNameRules() {
        assertEquals("小明", formatAvatarMonogram("张小明"))
        assertEquals("李华", formatAvatarMonogram("李华"))
        assertEquals("明轩", formatAvatarMonogram("欧阳明轩"))
        assertEquals("AW", formatAvatarMonogram("Alice Wang"))
        assertEquals("AL", formatAvatarMonogram("alice"))
        assertEquals("?", formatAvatarMonogram("   "))
    }

    @Test
    fun alphabetBucketClassifiesLatinAndChineseNames() {
        assertEquals('A', resolveAlphabetBucket("Alice"))
        assertEquals('Z', resolveAlphabetBucket("zack"))
        assertEquals('Z', resolveAlphabetBucket("张小明"))
        assertEquals('L', resolveAlphabetBucket("李华"))
        assertEquals('W', resolveAlphabetBucket("王伟"))
        assertEquals('#', resolveAlphabetBucket("123"))
        assertEquals('#', resolveAlphabetBucket(""))
    }
}
