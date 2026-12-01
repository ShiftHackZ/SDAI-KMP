@preconcurrency import AiSdIap
import StoreKit
import StoreKitTest
import XCTest

/// Exercises the production runtime against Apple's isolated StoreKit test environment.
/// These deterministic unit tests do not establish App Store sandbox acceptance.
@MainActor
final class StoreKitIapRuntimeTests: XCTestCase {
  private var session: SKTestSession!
  private var runtime: StoreKitIapRuntime!
  private var events: [DomainIapTransaction] = []
  private let ids = ["sdai.tip.small", "sdai.tip.medium", "sdai.tip.large"]

  override func setUp() async throws {
    executionTimeAllowance = 180
    let url = try XCTUnwrap(
      Bundle(for: Self.self).url(forResource: "TipProducts", withExtension: "storekit"))
    session = try SKTestSession(contentsOf: url)
    try await clearSimulatedErrors()
    session.resetToDefaultState()
    session.clearTransactions()
    session.disableDialogs = true
    // Clearing the test server does not await StoreKit's receipt cache synchronization.
    // Drain that synchronization before starting another runtime or creating payments.
    for await _ in StoreKit.Transaction.unfinished {
      XCTFail("StoreKit still contains a transaction after clearing the test session")
    }
    events = []
    runtime = StoreKitIapRuntime()
  }

  override func tearDown() async throws {
    runtime = nil
    try await clearSimulatedErrors()
    session.clearTransactions()
    session.resetToDefaultState()
    session = nil
  }

  func
    test_given_tip_discovery_store_returns_mixed_types_expected_allowed_consumables_and_localized_metadata()
    async
  {
    // Given
    start(ids + ["other.nonconsumable"])
    // When
    let (products, error) = await load(ids + ["other.nonconsumable", "other.consumable"])
    // Then
    XCTAssertNil(error)
    XCTAssertEqual(Set(products?.map(\.productId) ?? []), Set(ids))
    XCTAssertTrue(
      products?.allSatisfy {
        !$0.title.isEmpty && !$0.description_.isEmpty && !$0.formattedPrice.isEmpty
      } == true)
  }

  func test_given_tip_discovery_no_allowed_products_expected_empty_success() async {
    // Given
    start([])
    // When
    let (products, error) = await load(ids)
    // Then
    XCTAssertNil(error)
    XCTAssertEqual(products?.count, 0)
  }

  func test_given_tip_discovery_store_fails_expected_failure_without_cached_success() async throws {
    // Given
    start(ids)
    _ = await load(ids)
    try await session.setSimulatedError(
      .generic(.networkError(URLError(.notConnectedToInternet))), forAPI: .loadProducts)
    // When
    let (products, error) = await load(ids)
    // Then
    XCTAssertNil(products)
    XCTAssertNotNil(error)
  }

  func
    test_given_uncached_tips_each_tier_is_purchased_expected_verified_unique_completion_and_finished_transactions()
    async throws
  {
    // Given
    start(ids)
    var transactionIds: Set<String> = []
    // When
    for id in ids {
      let (result, error) = await purchase(id)
      // Then
      XCTAssertNil(error)
      XCTAssertEqual(result?.status, .completed)
      XCTAssertEqual(result?.productId, id)
      XCTAssertTrue(transactionIds.insert(try XCTUnwrap(result?.transactionId)).inserted)
    }
    await waitFor { self.events.count == self.ids.count }
    XCTAssertEqual(Set(events.map(\.transactionId)), transactionIds)
    let deadline = Date().addingTimeInterval(30)
    var unfinishedIds: Set<String> = []
    repeat {
      unfinishedIds = []
      for await result in StoreKit.Transaction.unfinished {
        if case .verified(let transaction) = result { unfinishedIds.insert(String(transaction.id)) }
      }
      if !unfinishedIds.isDisjoint(with: transactionIds) {
        try await Task.sleep(for: .milliseconds(10))
      }
    } while !unfinishedIds.isDisjoint(with: transactionIds) && Date() < deadline
    XCTAssertTrue(
      unfinishedIds.isDisjoint(with: transactionIds), "Unfinished current tips: \(unfinishedIds)")
  }

