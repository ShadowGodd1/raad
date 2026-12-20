package com.adnan.akos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose instrumentation tests for the shared Raad design-system components.
 *
 * These tests host their own content through [createComposeRule] instead of launching MainActivity,
 * so they need no onboarding state, passcode, encrypted database, permissions or notifications.
 */
@RunWith(AndroidJUnit4::class)
class ComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** Minimal themed, inset-safe container shared by the component tests. */
    @Composable
    private fun TestSurface(content: @Composable ColumnScope.() -> Unit) {
        AkTheme(theme = "light", accent = "orange") {
            Column(
                modifier = Modifier.fillMaxSize().statusBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }

    @Test
    fun akButton_variants_invokeCallback_andExposeButtonRole() {
        val clicks = mutableListOf<String>()
        composeRule.setContent {
            TestSurface {
                AkButton(text = "Primary", onClick = { clicks += "primary" })
                AkButton(text = "Secondary", onClick = { clicks += "secondary" }, variant = "secondary")
                AkButton(text = "Delete", onClick = { clicks += "destructive" }, variant = "destructive")
                AkButton(text = "Disabled", onClick = { clicks += "disabled" }, enabled = false)
            }
        }

        val primary = composeRule.onNodeWithText("Primary")
        primary.assertIsDisplayed()
            .assertIsEnabled()
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        primary.performClick()

        composeRule.onNodeWithText("Secondary").assertIsDisplayed().assertHasClickAction().performClick()
        composeRule.onNodeWithText("Delete").assertIsDisplayed().assertHasClickAction().performClick()

        // A disabled button is marked disabled and ignores injected touches.
        val disabled = composeRule.onNodeWithText("Disabled")
        disabled.assertIsDisplayed().assertIsNotEnabled()
        disabled.performTouchInput { click() }

        composeRule.runOnIdle {
            assertEquals(listOf("primary", "secondary", "destructive"), clicks)
        }
    }

    @Test
    fun akTextField_typedInput_updatesHoistedValue() {
        var latest = ""
        composeRule.setContent {
            TestSurface {
                var value by remember { mutableStateOf("") }
                AkTextField(
                    value = value,
                    onValueChange = {
                        value = it
                        latest = it
                    },
                    label = "Task title",
                    placeholder = "What needs doing?",
                    modifier = Modifier.testTag("taskTitle"),
                )
                Text(text = value, modifier = Modifier.testTag("echo"))
            }
        }

        composeRule.onNodeWithTag("taskTitle")
            .assertIsDisplayed()
            .assert(hasSetTextAction())
            .performTextInput("Read Surah Al-Kahf")

        composeRule.onNodeWithTag("taskTitle").assertTextContains("Read Surah Al-Kahf")
        composeRule.onNodeWithTag("echo").assertTextEquals("Read Surah Al-Kahf")
        composeRule.runOnIdle { assertEquals("Read Surah Al-Kahf", latest) }
    }

    @Test
    fun akChip_reflectsSelectedState_andTogglesOnClick() {
        val clicks = mutableListOf<Boolean>()
        composeRule.setContent {
            TestSurface {
                var selected by remember { mutableStateOf(false) }
                AkChip(
                    text = "Deep work",
                    selected = selected,
                    onClick = {
                        selected = !selected
                        clicks += selected
                    },
                )
            }
        }

        val chip = composeRule.onNodeWithText("Deep work")
        chip.assertIsDisplayed()
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertIsNotSelected()

        chip.performClick()
        chip.assertIsSelected()

        chip.performClick()
        chip.assertIsNotSelected()

        composeRule.runOnIdle { assertEquals(listOf(true, false), clicks) }
    }

    @Test
    fun akSwitchRow_click_reportsOppositeCheckedValue() {
        val changes = mutableListOf<Boolean>()
        composeRule.setContent {
            TestSurface {
                var checked by remember { mutableStateOf(false) }
                AkSwitchRow("Haptics", "Gentle feedback on key actions", checked) { value ->
                    checked = value
                    changes += value
                }
            }
        }

        composeRule.onNode(isToggleable()).assertIsOff()
        val row = composeRule.onNodeWithText("Haptics")
        row.assertIsDisplayed()
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))

        row.performClick()
        composeRule.onNode(isToggleable()).assertIsOn()

        row.performClick()
        composeRule.onNode(isToggleable()).assertIsOff()

        composeRule.runOnIdle { assertEquals(listOf(true, false), changes) }
    }

    @Test
    fun undoBar_showsMessage_invokesUndo_andDisappearsWhenCleared() {
        var undoCount = 0
        var message by mutableStateOf<String?>("Task moved to trash")
        composeRule.setContent {
            TestSurface {
                UndoBar(message = message, onUndo = { undoCount++ })
                Text(text = "Content below", modifier = Modifier.testTag("below"))
            }
        }

        composeRule.onNodeWithText("Task moved to trash").assertIsDisplayed()
        composeRule.onNodeWithText("Content below").assertIsDisplayed()
        composeRule.onNodeWithText("Undo")
            .assertIsDisplayed()
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        composeRule.runOnIdle { assertEquals(1, undoCount) }

        composeRule.runOnIdle { message = null }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Undo").assertDoesNotExist()
        composeRule.onNodeWithText("Task moved to trash").assertDoesNotExist()
        composeRule.onNodeWithText("Content below").assertIsDisplayed()
    }

    @Test
    fun akTheme_providesPaletteToLocalAk_andRendersContent_forEveryAccentAndMode() {
        var theme by mutableStateOf("light")
        var accent by mutableStateOf(ACCENTS.first().key)
        var observedAccent: Color? = null
        var observedBackground: Color? = null
        var observedPrimary: Color? = null
        var observedIsDark = false
        composeRule.setContent {
            AkTheme(theme = theme, accent = accent, reducedMotion = true) {
                observedAccent = LocalAk.current.colors.accent
                observedBackground = LocalAk.current.colors.bg
                observedIsDark = LocalAk.current.isDark
                observedPrimary = MaterialTheme.colorScheme.primary
                Column(
                    modifier = Modifier.fillMaxSize().statusBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(text = "Palette preview", modifier = Modifier.testTag("palette"))
                    AkCard { Text("Card body") }
                    AkButton(text = "Continue", onClick = {})
                }
            }
        }

        val accents = ACCENTS.map { it.key }
        assertTrue("At least one accent must be defined", accents.isNotEmpty())

        for (mode in listOf("light", "dark")) {
            for (key in accents) {
                composeRule.runOnIdle {
                    theme = mode
                    accent = key
                }
                composeRule.waitForIdle()

                val expected = paletteFor(
                    isDark = mode == "dark",
                    accentKey = key,
                    reduceMotion = true,
                    highContrast = false,
                    compact = false,
                )
                composeRule.runOnIdle {
                    assertTrue("$mode/$key should report isDark", observedIsDark == (mode == "dark"))
                    assertEquals("$mode/$key LocalAk accent", expected.colors.accent, observedAccent)
                    assertEquals("$mode/$key LocalAk background", expected.colors.bg, observedBackground)
                    assertEquals("$mode/$key MaterialTheme primary", expected.colors.accent, observedPrimary)
                }
                composeRule.onNodeWithTag("palette").assertIsDisplayed()
                composeRule.onNodeWithText("Card body").assertIsDisplayed()
                composeRule.onNodeWithText("Continue").assertIsDisplayed().assertHasClickAction()
            }
        }
        assertEquals("Accent keys must be unique", accents.size, accents.toSet().size)
    }
}
