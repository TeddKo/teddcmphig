import SwiftUI
import ComposeApp

struct ComposeView: UIViewControllerRepresentable {
    final class Coordinator {
        var bridge: FoldBridge?
    }

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIViewController(context: Context) -> UIViewController {
        let controller = MainViewControllerKt.MainViewController()
        let bridge = FoldBridge(host: controller.view)
        context.coordinator.bridge = bridge
        FoldState_iosKt.setHigFoldBridge(bridge: bridge)
        return controller
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
    }
}