  func
    test_given_cached_tip_repeated_purchase_expected_separate_transactions_and_one_event_per_payment()
    async throws
  {
    // Given
    start(ids)
    _ = await load(ids)
    // When
    let (first, firstError) = await purchase(ids[0])
    let (second, secondError) = await purchase(ids[0])
    await waitFor { self.events.count == 2 }
    // Then
    XCTAssertNil(firstError)
    XCTAssertNil(secondError)
    XCTAssertEqual(first?.status, .completed)
    XCTAssertEqual(second?.status, .completed)
    XCTAssertNotEqual(first?.transactionId, second?.transactionId)
    XCTAssertEqual(Set(events.map(\.transactionId)).count, 2)
  }

  func test_given_unknown_tip_purchase_is_requested_expected_rejection_without_a_transaction() async
  {
    // Given
    start(ids)
    // When
    let (result, error) = await purchase("other.consumable")
    // Then
    XCTAssertNil(result)
    XCTAssertNotNil(error)
    XCTAssertTrue(session.allTransactions().isEmpty)
    XCTAssertTrue(events.isEmpty)
  }

  func test_given_nonconsumable_product_purchase_is_requested_expected_product_unavailable() async {
    // Given
    start(["other.nonconsumable"])
    // When
    let (result, error) = await purchase("other.nonconsumable")
    // Then
    XCTAssertNil(result)
    XCTAssertEqual(error, "This support product is unavailable.")
    XCTAssertTrue(events.isEmpty)
  }

  func test_given_missing_product_purchase_is_requested_expected_product_unavailable() async {
    // Given
    start(["missing"])
    // When
    let (result, error) = await purchase("missing")
    // Then
    XCTAssertNil(result)
    XCTAssertEqual(error, "This support product is unavailable.")
  }

  func
    test_given_store_purchase_failure_request_repeats_expected_store_error_and_released_purchase_lock()
    async throws
  {
    // Given
    start(ids)
    try await session.setSimulatedError(
      .generic(.networkError(URLError(.notConnectedToInternet))), forAPI: .purchase)
    // When
    let (failed, error) = await purchase(ids[0])
    let (retried, retryError) = await purchase(ids[0])
    // Then
    XCTAssertNil(failed)
    XCTAssertNotNil(error)
    XCTAssertNil(retried)
    XCTAssertEqual(error, retryError)
    XCTAssertNotEqual(error, "This purchase is unavailable or another purchase is in progress.")
  }

  func
    test_given_native_cancellation_store_resolves_request_expected_no_acknowledgement()
    async throws
  {
    // Given
    start(ids)
    try await session.setSimulatedError(.generic(.userCancelled), forAPI: .purchase)
    // When
    let (result, error) = await purchase(ids[0])
    // Then
    if let result {
      XCTAssertNil(error)
      XCTAssertEqual(result.status, .cancelled)
      XCTAssertEqual(result.productId, ids[0])
      XCTAssertTrue(result.transactionId.isEmpty)
    } else {
      XCTAssertNotNil(error)
    }
    XCTAssertTrue(events.isEmpty)
  }

  func test_given_unverified_purchase_store_signature_fails_expected_no_acknowledgement()
    async throws
  {
    // Given
    start(ids)
    try await session.setSimulatedError(.verification(.invalidSignature), forAPI: .verification)
    // When
    let (result, error) = await purchase(ids[0])
    // Then
    XCTAssertNil(result)
    XCTAssertEqual(error, "The store could not verify this payment.")
    XCTAssertTrue(events.isEmpty)
  }

  func test_given_pending_approval_request_is_approved_expected_pending_then_one_verified_event()
    async throws
  {
    // Given
    start(ids)
    session.askToBuyEnabled = true
    // When
    let (result, error) = await purchase(ids[0])
    // Then
    XCTAssertNil(error)
    XCTAssertEqual(result?.status, .pending)
    XCTAssertTrue(events.isEmpty)
    let pending = try XCTUnwrap(session.allTransactions().first)
    // When
    try session.approveAskToBuyTransaction(identifier: pending.identifier)
    await waitFor { self.events.count == 1 }
    // Then
    XCTAssertEqual(events.first?.productId, ids[0])
    XCTAssertFalse(events.first?.transactionId.isEmpty ?? true)
  }

