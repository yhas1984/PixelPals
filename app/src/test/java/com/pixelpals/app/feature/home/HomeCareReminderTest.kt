package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeCareReminderTest {
    @Test fun unsupportedActionsAndStalePetsNeverFallBackToPetting() {
        for (id in listOf(null, "", "piru", "unknown")) assertNull(HomeCareReminder.parse(id, "PLAY"))
        for (action in listOf("CHECK_IN", "PET", "", "invalid")) assertNull(HomeCareReminder.parse("ginger", action))
    }

    @Test fun supportedRemindersPreserveTheirTargetAndAction() {
        for (pet in PetType.entries) for (action in CareSceneAction.entries) {
            val name = action.careAction?.name ?: continue
            assertEquals(HomeCareReminder(pet, action), HomeCareReminder.parse(pet.name.lowercase(), name))
        }
    }
}
