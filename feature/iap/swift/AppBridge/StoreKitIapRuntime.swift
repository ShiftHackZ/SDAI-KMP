import Foundation
import StoreKit

#if canImport(AiSdIap)
  @preconcurrency import AiSdIap

  // Kotlin exports shorter Swift names when the IAP module is linked independently.
  typealias DomainIapProduct = IapProduct
  typealias DomainIapPurchaseResult = IapPurchaseResult
  typealias DomainIapTransaction = IapTransaction
#else
  @preconcurrency import AiSdPresentation
#endif

/// Owns store payments independently of Compose screen and coroutine lifetimes.
@MainActor
final class StoreKitIapRuntime: NSObject, @preconcurrency IosIapRuntime {
  private var products: [String: Product] = [:]
  private var allowedProductIds: Set<String> = []
  private var onTransaction: ((DomainIapTransaction) -> Void)?
  private var updatesTask: Task<Void, Never>?
  private var recoveryTask: Task<Void, Never>?
  private var finishingTasks: [UInt64: Task<Void, Never>] = [:]
  private var completedTransactions: Set<UInt64> = []
  private var isPurchasing = false

  deinit {
    updatesTask?.cancel()
    recoveryTask?.cancel()
  }

  func start(productIds: [String], onTransaction: @escaping (DomainIapTransaction) -> Void) {
    guard updatesTask == nil else { return }
    allowedProductIds = Set(productIds)
    self.onTransaction = onTransaction
    updatesTask = Task { [weak self] in
      for await result in StoreKit.Transaction.updates {
        guard !Task.isCancelled else { return }
        await self?.settle(result)
      }
    }
    recoveryTask = Task { [weak self] in
      for await result in StoreKit.Transaction.unfinished {
        guard !Task.isCancelled else { return }
        await self?.settle(result)
      }
    }
  }

  func loadProducts(
    productIds: [String], completion: @escaping ([DomainIapProduct]?, String?) -> Void
  ) {
    Task {
      do {
        let requested = productIds.filter { allowedProductIds.contains($0) }
        let available = try await Product.products(for: requested).filter { $0.type == .consumable }
        for product in available { products[product.id] = product }
        completion(
          available.map {
            DomainIapProduct(
              productId: $0.id, title: $0.displayName, description: $0.description,
              formattedPrice: $0.displayPrice)
          }, nil)
      } catch {
        completion(nil, error.localizedDescription)
      }
    }
  }

  func purchase(
    productId: String, completion: @escaping (DomainIapPurchaseResult?, String?) -> Void
  ) {
    guard allowedProductIds.contains(productId), !isPurchasing else {
      completion(nil, "This purchase is unavailable or another purchase is in progress.")
      return
    }
    isPurchasing = true
    // This task retains an accepted payment until settlement, even when its screen disappears.
    Task {
      defer { isPurchasing = false }
      do {
        let product: Product
        if let cached = products[productId] {
          product = cached
        } else {
          let available = try await Product.products(for: [productId])
          guard let loaded = available.first(where: { $0.id == productId }) else {
            throw StoreKitIapError.productUnavailable
          }
          product = loaded
        }
        guard product.type == .consumable else { throw StoreKitIapError.productUnavailable }
        switch try await product.purchase() {
        case .success(let verification):
          guard case .verified(let purchased) = verification, purchased.productID == productId
          else {
            throw StoreKitIapError.unverifiedTransaction
          }
          guard let transaction = await settle(verification), transaction.productID == productId
          else {
            throw StoreKitIapError.unverifiedTransaction
          }
          completion(
            DomainIapPurchaseResult(
              status: .completed, productId: productId, transactionId: String(transaction.id)), nil)
        case .pending:
          completion(
            DomainIapPurchaseResult(status: .pending, productId: productId, transactionId: ""), nil)
        case .userCancelled:
          completion(
            DomainIapPurchaseResult(status: .cancelled, productId: productId, transactionId: ""),
            nil)
        @unknown default:
          completion(nil, "Unknown store purchase result.")
        }
      } catch {
        completion(nil, error.localizedDescription)
      }
    }
  }

  /// Direct results, observer updates and recovery share one idempotent finishing operation.
  @discardableResult
  private func settle(
    _ verification: VerificationResult<StoreKit.Transaction>
  ) async -> StoreKit.Transaction? {
    guard case .verified(let transaction) = verification,
      allowedProductIds.contains(transaction.productID),
      transaction.productType == .consumable,
      transaction.revocationDate == nil
    else { return nil }
    if completedTransactions.contains(transaction.id) { return transaction }
    let finishing: Task<Void, Never>
    if let existing = finishingTasks[transaction.id] {
      finishing = existing
    } else {
      finishing = Task { await transaction.finish() }
      finishingTasks[transaction.id] = finishing
    }
    await finishing.value
    finishingTasks.removeValue(forKey: transaction.id)
    if completedTransactions.insert(transaction.id).inserted {
      onTransaction?(
        DomainIapTransaction(
          productId: transaction.productID, transactionId: String(transaction.id)))
    }
    return transaction
  }
}

private enum StoreKitIapError: LocalizedError {
  case productUnavailable
  case unverifiedTransaction

  var errorDescription: String? {
    switch self {
    case .productUnavailable: return "This support product is unavailable."
    case .unverifiedTransaction: return "The store could not verify this payment."
    }
  }
}
