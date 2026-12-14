package com.trezora.eventbooking;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

public class ModularityTest {

    @Test
    void verifiesModuleStructure() {
        ApplicationModules.of(EventbookingApplication.class).verify();
    }
}
