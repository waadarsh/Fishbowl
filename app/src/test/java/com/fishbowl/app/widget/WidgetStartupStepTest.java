package com.fishbowl.app.widget;

import static org.junit.Assert.assertEquals;

import com.fishbowl.app.JellyfinController.StartupStage;

import org.junit.Test;

public class WidgetStartupStepTest {

    private static String step(StartupStage stage) {
        return FishbowlWidgetProvider.startupStep(stage, null, 0);
    }

    @Test
    public void namesEachStep() {
        assertEquals("Launching the server", step(StartupStage.LAUNCHING_SERVER));
        assertEquals("Waiting for port 8096", step(StartupStage.WAITING_FOR_SERVER));
        assertEquals("Checking the database", step(StartupStage.CHECKING_READINESS));
        assertEquals("Jellyfin on this phone", step(StartupStage.NONE));
    }

    @Test
    public void showsRuntimeProgressWhenThereIsAMessage() {
        assertEquals("Starting runtime environment", step(StartupStage.STARTING_RUNTIME));
        assertEquals("Unpacking (40%)",
                FishbowlWidgetProvider.startupStep(StartupStage.STARTING_RUNTIME, "Unpacking", 40));
    }
}