  func test_given_unfinished_tip_runtime_starts_expected_recovered_completion_once() async throws {
    // Given
    let products = try await Product.products(for: [ids[0]])
    let product = try XCTUnwrap(products.first)
    let purchase = try await product.purchase()
    guard case .success(.verified(let transaction)) = purchase else {
      return XCTFail("Expected a verified transaction to leave unfinished")
    }
    // When
    start(ids)
    await waitFor { self.events.count == 1 }
    // Then
    XCTAssertEqual(events.first?.transactionId, String(transaction.id))
    XCTAssertEqual(events.first?.productId, ids[0])
  }

  func
    test_given_running_runtime_start_is_repeated_expected_original_callback_and_allowlist_retained()
    async
  {
    // Given
    start(ids)
    var unexpectedEvents: [DomainIapTransaction] = []
    // When
    runtime.start(productIds: ["other.consumable"]) { unexpectedEvents.append($0) }
    let (result, error) = await purchase(ids[0])
    await waitFor { self.events.count == 1 }
    // Then
    XCTAssertNil(error)
    XCTAssertEqual(result?.status, .completed)
    XCTAssertTrue(unexpectedEvents.isEmpty)
    XCTAssertEqual(events.map(\.productId), [ids[0]])
  }

  func test_given_purchase_in_flight_another_tip_is_requested_expected_second_request_rejected()
    async
  {
    // Given
    start(ids)
    session.askToBuyEnabled = true
    // When
    var firstResult: DomainIapPurchaseResult?
    var firstError: String?
    var secondResult: DomainIapPurchaseResult?
    var secondError: String?
    runtime.purchase(productId: ids[0]) {
      firstResult = $0
      firstError = $1
    }
    runtime.purchase(productId: ids[1]) {
      secondResult = $0
      secondError = $1
    }
    await waitFor { firstResult != nil || firstError != nil }
    // Then
    XCTAssertNil(secondResult)
    XCTAssertNotNil(secondError)
    XCTAssertNil(firstError)
    XCTAssertEqual(firstResult?.status, .pending)
    XCTAssertTrue(events.isEmpty)
  }

  func
    test_given_transaction_observer_foreign_purchase_arrives_expected_only_allowed_tip_is_acknowledged()
    async throws
  {
    // Given
    start(ids)
    // When
    _ = try await session.buyProduct(identifier: "other.consumable", options: [])
    let (result, error) = await purchase(ids[0])
    await waitFor { self.events.count == 1 }
    // Then
    XCTAssertNil(error)
    XCTAssertEqual(result?.status, .completed)
    XCTAssertEqual(events.map(\.productId), [ids[0]])
  }

  /// Removes injected store errors before resetting the session's property overrides.
  private func clearSimulatedErrors() async throws {
    try await session.setSimulatedError(nil, forAPI: .loadProducts)
    try await session.setSimulatedError(nil, forAPI: .purchase)
    try await session.setSimulatedError(nil, forAPI: .verification)
  }

  /// Starts observation using this scenario's allowlist and callback owner.
  private func start(_ allowed: [String]) {
    runtime.start(productIds: allowed) { [weak self] in self?.events.append($0) }
  }

  /// Awaits the production metadata callback without replacing the StoreKit API.
  private func load(_ requested: [String]) async -> ([DomainIapProduct]?, String?) {
    await withCheckedContinuation { continuation in
      runtime.loadProducts(productIds: requested) { continuation.resume(returning: ($0, $1)) }
    }
  }

  /// Awaits the production payment callback while StoreKitTest owns the store environment.
  private func purchase(_ id: String) async -> (DomainIapPurchaseResult?, String?) {
    await withCheckedContinuation { continuation in
      runtime.purchase(productId: id) { continuation.resume(returning: ($0, $1)) }
    }
  }

  /// Waits for asynchronous transaction delivery with a bounded deadline.
  private func waitFor(_ condition: () -> Bool, file: StaticString = #filePath, line: UInt = #line)
    async
  {
    let deadline = Date().addingTimeInterval(30)
    while !condition(), Date() < deadline { try? await Task.sleep(for: .milliseconds(10)) }
    XCTAssertTrue(condition(), "Transaction callback timed out", file: file, line: line)
  }
}
