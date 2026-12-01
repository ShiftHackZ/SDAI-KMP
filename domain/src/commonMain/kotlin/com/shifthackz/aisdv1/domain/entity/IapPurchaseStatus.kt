package com.shifthackz.aisdv1.domain.entity

/**
 * Distinguishes completed payments from cancellation, deferred approval and unsupported platforms.
 *
 * @author Dmitriy Moroz
 */
enum class IapPurchaseStatus { COMPLETED, CANCELLED, PENDING, UNSUPPORTED }
