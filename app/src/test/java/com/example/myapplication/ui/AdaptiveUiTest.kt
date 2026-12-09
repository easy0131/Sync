package com.example.myapplication.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.example.myapplication.core.model.ChatPreview
import com.example.myapplication.core.model.MainTab
import com.example.myapplication.core.model.RelationshipStatus
import com.example.myapplication.ui.components.AdaptiveAppLayout
import com.example.myapplication.ui.components.BoundedContent
import com.example.myapplication.ui.screens.ChatScreen
import com.example.myapplication.ui.screens.LoginScreen
import com.example.myapplication.ui.screens.OnboardingScreen
import com.example.myapplication.ui.theme.MelodyBubbleTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.ResourcesMode
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
// State/semantics tests use Java shadows and no database, not native rendering or SQLite.
// Avoid preloading a native runtime DLL that Windows application control can reject.
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@ResourcesMode(ResourcesMode.Mode.BINARY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
class AdaptiveUiTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun resizingWindowSwitchesNavigationWithoutLosingContentState() {
        var size by mutableStateOf(DpSize(1000.dp, 800.dp))
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                MelodyBubbleTheme {
                    var tab by rememberSaveable { mutableStateOf(MainTab.HOME) }
                    AdaptiveAppLayout(tab, 3, true, { tab = it }) {
                        var count by rememberSaveable { mutableStateOf(0) }
                        Button(onClick = { count++ }) { Text("content $count") }
                    }
                }
            }
        }
        composeRule.onNodeWithTag("navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_navigation").assertDoesNotExist()
        composeRule.onNodeWithText("채팅").performClick()
        composeRule.onNodeWithText("content 0").performClick()
        composeRule.runOnIdle { size = DpSize(390.dp, 800.dp) }
        composeRule.onNodeWithTag("bottom_navigation").assertIsDisplayed()
        composeRule.onNodeWithTag("navigation_rail").assertDoesNotExist()
        composeRule.onNodeWithText("채팅").assertIsSelected()
        composeRule.onNodeWithText("content 1").assertIsDisplayed()
        composeRule.runOnIdle { size = DpSize(1000.dp, 800.dp) }
        composeRule.onNodeWithTag("navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithText("content 1").assertIsDisplayed()
    }

    @Test fun formWidthIsBoundedOnTabletAndFitsNarrowWindow() {
        var size by mutableStateOf(DpSize(1200.dp, 800.dp))
        var measuredWidth = 0f
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                val density = LocalDensity.current
                BoundedContent(maxWidth = 560.dp) { modifier ->
                    Box(modifier.onSizeChanged { measuredWidth = with(density) { it.width.toDp().value } })
                }
            }
        }
        composeRule.runOnIdle { assertEquals(560f, measuredWidth, 1f) }
        composeRule.runOnIdle { size = DpSize(320.dp, 600.dp) }
        composeRule.runOnIdle { assertEquals(320f, measuredWidth, 1f) }
    }

    @Test fun shortLandscapeWindowCanReachEveryNavigationTab() {
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(800.dp, 320.dp))) {
                MelodyBubbleTheme {
                    var selected by rememberSaveable { mutableStateOf(MainTab.HOME) }
                    AdaptiveAppLayout(selected, 0, true, { selected = it }) { Text("화면") }
                }
            }
        }
        composeRule.onNodeWithText(MainTab.MY.label).performScrollTo().performClick().assertIsSelected()
    }

    @Test fun chatDraftSurvivesScreenRestoration() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            MelodyBubbleTheme {
                ChatScreen(
                    chat = ChatPreview(
                        roomId = "room", peerHandle = "peer", peerAlias = "친구", peerColorHex = 0xFF8855FF,
                        lastMessage = "", relativeTime = "방금", unreadCount = 0, relationship = RelationshipStatus.MUTUAL,
                    ),
                    messages = emptyList(), currentTrack = null, onBack = {}, onSend = {},
                )
            }
        }
        composeRule.onNodeWithTag("chat_input").performTextInput("회전해도 남을 메시지")
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithTag("chat_input").assertTextEquals("회전해도 남을 메시지")
    }

    @Test fun loginRestoresEmailButDoesNotPutPasswordInSavedState() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            MelodyBubbleTheme {
                LoginScreen(
                    LoginUiState.Idle, EmailAvailabilityUiState.Idle,
                    onLogin = { _, _ -> }, onSignup = { _, _, _, _ -> },
                    onCheckEmail = {}, onEmailChanged = {}, onGoogleLogin = {},
                )
            }
        }
        composeRule.onNodeWithText("이메일로 로그인").performClick()
        composeRule.onNodeWithTag("login_email").performTextInput("listener@example.com")
        composeRule.onNodeWithTag("login_password").performTextInput("test-password")
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithTag("login_email").assertTextContains("listener@example.com")
        composeRule.onNodeWithTag("login_password").assertTextContains("")
    }

    @Test fun onboardingKeepsCurrentStepAfterScreenRestoration() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            MelodyBubbleTheme {
                OnboardingScreen(
                    MusicSearchUiState.Idle, GenreCatalogUiState(),
                    onRetryGenreCatalog = {}, onSearchMusic = {}, onClearMusicSearch = {},
                    onComplete = { _, _, _ -> },
                )
            }
        }
        composeRule.onNodeWithTag("onboarding_terms_checkbox").performClick()
        composeRule.onNodeWithText("계속").performClick()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("좋아하는 장르를 골라요").assertIsDisplayed()
    }
}
