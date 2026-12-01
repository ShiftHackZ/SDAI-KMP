import SwiftUI

/// Provides the application identity required by StoreKitTest without starting the SDAI graph.
@main
struct IapUnitTestHost: App {
  var body: some Scene {
    WindowGroup { Color.clear }
  }
}
