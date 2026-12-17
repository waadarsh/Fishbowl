package com.fishbowl.app;

import org.junit.Assert;
import org.junit.Test;

public class WebFolderPickerTest {

    @Test
    public void theScriptIsCalledWithPocketfinsFolders() {
        Assert.assertEquals("(function(f){})([[\"Movies\",\"/m/Movies\"],[\"TV\",\"/m/TV\"],[\"Music\",\"/m/Music\"]]);",
                WebFolderPicker.call("(function(f){})\n", "/m"));
    }
}
