package com.fishbowl.app;

import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class AppLanguageTest {

    @Test
    public void anEnglishPhoneOffersOnlyEnglish() {
        Assert.assertEquals(Arrays.asList("en-IN", "en-US"),
                AppLanguage.english(Arrays.asList("en-IN", "ml-IN")));
        Assert.assertEquals(Arrays.asList("en-US", "en-GB"),
                AppLanguage.english(Arrays.asList("en-US", "hi-IN", "en-GB")));
    }

    @Test
    public void anotherFirstLanguageIsKept() {
        Assert.assertNull(AppLanguage.english(Arrays.asList("ml-IN", "en-IN")));
        Assert.assertNull(AppLanguage.english(Collections.<String>emptyList()));
    }
}
