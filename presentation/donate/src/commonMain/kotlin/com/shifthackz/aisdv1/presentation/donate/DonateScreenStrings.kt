package com.shifthackz.aisdv1.presentation.donate

/**
 * Localized donation-page explanation and toolbar labels.
 *
 * @param title Toolbar heading.
 * @param thanksTitle Heading above supporter acknowledgements.
 * @param bottomEnding Closing acknowledgement beneath the support section.
 * @param supportersTab Concise acknowledgements tab label.
 * @param supportersEmpty Message when no acknowledgements are available.
 * @param optionsTitle Heading above payment choices.
 * @param networkNotice Instruction to match the receiving network.
 * @param copyAddress Clipboard action label.
 * @param optionsError Payment fetch failure message.
 * @param optionsEmpty Empty catalog message.
 * @param cachedNotice Explanation that the saved catalog is displayed after a download failure.
 * @param loading Accessible announcement for the shimmer placeholder collection.
 * @param backContentDescription Accessible back-navigation label.
 * @author Dmitriy Moroz
 */
data class DonateScreenStrings(
    val title: String,
    val thanksTitle: String,
    val bottomEnding: String,
    val supportersTab: String,
    val supportersEmpty: String,
    val optionsTitle: String,
    val networkNotice: String,
    val copyAddress: String,
    val optionsError: String,
    val optionsEmpty: String,
    val cachedNotice: String,
    val loading: String,
    val backContentDescription: String,
)
