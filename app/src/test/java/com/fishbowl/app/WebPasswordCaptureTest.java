package com.fishbowl.app;

import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class WebPasswordCaptureTest {

    private static JellyfinAccountManager.JellyfinUser user(String name, String password) throws Exception {
        byte[] salt = {1, 2, 3, 4};
        byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512")
                .generateSecret(new PBEKeySpec(password.toCharArray(), salt, 1000, 256)).getEncoded();
        StringBuilder hex = new StringBuilder();
        for (byte b : hash) hex.append(String.format("%02x", b & 0xff));
        return new JellyfinAccountManager.JellyfinUser(name, name, true,
                "$PBKDF2-SHA512$iterations=1000$01020304$" + hex, null, false, "", "", 0);
    }

    @Test
    public void onlyAPasswordJellyfinAcceptedIsKept() throws Exception {
        List<JellyfinAccountManager.JellyfinUser> users = Collections.singletonList(user("Asha", "right one "));
        Assert.assertEquals("Asha", WebPasswordCapture.owner(users, "asha", "right one "));
        Assert.assertNull(WebPasswordCapture.owner(users, "Asha", "wrong one"));
        Assert.assertNull(WebPasswordCapture.owner(users, "Asha", "right one"));
        Assert.assertNull(WebPasswordCapture.owner(users, "Ravi", "right one "));
    }

    @Test
    public void aRequestWithoutANameIsMatchedOnlyWhenOneAccountFits() throws Exception {
        Assert.assertEquals("Ravi", WebPasswordCapture.owner(
                Arrays.asList(user("Asha", "aaa"), user("Ravi", "bbb")), "", "bbb"));
        Assert.assertNull(WebPasswordCapture.owner(
                Arrays.asList(user("Asha", "same"), user("Ravi", "same")), null, "same"));
    }
}
