package com.shifthackz.aisdv1.domain.entity

/**
 * Payment operations understood by the app; future wire values remain unavailable rather than failing decoding.
 *
 * @param key Stable identifier used by the website catalog and persisted snapshot.
 * @author Dmitriy Moroz
 */
enum class DonationOptionKind(val key: String) {
    /**
     * Copies a receiving address for a named crypto network.
     *
     * @author Dmitriy Moroz
     */
    CRYPTO("crypto"),

    /**
     * Opens the published external payment destination.
     *
     * @author Dmitriy Moroz
     */
    LINK("link"),

    /**
     * Retains an unsupported payment choice without exposing an action for it.
     *
     * @author Dmitriy Moroz
     */
    UNKNOWN("unknown");

    companion object {
        /**
         * Resolves a wire or stored identifier, keeping unknown values safe for older clients.
         *
         * @param key Published payment discriminator.
         * @author Dmitriy Moroz
         */
        fun fromKey(key: String): DonationOptionKind =
            entries.firstOrNull { it.key == key } ?: UNKNOWN
    }
}
