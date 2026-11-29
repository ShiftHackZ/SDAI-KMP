package com.shifthackz.aisdv1.presentation.home

import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.common.appbuild.BuildInfoProvider
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.navigation.AppRoute
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.entity.Settings
import com.shifthackz.aisdv1.presentation.components.widget.connectivity.ConnectivityState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Covers adaptive Android home navigation and provider-dependent drawer permissions.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w820dp-h1100dp")
class HomeNavigationScaffoldTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<HomeNavigationAction>()
    private val routeBody = "Current route body"

    @Test
    fun `given Android home in a compact viewport, the upscaler tab is tapped, expected bottom navigation selection and matching action`() {
        // Given
        render(AppRoute.Home, width = 460.dp)
        val upscale = persistentTab("upscaler_title")
        val body = compose.onNodeWithText(routeBody)

        // When
        upscale.performClick()

        // Then
        assertTrue(upscale.getUnclippedBoundsInRoot().top > body.getUnclippedBoundsInRoot().top)
        persistentTab("home_tab_txt_to_img").assertIsSelected()
        compose.runOnIdle { assertEquals(listOf(HomeNavigationAction.Upscaler), events) }
    }

    @Test
    fun `given Android home has enough width for a navigation rail, Gallery is tapped, expected left rail and gallery action`() {
        // Given
        render(AppRoute.Settings, width = 760.dp)
        val gallery = persistentTab("home_tab_gallery")
        val body = compose.onNodeWithText(routeBody)

        // When
        gallery.performClick()

        // Then
        assertTrue(gallery.getUnclippedBoundsInRoot().left < body.getUnclippedBoundsInRoot().left)
        persistentTab("home_tab_settings").assertIsSelected()
        compose.runOnIdle { assertEquals(listOf(HomeNavigationAction.Gallery), events) }
    }

    @Test
    fun `given a secondary setup route is displayed, the shell renders it, expected no persistent bottom tabs`() {
        // Given
        val route = AppRoute.Setup(isUpscaler = true)

        // When
        render(route, width = 460.dp)

        // Then
        compose.onNodeWithText(routeBody).assertIsDisplayed()
        persistentTab("home_tab_settings").assertDoesNotExist()
        persistentTab("home_tab_txt_to_img").assertDoesNotExist()
    }

    @Test
    fun `given the SwarmUI provider and developer mode are enabled, drawer actions selected, expected WebUI and developer destinations`() {
        // Given
        render(
            route = AppRoute.GalleryDetail(42),
            settings = Settings(source = ServerSource.SWARM_UI, developerMode = true),
            drawer = DrawerValue.Open,
        )

        // When
        compose.onNodeWithText(Localization.string("drawer_web_ui"), substring = true)
            .performClick()
        compose.onNodeWithText(Localization.string("title_debug_menu")).performClick()

        // Then
        compose.onNodeWithText(Localization.string("title_gallery")).assertIsSelected()
        compose.runOnIdle {
            assertEquals(listOf(HomeNavigationAction.WebUi, HomeNavigationAction.Debug), events)
        }
    }

    @Test
    fun `given a hosted provider without developer mode, the drawer is opened on configuration, expected unrelated routes hidden and generation configuration selected`() {
        // Given
        val settings = Settings(source = ServerSource.HUGGING_FACE, developerMode = false)

        // When
        render(AppRoute.Setup(), settings = settings, drawer = DrawerValue.Open)

        // Then
        compose.onNodeWithText(Localization.string("drawer_web_ui"), substring = true)
            .assertDoesNotExist()
        compose.onNodeWithText(Localization.string("title_debug_menu")).assertDoesNotExist()
        compose.onNodeWithText(Localization.string("settings_item_config")).assertIsSelected()
    }

    @Test
    fun `given model setup belongs to the independent upscaler, its drawer item is tapped, expected upscaler route selected and requested`() {
        // Given
        render(AppRoute.Setup(isUpscaler = true), drawer = DrawerValue.Open)
        val configuration = compose.onNodeWithText(Localization.string("upscaler_configuration"))

        // When
        configuration.performClick()

        // Then
        configuration.assertIsSelected()
        compose.runOnIdle {
            assertEquals(
                listOf(HomeNavigationAction.UpscalerConfiguration),
                events
            )
        }
    }

    /**
     * Finds the persistent destination by its label while the retained drawer is off-screen.
     *
     * @param labelKey Localized home tab label.
     * @author Dmitriy Moroz
     */
    private fun persistentTab(labelKey: String) =
        compose.onNode(
            hasText(Localization.string(labelKey)) and
                    SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick)
        )

    /**
     * Supplies the production scaffold with a route body and a simulated window width.
     *
     * @param route Active application route that determines which shell controls are visible.
     * @param width Available Android window width in dp.
     * @param settings Provider and developer preferences consumed by the drawer.
     * @param drawer Whether the drawer is initially open.
     * @author Dmitriy Moroz
     */
    private fun render(
        route: AppRoute,
        width: Dp = 460.dp,
        settings: Settings = Settings(),
        drawer: DrawerValue = DrawerValue.Closed,
    ) {
        compose.setContent {
            MaterialTheme {
                AppScaffoldContent(
                    currentRoute = route,
                    settings = settings,
                    buildInfoProvider = BuildInfoProvider.stub,
                    connectivityContent = { content -> content(ConnectivityState.Connected()) },
                    processAction = { events.add(it) },
                    modifier = Modifier.width(width),
                    drawerState = rememberDrawerState(drawer),
                ) {
                    Text(routeBody)
                }
            }
        }
    }
}
