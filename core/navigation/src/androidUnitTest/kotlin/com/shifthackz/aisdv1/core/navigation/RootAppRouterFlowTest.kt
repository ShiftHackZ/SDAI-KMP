package com.shifthackz.aisdv1.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies how startup and secondary destinations affect the application's retained navigation history.
 *
 * @author Dmitriy Moroz
 */
class RootAppRouterFlowTest {

    @Test
    fun `given first launch with backup welcome, initial restore opens and Back is pressed, expected restore to stay active`() {
        // Given
        val router = RootAppRouter(AppRoute.BackupWelcome)

        // When
        router.navigateToInitialRestore()
        router.navigateBack()

        // Then
        val restore = AppRoute.Backup(LaunchSource.SPLASH)
        assertEquals(restore, router.route.value)
        assertEquals(restore, router.backStack.value.single().route)
        assertFalse(router.canNavigateBack.value)
    }

    @Test
    fun `given startup requires provider configuration, splash opens setup and setup completes, expected loading to replace setup`() {
        // Given
        val router = RootAppRouter()
        val splashEntry = router.backStack.value.single()

        // When
        router.navigateToServerSetupFromSplash()
        val setupEntry = router.backStack.value.single()
        router.navigateToPostSetupConfigLoader()
        router.navigateBack()

        // Then
        val loadingEntry = router.backStack.value.single()
        assertEquals(AppRoute.Setup(LaunchSource.SPLASH), setupEntry.route)
        assertEquals(AppRoute.ConfigurationLoader, loadingEntry.route)
        assertNotEquals(splashEntry.id, setupEntry.id)
        assertNotEquals(setupEntry.id, loadingEntry.id)
        assertFalse(router.canNavigateBack.value)
    }

    @Test
    fun `given settings is open, provider setup and onboarding are opened in sequence, expected Back to restore settings and its entry`() {
        // Given
        val router = RootAppRouter(AppRoute.Settings)
        val settingsEntry = router.backStack.value.single()

        // When
        router.navigateToServerSetup(LaunchSource.SETTINGS)
        val setup = router.route.value
        router.navigateBack()
        router.navigateToOnBoarding(LaunchSource.SETTINGS)
        val onboarding = router.route.value
        router.navigateBack()

        // Then
        assertEquals(AppRoute.Setup(LaunchSource.SETTINGS), setup)
        assertEquals(AppRoute.OnBoarding(LaunchSource.SETTINGS), onboarding)
        assertEquals(settingsEntry, router.backStack.value.single())
        assertEquals(AppRoute.Settings, router.route.value)
        assertTrue(router.canNavigateBack.value)
    }

    @Test
    fun `given settings is open, FAQ and donation are visited, expected each destination to return to the same settings entry`() {
        // Given
        val router = RootAppRouter(AppRoute.Settings)
        val settingsEntry = router.backStack.value.single()

        // When
        router.navigateToFaq()
        val faqStack = router.backStack.value
        router.navigateBack()
        router.navigateToDonate()
        val donationStack = router.backStack.value
        router.navigateBack()

        // Then
        assertEquals(listOf(AppRoute.Settings, AppRoute.Faq), faqStack.map { it.route })
        assertEquals(listOf(AppRoute.Settings, AppRoute.Donate), donationStack.map { it.route })
        assertEquals(settingsEntry, router.backStack.value.single())
    }

    @Test
    fun `given the drawer is open, history is selected, expected the drawer to close and Back to restore generation`() {
        // Given
        val router = RootAppRouter(AppRoute.TextToImage)
        val generationEntry = router.backStack.value.single()
        router.openDrawer()

        // When
        router.navigateToHistory()
        val historyStack = router.backStack.value
        val isDrawerOpenAfterSelection = router.drawerOpen.value
        router.navigateBack()

        // Then
        assertEquals(listOf(AppRoute.TextToImage, AppRoute.History), historyStack.map { it.route })
        assertFalse(isDrawerOpenAfterSelection)
        assertEquals(generationEntry, router.backStack.value.single())
    }

    @Test
    fun `given gallery details may open inpaint, inpaint is visited and dismissed, expected the original details entry to be restored`() {
        // Given
        val router = RootAppRouter(AppRoute.Gallery)
        router.navigateToGalleryDetails(42L)
        val detailEntry = router.backStack.value.last()

        // When
        router.navigateToImageInPaint()
        val inpaintStack = router.backStack.value
        router.navigateBack()

        // Then
        assertEquals(AppRoute.ImageInPaint, inpaintStack.last().route)
        assertEquals(detailEntry, router.backStack.value.last())
        assertEquals(AppRoute.GalleryDetail(42L), router.route.value)
    }

    @Test
    fun `given onboarding leads into first launch recovery, the user continues to setup then completes loading, expected only the generation route retained`() {
        // Given
        val router = RootAppRouter()

        // When
        router.navigateToOnBoardingFromSplash()
        val onboarding = router.backStack.value.single().route
        router.navigateToBackupWelcome()
        val welcome = router.backStack.value.single().route
        router.navigateToInitialConfiguration()
        val setup = router.backStack.value.single().route
        router.navigateToPostSetupConfigLoader()
        router.navigateToHomeScreen()

        // Then
        assertEquals(AppRoute.OnBoarding(LaunchSource.SPLASH), onboarding)
        assertEquals(AppRoute.BackupWelcome, welcome)
        assertEquals(AppRoute.Setup(LaunchSource.SPLASH), setup)
        assertEquals(AppRoute.TextToImage, router.backStack.value.single().route)
        assertFalse(router.canNavigateBack.value)
    }

    @Test
    fun `given startup finds a pending backup, the restore route is reopened, expected Back to return to Settings instead of splash`() {
        // Given
        val router = RootAppRouter()

        // When
        router.navigateToBackupRestore()
        val restoredStack = router.backStack.value.map(NavigationEntry::route)
        router.navigateBack()

        // Then
        assertEquals(
            listOf(AppRoute.Settings, AppRoute.Backup(LaunchSource.SETTINGS)),
            restoredStack
        )
        assertEquals(AppRoute.Settings, router.backStack.value.single().route)
    }

    @Test
    fun `given Settings has backup and upscaler setup options, each route is opened and dismissed, expected the settings entry retained and setup mode captured`() {
        // Given
        val router = RootAppRouter(AppRoute.Settings)
        val settings = router.backStack.value.single()

        // When
        router.navigateToBackup()
        val backup = router.route.value
        router.navigateBack()
        router.navigateToUpscalerSetup()
        val upscalerSetup = router.route.value
        router.navigateBack()

        // Then
        assertEquals(AppRoute.Backup(LaunchSource.SETTINGS), backup)
        assertEquals(AppRoute.Setup(LaunchSource.SETTINGS, isUpscaler = true), upscalerSetup)
        assertEquals(settings, router.backStack.value.single())
    }

    @Test
    fun `given Settings opens standalone usage screens, storage and network are visited in turn, expected each destination returns to Settings`() {
        // Given
        val router = RootAppRouter(AppRoute.Settings)
        val settings = router.backStack.value.single()

        // When
        router.navigateToStorageUsage()
        val storage = router.route.value
        router.navigateBack()
        router.navigateToNetworkUsage()
        val network = router.route.value
        router.navigateBack()

        // Then
        assertEquals(AppRoute.StorageUsage, storage)
        assertEquals(AppRoute.NetworkUsage, network)
        assertEquals(settings, router.backStack.value.single())
    }

    @Test
    fun `given Settings opens Civitai, upload history is visited and Back is pressed, expected account screen restored with its original entry`() {
        // Given
        val router = RootAppRouter(AppRoute.Settings)
        router.navigateToCivitai()
        val account = router.backStack.value.last()

        // When
        router.navigateToCivitaiHistory()
        val history = router.route.value
        router.navigateBack()

        // Then
        assertEquals(AppRoute.Civitai, account.route)
        assertEquals(AppRoute.CivitaiHistory, history)
        assertEquals(account, router.backStack.value.last())
    }

    @Test
    fun `given a gallery detail was selected, its report is opened and dismissed, expected the selected item ID and retained details`() {
        // Given
        val router = RootAppRouter(AppRoute.Gallery)
        router.navigateToGalleryDetails(42L)
        val detail = router.backStack.value.last()

        // When
        router.navigateToReportImage(42L)
        val report = router.route.value
        router.navigateBack()

        // Then
        assertEquals(AppRoute.Report(42L), report)
        assertEquals(detail, router.backStack.value.last())
    }

    @Test
    fun `given Settings opens the blog, an article is opened then dismissed, expected return to the same blog-list entry`() {
        // Given
        val router = RootAppRouter(AppRoute.Settings)
        router.navigateToBlog()
        val blog = router.backStack.value.last()

        // When
        router.navigateToBlogDetail("installation")
        val article = router.route.value
        router.navigateBack()

        // Then
        assertEquals(AppRoute.Blog, blog.route)
        assertEquals(AppRoute.BlogDetail("installation"), article)
        assertEquals(blog, router.backStack.value.last())
    }

    @Test
    fun `given the drawer is already covering generation, it opens twice and then selects Web UI, expected one retained cover snapshot`() {
        // Given
        val router = RootAppRouter(AppRoute.TextToImage)
        val captured = mutableListOf<NavigationEntry>()
        val generation = router.backStack.value.single()
        val detach = router.observeBeforeCover { captured += it }

        // When
        router.openDrawer()
        router.openDrawer()
        router.navigateToWebUi()
        router.navigateToWebUi()
        val webStack = router.backStack.value.toList()
        detach()
        router.navigateBack()
        router.navigateToDebugMenu()
        router.navigateToLogger()

        // Then
        assertEquals(listOf(generation), captured)
        assertEquals(
            listOf(AppRoute.TextToImage, AppRoute.WebUi),
            webStack.map(NavigationEntry::route)
        )
        assertEquals(
            listOf(AppRoute.TextToImage, AppRoute.Debug, AppRoute.Logger),
            router.backStack.value.map(NavigationEntry::route)
        )
        assertFalse(router.drawerOpen.value)
    }
}
